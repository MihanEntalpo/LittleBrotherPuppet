#!/usr/bin/env bash
set -euo pipefail

ADB_BIN="${ADB_BIN:-adb}"
LOG_TAG="${LOG_TAG:-AccessTree}"

if [[ $# -ge 1 && -n "${1:-}" ]]; then
  ADB_BIN="$1"
fi

if ! command -v "${ADB_BIN}" >/dev/null 2>&1; then
  echo "adb binary not found: ${ADB_BIN}" >&2
  exit 1
fi

exec "${ADB_BIN}" logcat -s "${LOG_TAG}"
