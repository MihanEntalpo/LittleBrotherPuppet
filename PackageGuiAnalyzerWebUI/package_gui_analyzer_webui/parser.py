from __future__ import annotations

import json
import re
from typing import Any


VALID_RECORD_TYPES = {"event", "snapshot_start", "node", "snapshot_end", "error"}
ACCESS_TREE_PATTERN = re.compile(r"AccessTree:\s*(\{.*\})\s*$")


def extract_json_payload(line: str) -> tuple[str, dict[str, Any]] | None:
    stripped = line.strip()
    if not stripped or stripped.startswith("---------"):
        return None

    candidate: str | None = None
    if stripped.startswith("{") and stripped.endswith("}"):
        candidate = stripped
    else:
        match = ACCESS_TREE_PATTERN.search(stripped)
        if match:
            candidate = match.group(1)

    if candidate is None:
        return None

    payload = json.loads(candidate)
    if not isinstance(payload, dict):
        return None

    record_type = payload.get("type")
    if record_type not in VALID_RECORD_TYPES:
        return None

    return candidate, payload
