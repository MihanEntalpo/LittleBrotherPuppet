from __future__ import annotations

import asyncio
import logging
import time
from typing import Any

from .config import AppConfig
from .database import Database
from .parser import extract_json_payload


LOGGER = logging.getLogger(__name__)


class LogIngestService:
    def __init__(self, config: AppConfig, database: Database) -> None:
        self.config = config
        self.database = database
        self._runner_task: asyncio.Task[None] | None = None
        self._stop_requested = False
        self._process: asyncio.subprocess.Process | None = None

    async def start(self) -> None:
        if self._runner_task is not None:
            return
        self._stop_requested = False
        self._runner_task = asyncio.create_task(self._run_forever())

    async def stop(self) -> None:
        self._stop_requested = True
        if self._process is not None and self._process.returncode is None:
            self._process.terminate()
            try:
                await asyncio.wait_for(self._process.wait(), timeout=3.0)
            except asyncio.TimeoutError:
                self._process.kill()
                await self._process.wait()
        if self._runner_task is not None:
            self._runner_task.cancel()
            try:
                await self._runner_task
            except asyncio.CancelledError:
                pass
            self._runner_task = None

    async def _run_forever(self) -> None:
        while not self._stop_requested:
            try:
                await self._run_once()
            except asyncio.CancelledError:
                raise
            except Exception as exc:  # pragma: no cover - defensive logging path
                LOGGER.exception("log ingest loop crashed")
                await self.database.insert_ingest_error(
                    timestamp=int(time.time() * 1000),
                    message=f"ingest loop crashed: {exc}",
                )
            if not self._stop_requested:
                await asyncio.sleep(self.config.restart_delay_seconds)

    async def _run_once(self) -> None:
        LOGGER.info("starting ingest command: %s", self.config.adb_logcat_command)
        self._process = await asyncio.create_subprocess_exec(
            *self.config.adb_logcat_command,
            stdout=asyncio.subprocess.PIPE,
            stderr=asyncio.subprocess.PIPE,
        )
        assert self._process.stdout is not None
        assert self._process.stderr is not None

        stdout_task = asyncio.create_task(self._consume_stdout(self._process.stdout))
        stderr_task = asyncio.create_task(self._consume_stderr(self._process.stderr))
        await self._process.wait()
        await stdout_task
        await stderr_task

        if self._process.returncode not in (0, None) and not self._stop_requested:
            await self.database.insert_ingest_error(
                timestamp=int(time.time() * 1000),
                message=f"ingest command exited with code {self._process.returncode}",
            )

    async def _consume_stdout(self, stream: asyncio.StreamReader) -> None:
        while not stream.at_eof():
            raw = await stream.readline()
            if not raw:
                break
            await self._handle_stdout_line(raw.decode("utf-8", errors="replace"))

    async def _consume_stderr(self, stream: asyncio.StreamReader) -> None:
        while not stream.at_eof():
            raw = await stream.readline()
            if not raw:
                break
            line = raw.decode("utf-8", errors="replace").strip()
            if line:
                LOGGER.warning("ingest stderr: %s", line)

    async def _handle_stdout_line(self, line: str) -> None:
        parsed = extract_json_payload(line)
        if parsed is None:
            return

        raw_json, payload = parsed
        record_type = payload["type"]
        if record_type == "event":
            await self.database.insert_event(payload, raw_json)
        elif record_type == "snapshot_start":
            await self.database.insert_snapshot_start(payload, raw_json)
        elif record_type == "node":
            await self.database.insert_node(payload, raw_json)
        elif record_type == "snapshot_end":
            await self.database.insert_snapshot_end(payload, raw_json)
        elif record_type == "error":
            await self.database.insert_ingest_error(
                timestamp=int(payload.get("timestamp", int(time.time() * 1000))),
                message=str(payload.get("message", "android analyzer error")),
                raw_line=raw_json,
            )
