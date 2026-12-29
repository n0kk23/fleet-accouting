"""Автопроверка решения кейса «Автотранспортное предприятие».

    python check.py --repo /path/to/student-repo --dataset ../datasets/hidden
    python check.py --url http://localhost:8000 --dataset ../datasets/public      # без Docker, сервис уже запущен

Результат: таблица проверок и критериев в терминале, подробный JSON в --report.
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

from atpcheck import criteria
from atpcheck.checks import ApiChecker, static_checks
from atpcheck.docker_env import ComposeEnv, find_compose, wait_health
from atpcheck.result import Results

STARTUP_TIMEOUT_S = 60


def mark(v) -> str:
    return "PASS" if v is True else "FAIL" if v is False else "SKIP"


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--repo", type=Path, help="репозиторий решения; без него Docker не используется")
    ap.add_argument("--dataset", type=Path, required=True, help="папка набора данных с truth.json")
    ap.add_argument("--url", default="http://localhost:8000", help="адрес сервиса")
    ap.add_argument("--report", type=Path, default=Path("checker-report.json"))
    ap.add_argument("--keep", action="store_true", help="не останавливать контейнеры после проверки")
    ap.add_argument("--no-build", action="store_true", help="не пересобирать образ")
    args = ap.parse_args()

    truth = json.loads((args.dataset / "truth.json").read_text(encoding="utf-8"))
    results = Results()
    env = None

    if args.repo:
        repo = args.repo.resolve()
        static_checks(repo, results)
        compose = find_compose(repo)
        results.add("static.compose", "Есть файл Docker Compose", compose is not None, "" if compose else "compose.yaml не найден")
        if compose is None:
            return finish(results, args, truth, env)
        env = ComposeEnv(repo, compose)
        ok, err = env.up(build=not args.no_build)
        if not ok:
            results.add("docker.up", "docker compose up и готовность /health", False, err)
            return finish(results, args, truth, env)
        waited, health = wait_health(args.url, STARTUP_TIMEOUT_S)
        if waited is None:
            results.add("docker.up", "docker compose up и готовность /health", False,
                        f"/health не ответил за {STARTUP_TIMEOUT_S} с", logs=env.logs())
            return finish(results, args, truth, env)
        results.add("docker.up", "docker compose up и готовность /health", True, f"готов через {waited:.1f} с", seconds=round(waited, 1))
        records = health.get("records") if isinstance(health, dict) else None
        fresh = isinstance(records, dict) and set(records) == {"vehicles", "drivers", "fuel_norms", "waybills", "fuel_records", "maintenance"}
        results.add("docker.fresh", "/health при старте: все шесть счётчиков равны нулю",
                    fresh and all(v == 0 for v in records.values()), f"records={records}")
    else:
        waited, health = wait_health(args.url, 10)
        results.add("docker.up", "Сервис отвечает на /health", waited is not None, "" if waited is not None else "нет ответа")
        if waited is None:
            return finish(results, args, truth, env)

    api = ApiChecker(args.url, args.dataset, truth, results)
    stages = [
        ("import.health", "Импорт и /health", api.run_imports),
        ("import.repeat", "Повторный импорт идемпотентен", api.run_repeat_import),
        ("import.file_errors", "Ошибки уровня файла", api.run_file_errors),
        ("api.entities", "Списки, пагинация, карточки, 404", api.run_entities),
        ("reports.violations.full", "Отчёты", api.run_reports),
        ("reports.csv", "Отчёты в CSV и пустой период", api.run_csv_and_empty),
        ("robust.params", "Некорректные параметры и файлы", api.run_robustness),
    ]
    for check_id, title, stage in stages:
        try:
            stage()
        except RuntimeError as e:
            results.add("api.connection", "Сервис доступен на протяжении проверки", False, str(e), logs=env.logs() if env else "")
            return finish(results, args, truth, env)
        except Exception as e:  # noqa: BLE001
            results.add(f"{check_id}.aborted", f"{title}: проверка прервана", False,
                        f"ответ не соответствует контракту ({type(e).__name__}: {e}); "
                        "вероятно, роут не реализован или отвечает не по схеме")

    if env is not None:
        before = api.health_records()
        env.down(volumes=False)
        ok, err = env.up(build=False)
        waited, _ = wait_health(args.url, STARTUP_TIMEOUT_S) if ok else (None, None)
        after = api.health_records() if waited is not None else None
        results.add("docker.restart", "Данные сохраняются после docker compose down и up",
                    ok and waited is not None and before == after and before is not None,
                    err or ("" if before == after else f"до {before}, после {after}"))
    else:
        results.add("docker.restart", "Данные сохраняются после перезапуска", None, "без --repo перезапуск не выполняется")
    return finish(results, args, truth, env)


def finish(results: Results, args, truth: dict, env) -> int:
    if env is not None and not args.keep:
        env.down(volumes=True)
    summary = criteria.summarize(results)
    print(f"\nПроверка решения на наборе {truth['dataset']}\n")
    for c in results.checks:
        line = f"  [{mark(c.passed)}] {c.id:42s} {c.title}"
        print(line)
        if c.details and c.passed is not True:
            print(f"         {c.details[:300]}")
    print("\nКритерии:")
    for cid, info in summary.items():
        note = "" if info["automatic"] else "  (нужна ручная проверка содержания)"
        print(f"  [{mark(info['passed'])}] {cid:4s} {info['title']}{note}")
    total = sum(1 for c in results.checks if c.passed is not None)
    passed = sum(1 for c in results.checks if c.passed is True)
    print(f"\nПроверок пройдено: {passed}/{total}")
    report = {
        "dataset": truth["dataset"], "url": args.url, "repo": str(args.repo) if args.repo else None,
        "checks": [{"id": c.id, "title": c.title, "passed": c.passed, "details": c.details, "data": c.data} for c in results.checks],
        "criteria": summary, "passed": passed, "total": total,
        "docker_log": env.log if env else [],
    }
    args.report.write_text(json.dumps(report, ensure_ascii=False, indent=1), encoding="utf-8")
    print(f"Подробный отчёт: {args.report}")
    return 0 if passed == total else 1


if __name__ == "__main__":
    sys.exit(main())
