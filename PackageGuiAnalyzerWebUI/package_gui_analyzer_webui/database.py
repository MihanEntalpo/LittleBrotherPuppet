from __future__ import annotations

import json
from pathlib import Path
from typing import Any

import aiosqlite


class Database:
    def __init__(self, path: str) -> None:
        self.path = Path(path)
        self.connection: aiosqlite.Connection | None = None

    async def connect(self) -> None:
        self.path.parent.mkdir(parents=True, exist_ok=True)
        self.connection = await aiosqlite.connect(self.path)
        self.connection.row_factory = aiosqlite.Row
        await self.connection.execute("PRAGMA journal_mode=WAL")
        await self.connection.execute("PRAGMA foreign_keys=ON")
        await self.connection.executescript(
            """
            CREATE TABLE IF NOT EXISTS events (
                id INTEGER PRIMARY KEY,
                timestamp INTEGER NOT NULL,
                package_name TEXT,
                class_name TEXT,
                event_type INTEGER NOT NULL,
                event_type_name TEXT NOT NULL,
                text_json TEXT NOT NULL,
                content_description TEXT,
                source_node TEXT,
                window_id INTEGER NOT NULL,
                is_password INTEGER NOT NULL,
                snapshot_id INTEGER,
                raw_json TEXT NOT NULL
            );

            CREATE TABLE IF NOT EXISTS snapshots (
                id INTEGER PRIMARY KEY,
                timestamp INTEGER NOT NULL,
                event_id INTEGER,
                package_name TEXT,
                root_class_name TEXT,
                node_count INTEGER NOT NULL DEFAULT 0,
                complete INTEGER NOT NULL DEFAULT 0,
                start_raw_json TEXT NOT NULL,
                end_raw_json TEXT
            );

            CREATE TABLE IF NOT EXISTS snapshot_nodes (
                snapshot_id INTEGER NOT NULL,
                node_id INTEGER NOT NULL,
                parent_id INTEGER,
                depth INTEGER NOT NULL,
                class_name TEXT,
                package_name TEXT,
                view_id_resource_name TEXT,
                text_value TEXT,
                text_is_masked INTEGER NOT NULL DEFAULT 0,
                text_length INTEGER NOT NULL,
                content_description TEXT,
                pane_title TEXT,
                state_description TEXT,
                hint_text TEXT,
                error_text TEXT,
                bounds_json TEXT NOT NULL,
                is_clickable INTEGER NOT NULL,
                is_long_clickable INTEGER NOT NULL,
                is_scrollable INTEGER NOT NULL,
                is_checkable INTEGER NOT NULL,
                is_checked INTEGER NOT NULL,
                is_editable INTEGER NOT NULL,
                is_enabled INTEGER NOT NULL,
                is_focusable INTEGER NOT NULL,
                is_focused INTEGER NOT NULL,
                is_selected INTEGER NOT NULL,
                is_visible_to_user INTEGER NOT NULL,
                child_count INTEGER NOT NULL,
                collection_info TEXT,
                collection_item_info TEXT,
                range_info TEXT,
                available_actions_json TEXT NOT NULL,
                raw_json TEXT NOT NULL,
                PRIMARY KEY (snapshot_id, node_id)
            );

            CREATE INDEX IF NOT EXISTS idx_snapshots_timestamp ON snapshots(timestamp DESC);
            CREATE INDEX IF NOT EXISTS idx_snapshot_nodes_snapshot ON snapshot_nodes(snapshot_id, parent_id, node_id);
            CREATE INDEX IF NOT EXISTS idx_events_snapshot_id ON events(snapshot_id);

            CREATE TABLE IF NOT EXISTS ingest_errors (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                timestamp INTEGER NOT NULL,
                message TEXT NOT NULL,
                raw_line TEXT
            );

            CREATE TABLE IF NOT EXISTS config (
                key TEXT PRIMARY KEY,
                value TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            );
            """
        )
        await self._migrate_snapshot_node_columns()
        await self.connection.commit()

    async def close(self) -> None:
        if self.connection is not None:
            await self.connection.close()
            self.connection = None

    async def insert_event(self, payload: dict[str, Any], raw_json: str) -> None:
        connection = self._require_connection()
        await connection.execute(
            """
            INSERT OR REPLACE INTO events (
                id, timestamp, package_name, class_name, event_type, event_type_name,
                text_json, content_description, source_node, window_id, is_password,
                snapshot_id, raw_json
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            (
                int(payload["id"]),
                int(payload["timestamp"]),
                payload.get("packageName"),
                payload.get("className"),
                int(payload["eventType"]),
                payload.get("eventTypeName"),
                json.dumps(payload.get("text", []), ensure_ascii=False),
                payload.get("contentDescription"),
                payload.get("sourceNode"),
                int(payload.get("windowId", 0)),
                1 if payload.get("isPassword") else 0,
                payload.get("snapshotId"),
                raw_json,
            ),
        )
        await connection.commit()

    async def insert_snapshot_start(self, payload: dict[str, Any], raw_json: str) -> None:
        connection = self._require_connection()
        await connection.execute(
            """
            INSERT OR REPLACE INTO snapshots (
                id, timestamp, event_id, package_name, root_class_name, node_count, complete, start_raw_json, end_raw_json
            ) VALUES (
                ?, ?, ?, ?, ?, COALESCE((SELECT node_count FROM snapshots WHERE id = ?), 0),
                COALESCE((SELECT complete FROM snapshots WHERE id = ?), 0),
                ?, COALESCE((SELECT end_raw_json FROM snapshots WHERE id = ?), NULL)
            )
            """,
            (
                int(payload["snapshotId"]),
                int(payload["timestamp"]),
                payload.get("eventId"),
                payload.get("packageName"),
                payload.get("rootClassName"),
                int(payload["snapshotId"]),
                int(payload["snapshotId"]),
                raw_json,
                int(payload["snapshotId"]),
            ),
        )
        await connection.commit()

    async def insert_node(self, payload: dict[str, Any], raw_json: str) -> None:
        connection = self._require_connection()
        await connection.execute(
            """
            INSERT OR REPLACE INTO snapshot_nodes (
                snapshot_id, node_id, parent_id, depth, class_name, package_name,
                view_id_resource_name, text_value, text_is_masked, text_length, content_description,
                pane_title, state_description, hint_text, error_text, bounds_json,
                is_clickable, is_long_clickable, is_scrollable, is_checkable, is_checked,
                is_editable, is_enabled, is_focusable, is_focused, is_selected,
                is_visible_to_user, child_count, collection_info, collection_item_info,
                range_info, available_actions_json, raw_json
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            (
                int(payload["snapshotId"]),
                int(payload["id"]),
                None if int(payload.get("parentId", -1)) < 0 else int(payload["parentId"]),
                int(payload["depth"]),
                payload.get("className"),
                payload.get("packageName"),
                payload.get("viewIdResourceName"),
                _extract_text_value(payload),
                _extract_text_is_masked(payload),
                int(payload.get("textLength", 0)),
                payload.get("contentDescription"),
                payload.get("paneTitle"),
                payload.get("stateDescription"),
                payload.get("hintText"),
                payload.get("error"),
                json.dumps(payload.get("boundsInScreen", {}), ensure_ascii=False),
                _to_int(payload.get("isClickable")),
                _to_int(payload.get("isLongClickable")),
                _to_int(payload.get("isScrollable")),
                _to_int(payload.get("isCheckable")),
                _to_int(payload.get("isChecked")),
                _to_int(payload.get("isEditable")),
                _to_int(payload.get("isEnabled")),
                _to_int(payload.get("isFocusable")),
                _to_int(payload.get("isFocused")),
                _to_int(payload.get("isSelected")),
                _to_int(payload.get("isVisibleToUser")),
                int(payload.get("childCount", 0)),
                payload.get("collectionInfo"),
                payload.get("collectionItemInfo"),
                payload.get("rangeInfo"),
                json.dumps(payload.get("availableActions", []), ensure_ascii=False),
                raw_json,
            ),
        )
        await connection.commit()

    async def insert_snapshot_end(self, payload: dict[str, Any], raw_json: str) -> None:
        connection = self._require_connection()
        await connection.execute(
            """
            UPDATE snapshots
            SET node_count = ?, complete = 1, end_raw_json = ?
            WHERE id = ?
            """,
            (
                int(payload.get("nodeCount", 0)),
                raw_json,
                int(payload["snapshotId"]),
            ),
        )
        await connection.commit()

    async def insert_ingest_error(self, timestamp: int, message: str, raw_line: str | None = None) -> None:
        connection = self._require_connection()
        await connection.execute(
            "INSERT INTO ingest_errors (timestamp, message, raw_line) VALUES (?, ?, ?)",
            (timestamp, message, raw_line),
        )
        await connection.commit()

    async def list_snapshots(self, limit: int, offset: int = 0) -> list[dict[str, Any]]:
        connection = self._require_connection()
        cursor = await connection.execute(
            """
            SELECT
                s.id,
                s.timestamp,
                s.package_name,
                s.root_class_name,
                s.node_count,
                s.complete,
                s.event_id,
                e.event_type_name,
                e.class_name AS event_class_name
            FROM snapshots AS s
            LEFT JOIN events AS e ON e.id = s.event_id
            WHERE s.complete = 1
            ORDER BY s.timestamp DESC
            LIMIT ?
            OFFSET ?
            """,
            (limit, offset),
        )
        rows = await cursor.fetchall()
        return [dict(row) for row in rows]

    async def get_snapshot(self, snapshot_id: int) -> dict[str, Any] | None:
        connection = self._require_connection()
        snapshot_cursor = await connection.execute(
            """
            SELECT
                s.id,
                s.timestamp,
                s.package_name,
                s.root_class_name,
                s.node_count,
                s.complete,
                s.event_id,
                e.event_type_name,
                e.class_name AS event_class_name,
                e.window_id,
                e.text_json AS event_text_json,
                e.content_description AS event_content_description
            FROM snapshots AS s
            LEFT JOIN events AS e ON e.id = s.event_id
            WHERE s.id = ?
            """,
            (snapshot_id,),
        )
        snapshot_row = await snapshot_cursor.fetchone()
        if snapshot_row is None:
            return None

        node_cursor = await connection.execute(
            """
            SELECT *
            FROM snapshot_nodes
            WHERE snapshot_id = ?
            ORDER BY depth ASC, node_id ASC
            """,
            (snapshot_id,),
        )
        node_rows = await node_cursor.fetchall()
        nodes = [self._decode_node_row(row) for row in node_rows]

        snapshot = dict(snapshot_row)
        snapshot["event_text"] = json.loads(snapshot.pop("event_text_json") or "[]")
        snapshot["nodes"] = nodes
        return snapshot

    async def get_config_value(self, key: str) -> str | None:
        connection = self._require_connection()
        cursor = await connection.execute(
            "SELECT value FROM config WHERE key = ?",
            (key,),
        )
        row = await cursor.fetchone()
        return None if row is None else str(row["value"])

    async def set_config_value(self, key: str, value: str, updated_at: int) -> None:
        connection = self._require_connection()
        await connection.execute(
            """
            INSERT INTO config (key, value, updated_at)
            VALUES (?, ?, ?)
            ON CONFLICT(key) DO UPDATE SET
                value = excluded.value,
                updated_at = excluded.updated_at
            """,
            (key, value, updated_at),
        )
        await connection.commit()

    def _decode_node_row(self, row: aiosqlite.Row) -> dict[str, Any]:
        return {
            "snapshotId": row["snapshot_id"],
            "id": row["node_id"],
            "parentId": row["parent_id"],
            "depth": row["depth"],
            "className": row["class_name"],
            "packageName": row["package_name"],
            "viewIdResourceName": row["view_id_resource_name"],
            "text": row["text_value"],
            "textIsMasked": bool(row["text_is_masked"]),
            "textLength": row["text_length"],
            "contentDescription": row["content_description"],
            "paneTitle": row["pane_title"],
            "stateDescription": row["state_description"],
            "hintText": row["hint_text"],
            "error": row["error_text"],
            "boundsInScreen": json.loads(row["bounds_json"]),
            "isClickable": bool(row["is_clickable"]),
            "isLongClickable": bool(row["is_long_clickable"]),
            "isScrollable": bool(row["is_scrollable"]),
            "isCheckable": bool(row["is_checkable"]),
            "isChecked": bool(row["is_checked"]),
            "isEditable": bool(row["is_editable"]),
            "isEnabled": bool(row["is_enabled"]),
            "isFocusable": bool(row["is_focusable"]),
            "isFocused": bool(row["is_focused"]),
            "isSelected": bool(row["is_selected"]),
            "isVisibleToUser": bool(row["is_visible_to_user"]),
            "childCount": row["child_count"],
            "collectionInfo": row["collection_info"],
            "collectionItemInfo": row["collection_item_info"],
            "rangeInfo": row["range_info"],
            "availableActions": json.loads(row["available_actions_json"]),
        }

    def _require_connection(self) -> aiosqlite.Connection:
        if self.connection is None:
            raise RuntimeError("database is not connected")
        return self.connection

    async def _migrate_snapshot_node_columns(self) -> None:
        connection = self._require_connection()
        cursor = await connection.execute("PRAGMA table_info(snapshot_nodes)")
        rows = await cursor.fetchall()
        columns = {str(row["name"]) for row in rows}

        if "text_value" not in columns:
            await connection.execute("ALTER TABLE snapshot_nodes ADD COLUMN text_value TEXT")
        if "text_is_masked" not in columns:
            await connection.execute(
                "ALTER TABLE snapshot_nodes ADD COLUMN text_is_masked INTEGER NOT NULL DEFAULT 0"
            )
        if "text_masked" in columns:
            await connection.execute(
                """
                UPDATE snapshot_nodes
                SET
                    text_value = COALESCE(text_value, text_masked),
                    text_is_masked = CASE
                        WHEN text_value IS NULL
                             AND text_masked IS NOT NULL
                             AND text_length > length(text_masked)
                        THEN 1
                        ELSE text_is_masked
                    END
                """
            )


def _to_int(value: Any) -> int:
    return 1 if bool(value) else 0


def _extract_text_value(payload: dict[str, Any]) -> Any:
    if "text" in payload:
        return payload.get("text")
    return payload.get("textMasked")


def _extract_text_is_masked(payload: dict[str, Any]) -> int:
    if "textIsMasked" in payload:
        return _to_int(payload.get("textIsMasked"))

    text_value = payload.get("textMasked")
    text_length = int(payload.get("textLength", 0))
    if isinstance(text_value, str) and text_length > len(text_value):
        return 1
    return 0
