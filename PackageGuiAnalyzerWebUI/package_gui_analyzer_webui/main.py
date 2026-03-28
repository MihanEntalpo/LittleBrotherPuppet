from __future__ import annotations

import argparse
import os
import time
from contextlib import asynccontextmanager
from pathlib import Path
from typing import AsyncIterator

from fastapi import FastAPI, HTTPException, Query
from fastapi.responses import RedirectResponse
from fastapi.staticfiles import StaticFiles
from pydantic import BaseModel

from .config import AppConfig, load_config
from .database import Database
from .ingest import LogIngestService


PACKAGE_ROOT = Path(__file__).resolve().parent
STATIC_DIR = PACKAGE_ROOT / "static"
DEFAULT_CONFIG_PATH = "/app/config.yaml"
MAX_SNAPSHOT_LIST_LIMIT = 200


class ConfigValuePayload(BaseModel):
    value: str


def create_app(config_path: str | None = None) -> FastAPI:
    resolved_config_path = config_path or os.environ.get("PACKAGE_GUI_ANALYZER_WEBUI_CONFIG", DEFAULT_CONFIG_PATH)
    config = load_config(resolved_config_path)
    database = Database(config.database_path)
    ingest_service = LogIngestService(config, database)

    @asynccontextmanager
    async def lifespan(_: FastAPI) -> AsyncIterator[None]:
        await database.connect()
        await ingest_service.start()
        try:
            yield
        finally:
            await ingest_service.stop()
            await database.close()

    app = FastAPI(title="PackageGuiAnalyzerWebUI", lifespan=lifespan)
    app.state.config = config
    app.state.database = database

    @app.get("/")
    async def root_redirect() -> RedirectResponse:
        return RedirectResponse(url="/ui/")

    @app.get("/api/health")
    async def health() -> dict[str, object]:
        app_config: AppConfig = app.state.config
        return {
            "status": "ok",
            "databasePath": app_config.database_path,
            "adbLogcatCommand": app_config.adb_logcat_command,
        }

    @app.get("/api/snapshots")
    async def list_snapshots(
        limit: int = Query(default=min(config.snapshot_list_limit, MAX_SNAPSHOT_LIST_LIMIT), ge=1, le=MAX_SNAPSHOT_LIST_LIMIT),
        offset: int = Query(default=0, ge=0),
    ) -> dict[str, object]:
        rows = await app.state.database.list_snapshots(limit, offset)
        return {
            "items": rows,
            "limit": limit,
            "offset": offset,
            "nextOffset": offset + len(rows) if len(rows) == limit else None,
        }

    @app.get("/api/snapshots/{snapshot_id}")
    async def get_snapshot(snapshot_id: int) -> dict[str, object]:
        snapshot = await app.state.database.get_snapshot(snapshot_id)
        if snapshot is None:
            raise HTTPException(status_code=404, detail="snapshot not found")
        return snapshot

    @app.get("/api/config/{key}")
    async def get_config_value(key: str) -> dict[str, object]:
        value = await app.state.database.get_config_value(key)
        if value is None:
            raise HTTPException(status_code=404, detail="config key not found")
        return {"key": key, "value": value}

    @app.put("/api/config/{key}")
    async def set_config_value(key: str, payload: ConfigValuePayload) -> dict[str, object]:
        timestamp = int(time.time() * 1000)
        await app.state.database.set_config_value(key, payload.value, timestamp)
        return {"key": key, "value": payload.value, "updatedAt": timestamp}

    app.mount("/ui", StaticFiles(directory=STATIC_DIR, html=True), name="ui")
    return app


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--config", default=os.environ.get("PACKAGE_GUI_ANALYZER_WEBUI_CONFIG", DEFAULT_CONFIG_PATH))
    args = parser.parse_args()

    import uvicorn

    config = load_config(args.config)
    uvicorn.run(
        create_app(args.config),
        host=config.host,
        port=config.port,
    )


if __name__ == "__main__":
    main()
