"""Проверки через HTTP: импорт, сущности, отчёты, устойчивость, время ответа."""
from __future__ import annotations

import csv
import io
import re
import subprocess
import time
from pathlib import Path
from typing import Any, Optional

import httpx

from .compare import compare_ordered, compare_violations
from .result import Results

ORDER_BEFORE_NORMS = ["vehicles", "drivers", "waybills"]
ORDER_AFTER_NORMS = ["fuel_norms", "fuel_records", "maintenance"]
ALL_DATASETS = ORDER_BEFORE_NORMS + ORDER_AFTER_NORMS
HEALTH_KEYS = {"vehicles", "drivers", "fuel_norms", "waybills", "fuel_records", "maintenance"}
REPORT_KEY = {"fuel": "vehicle_id", "maintenance-due": "vehicle_id", "utilization": "vehicle_id", "drivers": "driver_id"}
REPORT_COLUMNS = {
    "fuel": ["vehicle_id", "plate", "fuel_type", "mileage_km", "norm_liters", "actual_liters", "deviation_liters", "deviation_pct", "overrun"],
    "maintenance-due": ["vehicle_id", "plate", "current_odometer_km", "service_odometer_km", "last_service_at",
                        "service_interval_km", "km_since_service", "km_remaining", "status"],
    "violations": ["type", "occurred_at", "vehicle_id", "driver_id", "subject_type", "subject_id", "related_id", "details"],
    "utilization": ["vehicle_id", "plate", "type", "days_in_month", "days_on_line", "days_in_maintenance", "days_idle", "utilization"],
    "drivers": ["driver_id", "full_name", "trips", "mileage_km", "violations"],
}
REPORT_TIME_LIMIT_S = 5.0
VIOLATION_RECALL_MIN = 0.90
VIOLATION_EXTRA_MAX_SHARE = 0.05
TEST_FILE_RE = re.compile(r"^(test_.*\.py|.*_test\.(py|go|rs|rb|php)|test.*\.rs|.*Tests?\.(java|kt|cs|scala)"
                          r"|.*\.(test|spec)\.[cm]?[jt]sx?|.*_spec\.rb)$")


