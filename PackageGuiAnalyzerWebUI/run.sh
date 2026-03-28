#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
IMAGE_NAME="${IMAGE_NAME:-package-gui-analyzer-webui:latest}"
CONFIG_FILE="${1:-${SCRIPT_DIR}/config.yaml}"

if [[ ! -f "${CONFIG_FILE}" ]]; then
  echo "Config file not found: ${CONFIG_FILE}" >&2
  exit 1
fi

docker run --rm \
  -p 127.0.0.1:8181:8181 \
  -v "${CONFIG_FILE}:/app/config.yaml:ro" \
  -v "${SCRIPT_DIR}/data:/data" \
  "${IMAGE_NAME}"
