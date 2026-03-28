from __future__ import annotations

from dataclasses import dataclass
from pathlib import Path
from typing import Any
import shlex

import yaml


@dataclass(slots=True)
class AppConfig:
    adb_logcat_command: list[str]
    database_path: str
    host: str = "0.0.0.0"
    port: int = 8181
    snapshot_list_limit: int = 200
    restart_delay_seconds: float = 1.0


def load_config(path: str | Path) -> AppConfig:
    config_path = Path(path)
    data = yaml.safe_load(config_path.read_text(encoding="utf-8")) or {}
    command = _normalize_command(data.get("adb_logcat_command"))
    database_path = data.get("database_path")
    if not database_path:
        raise ValueError("database_path is required in config yaml")

    return AppConfig(
        adb_logcat_command=command,
        database_path=str(database_path),
        host=str(data.get("host", "0.0.0.0")),
        port=int(data.get("port", 8181)),
        snapshot_list_limit=int(data.get("snapshot_list_limit", 200)),
        restart_delay_seconds=float(data.get("restart_delay_seconds", 1.0)),
    )


def _normalize_command(value: Any) -> list[str]:
    if isinstance(value, list) and value and all(isinstance(item, str) for item in value):
        return value
    if isinstance(value, str) and value.strip():
        return shlex.split(value)
    raise ValueError("adb_logcat_command must be a non-empty string or list of strings")
