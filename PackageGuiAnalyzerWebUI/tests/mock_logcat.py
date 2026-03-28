#!/usr/bin/env python3
from __future__ import annotations

import argparse
import json
import sys
import time


def emit(record: dict[str, object]) -> None:
    payload = json.dumps(record, ensure_ascii=False, separators=(",", ":"))
    sys.stdout.write(f"03-16 22:00:00.000  1111  2222 I AccessTree: {payload}\n")
    sys.stdout.flush()


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--stay-alive", action="store_true")
    args = parser.parse_args()

    records = [
        {
            "type": "event",
            "id": 2001,
            "timestamp": 1770000000001,
            "packageName": "com.example.target",
            "className": "android.widget.FrameLayout",
            "eventType": 32,
            "eventTypeName": "TYPE_WINDOW_STATE_CHANGED",
            "text": ["Open chat"],
            "contentDescription": None,
            "sourceNode": "android.widget.TextView#title",
            "windowId": 18,
            "isPassword": False,
            "snapshotId": 9001,
        },
        {
            "type": "snapshot_start",
            "snapshotId": 9001,
            "timestamp": 1770000000001,
            "eventId": 2001,
            "packageName": "com.example.target",
            "rootClassName": "android.widget.FrameLayout",
        },
        {
            "type": "node",
            "snapshotId": 9001,
            "id": 1,
            "parentId": -1,
            "depth": 0,
            "className": "android.widget.FrameLayout",
            "packageName": "com.example.target",
            "viewIdResourceName": "com.example.target:id/root",
            "text": None,
            "textIsMasked": False,
            "textLength": 0,
            "contentDescription": None,
            "paneTitle": None,
            "stateDescription": None,
            "hintText": None,
            "error": None,
            "boundsInScreen": {"left": 0, "top": 0, "right": 1080, "bottom": 1920},
            "isClickable": False,
            "isLongClickable": False,
            "isScrollable": False,
            "isCheckable": False,
            "isChecked": False,
            "isEditable": False,
            "isEnabled": True,
            "isFocusable": False,
            "isFocused": False,
            "isSelected": False,
            "isVisibleToUser": True,
            "childCount": 2,
            "collectionInfo": None,
            "collectionItemInfo": None,
            "rangeInfo": None,
            "availableActions": ["4", "8"],
        },
        {
            "type": "node",
            "snapshotId": 9001,
            "id": 2,
            "parentId": 1,
            "depth": 1,
            "className": "android.widget.TextView",
            "packageName": "com.example.target",
            "viewIdResourceName": "com.example.target:id/title",
            "text": "Example Chat",
            "textIsMasked": False,
            "textLength": 12,
            "contentDescription": None,
            "paneTitle": None,
            "stateDescription": None,
            "hintText": None,
            "error": None,
            "boundsInScreen": {"left": 42, "top": 60, "right": 700, "bottom": 120},
            "isClickable": False,
            "isLongClickable": False,
            "isScrollable": False,
            "isCheckable": False,
            "isChecked": False,
            "isEditable": False,
            "isEnabled": True,
            "isFocusable": False,
            "isFocused": False,
            "isSelected": False,
            "isVisibleToUser": True,
            "childCount": 0,
            "collectionInfo": None,
            "collectionItemInfo": None,
            "rangeInfo": None,
            "availableActions": ["4"],
        },
        {
            "type": "node",
            "snapshotId": 9001,
            "id": 3,
            "parentId": 1,
            "depth": 1,
            "className": "android.widget.EditText",
            "packageName": "com.example.target",
            "viewIdResourceName": "com.example.target:id/message_input",
            "text": "Message",
            "textIsMasked": False,
            "textLength": 7,
            "contentDescription": None,
            "paneTitle": None,
            "stateDescription": None,
            "hintText": "Message",
            "error": None,
            "boundsInScreen": {"left": 20, "top": 1740, "right": 900, "bottom": 1860},
            "isClickable": True,
            "isLongClickable": True,
            "isScrollable": False,
            "isCheckable": False,
            "isChecked": False,
            "isEditable": True,
            "isEnabled": True,
            "isFocusable": True,
            "isFocused": True,
            "isSelected": False,
            "isVisibleToUser": True,
            "childCount": 0,
            "collectionInfo": None,
            "collectionItemInfo": None,
            "rangeInfo": None,
            "availableActions": ["1", "16", "16908342"],
        },
        {
            "type": "snapshot_end",
            "snapshotId": 9001,
            "timestamp": 1770000000050,
            "nodeCount": 3,
        },
    ]

    for record in records:
        emit(record)
        time.sleep(0.02)

    if args.stay_alive:
        while True:
            time.sleep(1.0)


if __name__ == "__main__":
    main()
