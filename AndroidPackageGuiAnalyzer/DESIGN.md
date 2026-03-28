# Design

## Overview

Single-module Android app with a foreground UI and an `AccessibilityService` that captures accessibility events and serializes the active window tree for one target package. Data is logged to logcat and a local JSONL file in app-private storage, then displayed in an in-app inspector.

## Key Components

- `AccessTreeService`: accessibility service, filters events by `targetPackage`, debounces content-change events, captures and serializes snapshots off the main thread.
- `JsonlLogger`: writes JSONL records (`event`, `snapshot_start`, `node`, `snapshot_end`, `error`) to `files/access_tree.jsonl` with a size cap.
- `JsonlParser`: parses JSONL into `InspectorData` for the inspector UI and mock mode.
- `SettingsStore`: `SharedPreferences`-backed settings shared between UI and service.
- `LogRepository`: in-memory ring buffer for recent events/snapshots and debug stats.
- `MainActivity` + Compose screens: settings, inspector, debug.

## Data Flow

1. Service receives an event.
2. Filters by `targetPackage` and optional foreground-only mode.
3. Logs event summary; optionally captures snapshot.
4. Serializes tree into `NodeRecord` list and writes JSONL.
5. Inspector loads JSONL on a short interval or from mock assets.

## Safety & Privacy

- No network permission or transmission.
- Only one explicit package is recorded.
- Text is masked by default; password fields never include text.
- Data stored only in app-private storage.
