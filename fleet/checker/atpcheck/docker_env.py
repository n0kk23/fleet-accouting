"""Жизненный цикл решения студента через Docker Compose."""
from __future__ import annotations

import subprocess
import time
import uuid
from pathlib import Path
from typing import Optional

import httpx

COMPOSE_NAMES = ["compose.yaml", "compose.yml", "docker-compose.yml", "docker-compose.yaml"]


def find_compose(repo: Path) -> Optional[Path]:
    return next((repo / n for n in COMPOSE_NAMES if (repo / n).exists()), None)


class ComposeEnv:
    def __init__(self, repo: Path, compose_file: Path, build_timeout: int = 600):
        self.repo = repo
        self.compose_file = compose_file
        self.project = f"atpcheck-{uuid.uuid4().hex[:8]}"
        self.build_timeout = build_timeout
        self.log: list[str] = []

    def _run(self, *args: str, timeout: int = 120) -> subprocess.CompletedProcess:
        cmd = ["docker", "compose", "-f", str(self.compose_file), "-p", self.project, *args]
        self.log.append("$ " + " ".join(cmd))
        proc = subprocess.run(cmd, cwd=self.repo, capture_output=True, text=True, timeout=timeout)
        if proc.returncode != 0:
            self.log.append(proc.stderr[-2000:])
        return proc

    def up(self, build: bool) -> tuple[bool, str]:
        args = ["up", "-d"] + (["--build"] if build else [])
        try:
            proc = self._run(*args, timeout=self.build_timeout)
        except subprocess.TimeoutExpired:
            return False, f"docker compose up не завершился за {self.build_timeout} с"
        if proc.returncode != 0:
            return False, proc.stderr.strip()[-500:]
        return True, ""

    def down(self, volumes: bool) -> None:
        self._run("down", "--remove-orphans", *(["-v"] if volumes else []), timeout=180)

    def logs(self, tail: int = 80) -> str:
        proc = self._run("logs", "--no-color", "--tail", str(tail), timeout=60)
        return proc.stdout[-6000:]


def wait_health(base_url: str, timeout_s: int = 60) -> tuple[Optional[float], Optional[dict]]:
    """Ждёт 200 от /health. Возвращает время ожидания и тело ответа."""
    start = time.monotonic()
    deadline = start + timeout_s
    with httpx.Client(base_url=base_url, timeout=5) as client:
        while time.monotonic() < deadline:
            try:
                r = client.get("/health")
                if r.status_code == 200:
                    return time.monotonic() - start, r.json()
            except (httpx.HTTPError, ValueError):
                pass
            time.sleep(1)
    return None, None
