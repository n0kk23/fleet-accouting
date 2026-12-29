"""Сравнение ответов с эталоном по допускам из reports-contract.md."""
from __future__ import annotations

from typing import Any

TOLERANCE = {
    "norm_liters": 0.01, "actual_liters": 0.01, "deviation_liters": 0.01,
    "deviation_pct": 0.1, "utilization": 0.001,
}


def violation_key(row: dict[str, Any]) -> tuple:
    if row.get("type") == "FUEL_OVERRUN":
        d = row.get("details") or {}
        return ("FUEL_OVERRUN", row.get("subject_id"), f'{d.get("year")}-{d.get("month")}')
    return (row.get("type"), row.get("subject_id"), row.get("related_id"))


def values_equal(name: str, got: Any, exp: Any) -> bool:
    if got is None or exp is None:
        return got is exp or got == exp
    tol = TOLERANCE.get(name)
    if tol is not None:
        try:
            return abs(float(got) - float(exp)) <= tol + 1e-9
        except (TypeError, ValueError):
            return False
    if isinstance(exp, dict) and isinstance(got, dict):
        return set(got) == set(exp) and all(values_equal(k, got[k], exp[k]) for k in exp)
    if isinstance(exp, list) and isinstance(got, list):
        return len(got) == len(exp) and all(values_equal(name, g, e) for g, e in zip(got, exp))
    if isinstance(exp, bool) or isinstance(got, bool):
        return got is exp
    if isinstance(exp, (int, float)) and isinstance(got, (int, float)):
        return abs(float(got) - float(exp)) < 1e-9
    return got == exp


def row_diff(got: dict[str, Any], exp: dict[str, Any]) -> list[str]:
    diffs = []
    for k in exp:
        if k not in got:
            diffs.append(f"нет поля {k}")
        elif not values_equal(k, got[k], exp[k]):
            diffs.append(f"{k}: {got[k]!r} вместо {exp[k]!r}")
    return diffs


def compare_ordered(got: list[dict[str, Any]], exp: list[dict[str, Any]], key: str) -> tuple[bool, str]:
    """Отчёты с фиксированным порядком строк: сравниваем построчно."""
    if not isinstance(got, list):
        return False, "rows не является массивом"
    problems: list[str] = []
    if len(got) != len(exp):
        problems.append(f"строк {len(got)} вместо {len(exp)}")
    got_keys = [r.get(key) for r in got]
    exp_keys = [r.get(key) for r in exp]
    if sorted(map(str, got_keys)) != sorted(map(str, exp_keys)):
        extra = sorted(set(map(str, got_keys)) - set(map(str, exp_keys)))
        missing = sorted(set(map(str, exp_keys)) - set(map(str, got_keys)))
        problems.append(f"лишние {extra[:5]}, отсутствуют {missing[:5]}")
    elif got_keys != exp_keys:
        problems.append("порядок строк отличается от контракта")
    got_by = {str(r.get(key)): r for r in got}
    mismatched = 0
    for e in exp:
        g = got_by.get(str(e.get(key)))
        if g is None:
            continue
        d = row_diff(g, e)
        if d:
            mismatched += 1
            if mismatched <= 3:
                problems.append(f"{e.get(key)}: " + "; ".join(d[:3]))
    if mismatched > 3:
        problems.append(f"и ещё {mismatched - 3} строк с расхождениями")
    return not problems, "; ".join(problems)


def compare_violations(got: list[dict[str, Any]], exp: list[dict[str, Any]]) -> dict[str, Any]:
    """Нарушения сопоставляются по ключу; возвращает полноту, точность и расхождения."""
    got_map = {violation_key(r): r for r in got}
    exp_map = {violation_key(r): r for r in exp}
    found = set(got_map) & set(exp_map)
    extra = sorted(set(got_map) - set(exp_map), key=str)
    missing = sorted(set(exp_map) - set(got_map), key=str)
    field_problems = []
    for k in sorted(found, key=str):
        d = row_diff(got_map[k], exp_map[k])
        if d:
            field_problems.append(f"{k}: " + "; ".join(d[:3]))
    per_type: dict[str, dict[str, int]] = {}
    for k in exp_map:
        t = per_type.setdefault(k[0], {"expected": 0, "found": 0, "extra": 0})
        t["expected"] += 1
        if k in got_map:
            t["found"] += 1
    for k in extra:
        per_type.setdefault(k[0], {"expected": 0, "found": 0, "extra": 0})["extra"] += 1
    return {
        "expected": len(exp_map), "found": len(found), "extra": len(extra), "duplicates": len(got) - len(got_map),
        "recall": len(found) / len(exp_map) if exp_map else 1.0,
        "precision": len(found) / len(got_map) if got_map else 1.0,
        "missing_examples": [list(k) for k in missing[:5]], "extra_examples": [list(k) for k in extra[:5]],
        "field_problems": field_problems[:5], "field_problem_count": len(field_problems), "per_type": per_type,
    }
