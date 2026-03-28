from __future__ import annotations

import sys
import time
from pathlib import Path

from fastapi.testclient import TestClient

from package_gui_analyzer_webui.main import create_app


def test_ingest_and_api_roundtrip(tmp_path: Path) -> None:
    config_path = tmp_path / "config.yaml"
    database_path = tmp_path / "snapshots.sqlite3"
    mock_script = Path(__file__).resolve().parent / "mock_logcat.py"

    config_path.write_text(
        "\n".join(
            [
                "adb_logcat_command:",
                f"  - {sys.executable}",
                f"  - {mock_script}",
                "  - --stay-alive",
                f"database_path: {database_path}",
                "host: 127.0.0.1",
                "port: 8181",
                "snapshot_list_limit: 100",
                "restart_delay_seconds: 0.1",
            ]
        ),
        encoding="utf-8",
    )

    app = create_app(str(config_path))
    with TestClient(app) as client:
        items = wait_for_snapshots(client)
        assert len(items) == 1
        snapshot = client.get(f"/api/snapshots/{items[0]['id']}").json()
        assert snapshot["id"] == 9001
        assert snapshot["node_count"] == 3
        assert snapshot["event_type_name"] == "TYPE_WINDOW_STATE_CHANGED"
        assert len(snapshot["nodes"]) == 3
        assert any(node["viewIdResourceName"] == "com.example.target:id/message_input" for node in snapshot["nodes"])
        assert any(node["text"] == "Example Chat" and node["textIsMasked"] is False for node in snapshot["nodes"])
        assert client.get("/api/health").json()["status"] == "ok"
        assert client.get("/api/config/filter").status_code == 404
        put_response = client.put("/api/config/filter", json={"value": "# comment\n-rangeInfo\n-boundsInScreen.left"})
        assert put_response.status_code == 200
        config_payload = client.get("/api/config/filter").json()
        assert config_payload == {
            "key": "filter",
            "value": "# comment\n-rangeInfo\n-boundsInScreen.left",
        }
        paged_payload = client.get("/api/snapshots?limit=1&offset=0").json()
        assert paged_payload["limit"] == 1
        assert paged_payload["offset"] == 0
        assert paged_payload["nextOffset"] == 1


def wait_for_snapshots(client: TestClient) -> list[dict]:
    deadline = time.time() + 5.0
    while time.time() < deadline:
        response = client.get("/api/snapshots")
        items = response.json()["items"]
        if items and items[0].get("complete"):
            return items
        time.sleep(0.1)
    raise AssertionError("timed out waiting for ingested snapshots")
