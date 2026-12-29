from __future__ import annotations

from dataclasses import dataclass, field
from typing import Any, Optional


@dataclass
class Check:
    id: str
    title: str
    passed: Optional[bool]
    details: str = ""
    data: dict[str, Any] = field(default_factory=dict)


class Results:
    def __init__(self) -> None:
        self.checks: list[Check] = []

    def add(self, id: str, title: str, passed: Optional[bool], details: str = "", **data: Any) -> Check:
        c = Check(id, title, passed, details, data)
        self.checks.append(c)
        return c

    def passed(self, prefix: str) -> Optional[bool]:
        """Итог по группе проверок с общим префиксом идентификатора."""
        group = [c for c in self.checks if c.id == prefix or c.id.startswith(prefix + ".")]
        verdicts = [c.passed for c in group if c.passed is not None]
        if not verdicts:
            return None
        return all(verdicts)

    def by_id(self, id: str) -> Optional[Check]:
        return next((c for c in self.checks if c.id == id), None)
