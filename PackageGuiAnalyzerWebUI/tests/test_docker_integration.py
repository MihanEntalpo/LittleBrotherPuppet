from __future__ import annotations

import contextlib
import shutil
import socket
import subprocess
import time
from pathlib import Path

import httpx
import pytest


@pytest.mark.integration
def test_docker_container_serves_ingested_snapshot(tmp_path: Path) -> None:
    if shutil.which("docker") is None:
        pytest.skip("docker is not available")

    image_name = "package-gui-analyzer-webui:test"
    project_dir = Path(__file__).resolve().parents[1]
    subprocess.run(["docker", "build", "-t", image_name, str(project_dir)], check=True)

    config_path = tmp_path / "config.yaml"
    config_path.write_text(
        "\n".join(
            [
                "adb_logcat_command:",
                "  - python",
                "  - /app/tests/mock_logcat.py",
                "  - --stay-alive",
                "database_path: /tmp/package-gui-analyzer-webui.sqlite3",
                "host: 0.0.0.0",
                "port: 8181",
                "snapshot_list_limit: 100",
                "restart_delay_seconds: 0.1",
            ]
        ),
        encoding="utf-8",
    )

    port = _get_free_port()
    container_name = f"package-gui-analyzer-webui-{int(time.time())}"
    run_command = [
        "docker",
        "run",
        "--rm",
        "--name",
        container_name,
        "-d",
        "-p",
        f"127.0.0.1:{port}:8181",
        "-v",
        f"{config_path}:/app/config.yaml:ro",
        image_name,
    ]
    container_id = subprocess.check_output(run_command, text=True).strip()

    try:
        deadline = time.time() + 15.0
        while time.time() < deadline:
            try:
                response = httpx.get(f"http://127.0.0.1:{port}/api/snapshots", timeout=1.0)
                response.raise_for_status()
                items = response.json()["items"]
                if items:
                    assert items[0]["id"] == 9001
                    return
            except Exception:
                time.sleep(0.25)
        raise AssertionError("timed out waiting for dockerized service to ingest snapshots")
    finally:
        with contextlib.suppress(Exception):
            subprocess.run(["docker", "stop", container_id], check=False, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)


def _get_free_port() -> int:
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as sock:
        sock.bind(("127.0.0.1", 0))
        return sock.getsockname()[1]
