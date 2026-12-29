"""Сводка по критериям оценки: какие проверки закрывают каждый критерий."""
from __future__ import annotations

from typing import Optional

from .result import Results

TECHNICAL = {
    "T1": ("Проект поднимается по README одной командой через Docker Compose", ["docker.up", "static.readme"], True),
    "T2": ("Импорт отклоняет невалидные строки с кодом ошибки, валидные сохраняет", ["import.vehicles", "import.drivers", "import.fuel_norms",
                                                                                     "import.waybills", "import.fuel_records", "import.maintenance",
                                                                                     "import.health", "import.file_errors"], True),
    "T3": ("Повторный импорт не создаёт дублей", ["import.repeat"], True),
    "T4": ("Данные сохраняются после перезапуска контейнеров", ["docker.restart"], True),
    "T5": ("Все роуты контракта реализованы и отвечают по схеме", ["api.entities", "reports.csv", "reports.empty_period", "perf.reports"], True),
    "T6": ("Отчёт по топливу совпадает с эталоном", ["reports.fuel", "reports.fuel_norm_missing"], True),
    "T7": ("Отчёт по ТО совпадает с эталоном", ["reports.maintenance-due"], True),
    "T8": ("Отчёт о нарушениях: полнота не ниже 90 %, лишних не больше 5 %", ["reports.violations.full", "reports.violations.types",
                                                                            "reports.violations.2025-04-01_2025-06-30"], True),
    "T9": ("Некорректный ввод даёт 4xx с описанием ошибки, а не падение сервиса", ["robust.params"], True),
    "T10": ("Есть автотесты минимум на валидацию импорта и два бизнес-правила", ["static.tests"], False),
}

BUSINESS = {
    "B1": ("Система принимает выгрузки и явно сообщает, какие записи не приняты и почему", ["import"], True),
    "B2": ("Руководитель видит перерасход топлива по каждому ТС за месяц", ["reports.fuel"], True),
    "B3": ("Механик видит ТС с просроченным или приближающимся ТО", ["reports.maintenance-due"], True),
    "B4": ("Диспетчер видит нарушения выпуска на линию", ["reports.violations"], True),
    "B5": ("Отчёты воспроизводимы: один набор данных даёт одинаковый результат", ["import.repeat", "docker.restart", "reports.utilization", "reports.drivers"], True),
    "B6": ("Нет персональных данных и внешних платных сервисов", ["static.secrets"], False),
}


def verdict(results: Results, prefixes: list[str]) -> Optional[bool]:
    verdicts = [results.passed(p) for p in prefixes]
    verdicts = [v for v in verdicts if v is not None]
    if not verdicts:
        return None
    return all(verdicts)


def summarize(results: Results) -> dict[str, dict]:
    out = {}
    for group in (TECHNICAL, BUSINESS):
        for cid, (title, prefixes, automatic) in group.items():
            v = verdict(results, prefixes)
            out[cid] = {"title": title, "passed": v, "automatic": automatic,
                        "checks": [c.id for c in results.checks if any(c.id == p or c.id.startswith(p + ".") or c.id.startswith(p) for p in prefixes)]}
    return out