class ApiChecker:
    def __init__(self, base_url: str, dataset_dir: Path, truth: dict[str, Any], results: Results):
        self.client = httpx.Client(base_url=base_url, timeout=60)
        self.dataset_dir = dataset_dir
        self.truth = truth
        self.res = results
        self.server_errors: list[str] = []

    def get(self, path: str, **params: Any) -> httpx.Response:
        params = {k: v for k, v in params.items() if v is not None}
        try:
            r = self.client.get(path, params=params)
        except httpx.HTTPError as e:
            raise RuntimeError(f"GET {path}: {e}") from e
        if r.status_code >= 500:
            self.server_errors.append(f"GET {path} {params} -> {r.status_code}")
        return r

    def post_file(self, dataset: str, content: bytes, filename: str = "data.csv") -> httpx.Response:
        r = self.client.post(f"/import/{dataset}", files={"file": (filename, content, "text/csv")})
        if r.status_code >= 500:
            self.server_errors.append(f"POST /import/{dataset} -> {r.status_code}")
        return r

    @staticmethod
    def _json(r: httpx.Response) -> Any:
        try:
            return r.json()
        except ValueError:
            return None

    def _error_code(self, r: httpx.Response) -> Optional[str]:
        body = self._json(r)
        return body.get("error", {}).get("code") if isinstance(body, dict) else None

    def import_file(self, name: str) -> Optional[dict[str, Any]]:
        content = (self.dataset_dir / f"{name}.csv").read_bytes()
        r = self.post_file(name, content, f"{name}.csv")
        if r.status_code != 200:
            self.res.add(f"import.{name}", f"Импорт {name}.csv", False, f"HTTP {r.status_code}: {r.text[:200]}")
            return None
        return self._json(r)

    def check_import(self, name: str, got: Optional[dict[str, Any]]) -> None:
        if got is None:
            return
        exp = self.truth["import"][name]
        problems = []
        for k in ("total", "accepted", "rejected", "skipped"):
            if got.get(k) != exp[k]:
                problems.append(f"{k}={got.get(k)} вместо {exp[k]}")
        errors = got.get("errors") if isinstance(got.get("errors"), list) else []
        got_rows: dict[int, set[str]] = {}
        for e in errors:
            if isinstance(e, dict) and isinstance(e.get("row"), int):
                got_rows.setdefault(e["row"], set()).add(str(e.get("code")))
        exp_rows = {e["row"]: e["code"] for e in exp["errors"]}
        extra, missing = sorted(set(got_rows) - set(exp_rows)), sorted(set(exp_rows) - set(got_rows))
        if extra or missing:
            problems.append(f"отклонены лишние строки {extra[:5]}, не отклонены {missing[:5]}")
        wrong = [f"{row}: {sorted(got_rows[row])} вместо {code}" for row, code in exp_rows.items()
                 if row in got_rows and code not in got_rows[row]]
        if wrong:
            problems.append("коды: " + ", ".join(wrong[:5]))
        self.res.add(f"import.{name}", f"Импорт {name}.csv: счётчики и коды ошибок", not problems, "; ".join(problems),
                     expected={k: exp[k] for k in ("total", "accepted", "rejected", "skipped")},
                     got={k: got.get(k) for k in ("total", "accepted", "rejected", "skipped")})

    def run_imports(self) -> None:
        for name in ORDER_BEFORE_NORMS:
            self.check_import(name, self.import_file(name))
        r = self.get("/reports/fuel", year=self.year, month=1)
        self.res.add("reports.fuel_norm_missing", "Отчёт по топливу без справочника норм отвечает 422 FUEL_NORM_MISSING",
                     r.status_code == 422 and self._error_code(r) == "FUEL_NORM_MISSING",
                     f"HTTP {r.status_code}, code {self._error_code(r)}")
        for name in ORDER_AFTER_NORMS:
            self.check_import(name, self.import_file(name))

        health = self._json(self.get("/health"))
        records = health.get("records") if isinstance(health, dict) else None
        self.res.add("import.health", "/health показывает число записей после импорта", records == self.truth["records"],
                     "" if records == self.truth["records"] else f"{records} вместо {self.truth['records']}")

    def run_repeat_import(self) -> None:
        before = self._json(self.get("/health"))
        problems = []
        for name in ALL_DATASETS:
            got, exp = self.import_file(name), self.truth["import"][name]
            if got is None:
                problems.append(f"{name}: импорт не удался")
                continue
            if got.get("accepted") != 0:
                problems.append(f"{name}: accepted={got.get('accepted')} при повторе")
            if got.get("skipped") != exp["accepted"] + exp["skipped"]:
                problems.append(f"{name}: skipped={got.get('skipped')} вместо {exp['accepted'] + exp['skipped']}")
        after = self._json(self.get("/health"))
        if before != after:
            problems.append("/health изменился после повторного импорта")
        self.res.add("import.repeat", "Повторный импорт идемпотентен", not problems, "; ".join(problems))

    def run_file_errors(self) -> None:
        cases = [
            ("vehicles", b"vehicle_id,plate\nV-001,\xd0\x90123\xd0\x92\xd0\xa177\n", "MISSING_COLUMNS"),
            ("vehicles", b"", "EMPTY_FILE"),
            ("vehicles", b"\xff\xfe\x00bad", "INVALID_ENCODING"),
            ("unicorns", b"a,b\n1,2\n", "UNKNOWN_DATASET"),
        ]
        problems = []
        before = self.health_records()
        for dataset, content, code in cases:
            r = self.post_file(dataset, content)
            if r.status_code != 400 or self._error_code(r) != code:
                problems.append(f"{code}: HTTP {r.status_code}, code {self._error_code(r)}")
        r = self.client.post("/import/vehicles")
        if r.status_code != 400 or self._error_code(r) != "FILE_REQUIRED":
            problems.append(f"FILE_REQUIRED: HTTP {r.status_code}, code {self._error_code(r)}")
        header_only = (self.dataset_dir / "vehicles.csv").read_text(encoding="utf-8").splitlines()[0] + "\n"
        r = self.post_file("vehicles", header_only.encode("utf-8"))
        body = self._json(r)
        if r.status_code != 200 or not isinstance(body, dict) or body.get("total") != 0:
            problems.append(f"файл только с заголовком: HTTP {r.status_code}")
        after = self.health_records()
        if before is None or after != before:
            problems.append(f"после ошибок уровня файла изменилось число записей: до {before}, после {after}")
        self.res.add("import.file_errors", "Ошибки уровня файла: 400 с кодом, ничего не сохранено", not problems, "; ".join(problems),
                     records_before=before, records_after=after)

    def run_entities(self) -> None:
        problems = []
        rec = self.truth["records"]
        for path, key, total in (("/vehicles", "vehicle_id", rec["vehicles"]), ("/drivers", "driver_id", rec["drivers"]),
                                 ("/waybills", "waybill_id", rec["waybills"])):
            r = self.get(path, limit=5, offset=2)
            body = self._json(r)
            if r.status_code != 200 or not isinstance(body, dict) or set(body) < {"items", "total", "limit", "offset"}:
                problems.append(f"{path}: HTTP {r.status_code} или нет полей страницы")
                continue
            if body["total"] != total or body["limit"] != 5 or body["offset"] != 2 or len(body["items"]) != 5:
                problems.append(f"{path}: total={body['total']} (ожидалось {total}), items={len(body['items'])}")
                continue
            first = body["items"][0]
            if not isinstance(first, dict) or not first.get(key):
                problems.append(f"{path}: элементы списка без поля {key}")
                continue
            all_body = self._json(self.get(path, limit=3))
            ids = [i.get(key) for i in all_body["items"]] if isinstance(all_body, dict) and isinstance(all_body.get("items"), list) else []
            if len(ids) != 3 or ids != sorted(ids) or first.get(key) != ids[2]:
                problems.append(f"{path}: сортировка или смещение неверны")
            r_one = self.get(f"{path}/{first[key]}")
            one = self._json(r_one)
            if r_one.status_code != 200 or not isinstance(one, dict) or one.get(key) != first[key]:
                problems.append(f"{path}/{{id}}: HTTP {r_one.status_code}")
            elif path == "/waybills" and one.get("mileage_km") != one.get("odometer_end", 0) - one.get("odometer_start", 0):
                problems.append("/waybills/{id}: нет вычисляемого mileage_km")
            elif path == "/drivers" and not isinstance(one.get("license_categories"), list):
                problems.append("/drivers/{id}: license_categories не массив")
            r_404 = self.get(f"{path}/{'V-999' if key == 'vehicle_id' else 'D-999' if key == 'driver_id' else 'WB-999999'}")
            if r_404.status_code != 404 or self._error_code(r_404) != "NOT_FOUND":
                problems.append(f"{path}/несуществующий: HTTP {r_404.status_code}")
        vehicles = self._json(self.get("/vehicles", limit=1))
        items = vehicles.get("items") if isinstance(vehicles, dict) else None
        vid = items[0].get("vehicle_id") if isinstance(items, list) and items and isinstance(items[0], dict) else None
        if vid is None:
            problems.append("/vehicles: не удалось получить ни одного ТС для проверки фильтров")
        else:
            r = self.get("/waybills", vehicle_id=vid, **{"from": f"{self.year}-03-01", "to": f"{self.year}-03-31"})
            body = self._json(r)
            rows = body.get("items") if isinstance(body, dict) and isinstance(body.get("items"), list) else None
            if r.status_code != 200 or rows is None or any(
                    not isinstance(i, dict) or i.get("vehicle_id") != vid or not str(i.get("departure_at", "")).startswith(f"{self.year}-03") for i in rows):
                problems.append("/waybills: фильтры vehicle_id/from/to не работают")
        self.res.add("api.entities", "Списки, пагинация, карточки, 404", not problems, "; ".join(problems))

    @property
    def year(self) -> int:
        return int(self.truth["period"]["period_start"][:4])

    def _report(self, name: str, params: dict[str, Any]) -> tuple[httpx.Response, Optional[list], float]:
        start = time.monotonic()
        r = self.get(f"/reports/{name}", **params)
        elapsed = time.monotonic() - start
        body = self._json(r)
        rows = body.get("rows") if isinstance(body, dict) and isinstance(body.get("rows"), list) else None
        return r, rows, elapsed

    def run_reports(self) -> None:
        timings: dict[str, float] = {}
        exp_v = self.truth["expected_violations"]
        r, rows, t = self._report("violations", {})
        if rows is not None:
            timings["violations"] = t
        if rows is None:
            self.res.add("reports.violations.full", "Отчёт о нарушениях", False, f"HTTP {r.status_code}: {r.text[:200]}")
        else:
            cmp = compare_violations(rows, exp_v)
            ok = (cmp["recall"] >= VIOLATION_RECALL_MIN and cmp["extra"] <= VIOLATION_EXTRA_MAX_SHARE * cmp["expected"]
                  and cmp["duplicates"] == 0 and cmp["field_problem_count"] == 0)
            details = (f"найдено {cmp['found']}/{cmp['expected']}, лишних {cmp['extra']}, дублей {cmp['duplicates']}, "
                       f"расхождений в полях {cmp['field_problem_count']}")
            if cmp["missing_examples"]:
                details += f"; пропущены, например: {cmp['missing_examples'][:3]}"
            if cmp["extra_examples"]:
                details += f"; лишние, например: {cmp['extra_examples'][:3]}"
            if cmp["field_problems"]:
                details += f"; поля: {cmp['field_problems'][:2]}"
            self.res.add("reports.violations.full", "Отчёт о нарушениях совпадает с эталоном", ok, details, **cmp)
            exact = cmp["found"] == cmp["expected"] and cmp["extra"] == 0 and cmp["field_problem_count"] == 0
            self.res.add("reports.violations.exact", "Нарушения совпадают с эталоном полностью", exact,
                         "" if exact else "см. reports.violations.full")
            problems = []
            for vtype in sorted({v["type"] for v in exp_v}):
                r_t, rows_t, _ = self._report("violations", {"type": vtype})
                expected_n = sum(1 for v in exp_v if v["type"] == vtype)
                if rows_t is None or any(not isinstance(x, dict) or x.get("type") != vtype for x in rows_t) or abs(len(rows_t) - expected_n) > max(1, 0.1 * expected_n):
                    problems.append(f"{vtype}: {None if rows_t is None else len(rows_t)} строк вместо {expected_n}")
            self.res.add("reports.violations.types", "Фильтр по типу нарушения", not problems, "; ".join(problems))

        for item in self.truth["expected_reports"]:
            name, params, exp_rows = item["report"], item["params"], item["rows"]
            r, rows, t = self._report(name, params)
            if rows is not None:
                timings[f"{name} {params}"] = t
            label = f"reports.{name}.{'_'.join(str(v) for v in params.values())}"
            title = f"Отчёт {name} {params}"
            if rows is None:
                self.res.add(label, title, False, f"HTTP {r.status_code}: {r.text[:200]}")
                continue
            if name == "violations":
                cmp = compare_violations(rows, exp_rows)
                ok = cmp["found"] == cmp["expected"] and cmp["extra"] == 0
                self.res.add(label, title + " (фильтр по датам)", ok, f"найдено {cmp['found']}/{cmp['expected']}, лишних {cmp['extra']}")
            else:
                ok, details = compare_ordered(rows, exp_rows, REPORT_KEY[name])
                self.res.add(label, title, ok, details)

        slow = {k: round(v, 2) for k, v in timings.items() if v > REPORT_TIME_LIMIT_S}
        if not timings:
            self.res.add("perf.reports", f"Отчёты формируются не дольше {REPORT_TIME_LIMIT_S:.0f} с", None, "ни один отчёт не ответил по схеме")
        else:
            self.res.add("perf.reports", f"Отчёты формируются не дольше {REPORT_TIME_LIMIT_S:.0f} с", not slow,
                         "" if not slow else f"медленные: {slow}", max_seconds=round(max(timings.values()), 2))

    def run_csv_and_empty(self) -> None:
        problems = []
        for name, params in (("fuel", {"year": self.year, "month": 1}), ("maintenance-due", {"as_of": f"{self.year}-06-30"}),
                             ("violations", {}), ("utilization", {"year": self.year, "month": 3}), ("drivers", {"year": self.year, "month": 3})):
            r_json, rows, _ = self._report(name, params)
            r_csv = self.get(f"/reports/{name}", **params, format="csv")
            if r_csv.status_code != 200 or not r_csv.headers.get("content-type", "").startswith("text/csv"):
                problems.append(f"{name}: CSV HTTP {r_csv.status_code}, content-type {r_csv.headers.get('content-type')}")
                continue
            reader = list(csv.reader(io.StringIO(r_csv.text)))
            if not reader or reader[0] != REPORT_COLUMNS[name]:
                problems.append(f"{name}: заголовок CSV {reader[0] if reader else None}")
                continue
            data_rows = [row for row in reader[1:] if row]
            if rows is not None and len(data_rows) != len(rows):
                problems.append(f"{name}: в CSV {len(data_rows)} строк, в JSON {len(rows)}")
            body = self._json(r_json)
            if not isinstance(body, dict) or body.get("report") != name or "params" not in body:
                problems.append(f"{name}: в JSON нет полей report/params")
        self.res.add("reports.csv", "Отчёты в CSV: заголовок и число строк совпадают с JSON", not problems, "; ".join(problems))

        problems = []
        for name, params in (("fuel", {"year": self.year - 1, "month": 6}), ("drivers", {"year": self.year - 1, "month": 6}),
                             ("violations", {"from": f"{self.year - 1}-01-01", "to": f"{self.year - 1}-01-31"})):
            r, rows, _ = self._report(name, params)
            if r.status_code != 200 or rows != []:
                problems.append(f"{name} {params}: HTTP {r.status_code}, rows {None if rows is None else len(rows)}")
        active = self._json(self.get("/vehicles", status="active", limit=1))
        n_active = active.get("total") if isinstance(active, dict) else None
        r, rows, _ = self._report("utilization", {"year": self.year - 1, "month": 6})
        if r.status_code != 200 or rows is None or len(rows) != n_active or any(not isinstance(x, dict) or x.get("days_on_line") != 0 for x in rows):
            problems.append(f"utilization за пустой месяц: HTTP {r.status_code}, строк {None if rows is None else len(rows)} при {n_active} активных ТС")
        self.res.add("reports.empty_period", "Период без данных: пустой rows, для utilization строки с нулями", not problems, "; ".join(problems))

    def run_robustness(self) -> None:
        bad_requests = [
            ("/reports/fuel", {"year": "20x5", "month": 1}), ("/reports/fuel", {"year": self.year}), ("/reports/fuel", {"year": self.year, "month": 13}),
            ("/reports/fuel", {"year": self.year, "month": 1, "format": "xml"}), ("/reports/maintenance-due", {}),
            ("/reports/maintenance-due", {"as_of": "2025-02-30"}), ("/reports/violations", {"type": "WHATEVER"}),
            ("/reports/violations", {"from": "yesterday"}), ("/reports/violations", {"from": f"{self.year}-05-01", "to": f"{self.year}-04-01"}),
            ("/reports/utilization", {"year": 1999, "month": 1}), ("/reports/drivers", {"year": self.year, "month": 0}),
            ("/vehicles", {"limit": 0}), ("/vehicles", {"limit": "many"}), ("/vehicles", {"offset": -1}), ("/vehicles", {"status": "sold"}),
            ("/waybills", {"from": "01.01.2025"}),
        ]
        problems = []
        for path, params in bad_requests:
            r = self.get(path, **params)
            if r.status_code != 400 or self._error_code(r) != "INVALID_PARAMETER":
                problems.append(f"{path} {params}: HTTP {r.status_code}, code {self._error_code(r)}")
        garbage_rows = [
            ("waybills", "WB-000001,V-001,D-001,not-a-date,2025-01-01T10:00:00,1,2,\n"),
            ("waybills", '"unterminated,V-001,D-001,2025-01-01T06:00:00,2025-01-01T10:00:00,1,2\n'),
            ("fuel_records", "F-000001,V-001,,2025-01-01T10:00:00,1e3,65.00,\n"),
        ]
        for dataset, line in garbage_rows:
            header = (self.dataset_dir / f"{dataset}.csv").read_text(encoding="utf-8").splitlines()[0]
            r = self.post_file(dataset, (header + "\n" + line).encode("utf-8"))
            body = self._json(r)
            if r.status_code != 200 or not isinstance(body, dict) or body.get("accepted") != 0:
                problems.append(f"мусорная строка {dataset}: HTTP {r.status_code}")
        r = self.post_file("vehicles", "vehicle_id;plate\nV-001;А123ВС77\n".encode("utf-8"))
        if r.status_code != 400:
            problems.append(f"файл с разделителем ';': HTTP {r.status_code}")
        self.res.add("robust.params", "Некорректные параметры и файлы дают 4xx с кодом, а не 500", not problems and not self.server_errors,
                     "; ".join(problems) + ("; ответы 500: " + ", ".join(self.server_errors[:5]) if self.server_errors else ""))

    def health_records(self) -> Optional[dict[str, int]]:
        body = self._json(self.get("/health"))
        return body.get("records") if isinstance(body, dict) else None


