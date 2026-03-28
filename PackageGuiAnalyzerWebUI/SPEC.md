# PackageGuiAnalyzerWebUI Specification

## 1. Summary

PackageGuiAnalyzerWebUI is a FastAPI-based ingestion and inspection service for logs produced by `AndroidPackageGuiAnalyzer`.

It consumes JSONL from a configurable external command, persists parsed records in SQLite, and exposes both machine-readable API endpoints and a browser-based UI for snapshot inspection.

## 2. Purpose

The service exists to make Accessibility tree analysis easier than inspecting raw JSONL manually.

It is intended to:
- read analyzer output continuously from `adb logcat` or a compatible command;
- persist snapshots so the capture stream is queryable after ingestion;
- provide a stable HTTP API;
- provide a lightweight local Web UI for tree browsing.

## 3. Inputs

The main input is a stream of log lines from the configured command.

Expected source:
- `adb logcat -s AccessTree`

Expected payload format:
- JSONL records emitted by `AndroidPackageGuiAnalyzer`

Accepted record types:
- `event`
- `snapshot_start`
- `node`
- `snapshot_end`
- `error`

The service ignores non-JSON diagnostic lines and logcat banner lines.

## 4. Configuration

The service is configured through YAML.

Required fields:
- `adb_logcat_command`
- `database_path`

Optional fields:
- `host`
- `port`
- `snapshot_list_limit`
- `restart_delay_seconds`

The ingestion command may be defined as either:
- a YAML list of arguments;
- a shell-like string parsed with `shlex`.

The command may also be intentionally trivial, for example `cat`, when log data is piped into the process from the host side.

## 5. Persistence Model

The database backend is SQLite accessed through `aiosqlite`.

Main tables:
- `events`
- `snapshots`
- `snapshot_nodes`
- `ingest_errors`
- `config`

Persistence goals:
- retain enough structure to reconstruct the full tree for any stored snapshot;
- retain event metadata linked to snapshots;
- retain ingestion errors for operational debugging.

## 6. Ingestion Behavior

On startup the service:
1. loads YAML config;
2. initializes SQLite schema;
3. launches the configured command as a subprocess;
4. reads stdout line by line;
5. extracts JSON records belonging to the analyzer;
6. writes them into SQLite.

If the subprocess exits, the service waits for `restart_delay_seconds` and starts it again.

This allows it to tolerate restarts of `adb logcat` or a temporary mock producer process.

An additional supported deployment mode is host-side piping:
- the host runs `adb logcat -s AccessTree`;
- the service receives the stream through process `stdin`;
- config uses `cat` as the ingest command so the service reads the incoming pipe transparently.

## 7. API

### 7.1 Health Endpoint

`GET /api/health`

Purpose:
- basic liveness check;
- visibility into effective command and database path.

### 7.2 Snapshot List Endpoint

`GET /api/snapshots`

Purpose:
- provide a lightweight list for the sidebar UI;
- avoid returning full node payloads in the list call.
- expose only completed snapshots so the UI does not show partially ingested trees.

Response content:
- snapshot id
- timestamp
- package name
- root class name
- node count
- completion flag
- linked event summary if available

Operational limit:
- the list endpoint exposes at most 200 completed snapshots per request, even if configuration requests a larger page size.
- pagination is provided through `offset`, allowing the client to request older history without loading everything at once.

### 7.3 Snapshot Detail Endpoint

`GET /api/snapshots/{snapshot_id}`

Purpose:
- load one complete snapshot with all nodes and linked event summary.

Response content:
- snapshot metadata
- event metadata
- full node list

### 7.4 Config Endpoints

`GET /api/config/{key}`

Purpose:
- load persisted UI-side configuration values.

`PUT /api/config/{key}`

Purpose:
- save persisted UI-side configuration values.

Current stored key:
- `filter`

## 8. Web UI

The UI is served as static files under `/ui`.

Design goals:
- no frontend build pipeline;
- easy local deployment;
- enough interactivity to inspect complex trees.

Current UI behavior:
- left panel shows snapshot history;
- clicking a snapshot loads full details;
- center panel renders snapshot metadata plus a split view with a scaled screen map on the left and the node tree on the right;
- right panel contains a textarea-based field filter editor and apply button;
- controls allow expand all, collapse all, and text search;
- matching nodes are highlighted;
- the screen map draws node rectangles from `boundsInScreen`, scaled into a phone-shaped viewport;
- rectangle colors are derived from a stable hash of `viewIdResourceName` or `className`, varying hue while keeping saturation and lightness fixed;
- rectangle labels prefer node `text`, then `hintText`, then `contentDescription`, with a short node name used only as a final fallback;
- hovering a tree node highlights the corresponding rectangle in the screen map;
- the screen-map panel remains sticky near the top edge of the center column while the tree column continues scrolling;
- clicking the screen map resolves all nodes whose bounds contain the pointer and activates the smallest one, then expands all parents of the corresponding tree node, scrolls the tree to that node, and briefly flashes the node background for orientation;
- search is performed against the serialized node object so it covers ids, texts, hints, descriptions, flags, and other properties;
- field-filter lines starting with `-` remove matching fields from displayed JSON objects;
- field-filter lines starting with `-?` remove matching fields only when the current value is `null`;
- nested field paths use dot notation, for example `-boundsInScreen.left`;
- lines starting with `#` are comments;
- the filter is persisted in SQLite through the `config` table;
- `availableActions` are normalized to readable short names for display in the JSON viewer while preserving the original underlying node data for tree rendering and search;
- node JSON uses `text` plus `textIsMasked` for displayed text values, while the ingester still accepts legacy `textMasked` input for compatibility with older analyzer logs.

## 9. Docker Packaging

The service ships with:
- `Dockerfile`
- `build.sh`
- `run.sh`

Container goals:
- reproducible local execution;
- simple mounting of config file;
- local persistence through mounted `/data`.

The default published address for `run.sh` is:
- `127.0.0.1:8181`

For environments where Docker should not access `adb` directly, a host-side helper script can be used to stream `adb logcat` into `docker run -i ...`.

## 10. Testing Strategy

Test layers:
- parser unit tests for log extraction;
- API integration tests with a local mock log producer;
- docker integration test that builds the image and verifies ingestion and API behavior inside a container.

The docker integration test uses a mock script instead of real `adb logcat`.

This keeps the test deterministic and independent of attached Android devices.

## 11. Non-Goals

This service does not currently:
- push commands back to the Android analyzer;
- modify device state;
- stream live websocket updates;
- implement authentication;
- perform cross-device aggregation;
- provide advanced analytics beyond browsing stored snapshots.

## 12. Success Criteria

The service is successful if a user can:
- point it at an `adb logcat` command;
- let it ingest analyzer logs continuously;
- open `/ui`;
- browse snapshot history;
- inspect one snapshot as a property-rich tree;
- search inside the tree and identify relevant UI anchors.