def tracked_files(repo: Path) -> list[Path]:
    """Файлы, которые попадут в сдачу: по git ls-files, если репозиторий есть, иначе всё дерево без служебных каталогов."""
    try:
        out = subprocess.run(["git", "-C", str(repo), "ls-files", "--cached", "--others", "--exclude-standard", "-z"],
                             capture_output=True, check=True, timeout=30).stdout
        return [repo / name for name in out.decode("utf-8", errors="ignore").split("\0") if name and (repo / name).is_file()]
    except (OSError, subprocess.SubprocessError):
        pass
    return [p for p in repo.rglob("*") if p.is_file()
            and not any(part in (".git", "node_modules", "__pycache__") or part.startswith(".venv") for part in p.parts)]


def static_checks(repo: Path, results: Results) -> None:
    readme = next((p for p in repo.iterdir() if p.name.lower().startswith("readme")), None)
    text = readme.read_text(encoding="utf-8", errors="replace").lower() if readme else ""
    results.add("static.readme", "README с разделом о запуске", bool(readme) and ("docker compose" in text or "docker-compose" in text),
                "" if readme else "README не найден")
    tests = [p for p in tracked_files(repo) if TEST_FILE_RE.match(p.name)]
    results.add("static.tests", "В репозитории есть автотесты (содержание проверяется вручную)", len(tests) > 0,
                f"файлов тестов: {len(tests)}", files=[str(p.relative_to(repo)) for p in tests[:20]])
    secret_re = re.compile(r"(?i)(password|passwd|secret|api[_-]?key|token)\s*[:=]\s*(['\"]?)([A-Za-z0-9/+_\-]{8,})")
    hits = []
    for p in tracked_files(repo):
        if p.suffix.lower() not in (".py", ".env", ".yaml", ".yml", ".json", ".toml", ".ini", ".cfg", ".js", ".ts", ".go", ".java", ".cs", ".txt", ""):
            continue
        if "example" in p.name.lower() or "test" in p.name.lower():
            continue
        try:
            content = p.read_text(encoding="utf-8", errors="ignore")
        except OSError:
            continue
        for m in secret_re.finditer(content):
            quoted, value = m.group(2), m.group(3)
            if quoted or (len(value) >= 16 and any(ch.isdigit() for ch in value)):
                hits.append(f"{p.relative_to(repo)}: {m.group(0)[:40]}")
    results.add("static.secrets", "Нет похожих на секреты значений (эвристика, проверяется вручную)", not hits,
                "; ".join(hits[:5]), hits=hits[:20])
