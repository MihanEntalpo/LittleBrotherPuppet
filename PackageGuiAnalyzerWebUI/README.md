# PackageGuiAnalyzerWebUI

PackageGuiAnalyzerWebUI is a FastAPI service that reads JSONL records from `adb logcat`, stores parsed snapshots in SQLite, and provides both an HTTP API and a browser-based UI for viewing captured Accessibility trees from `AndroidPackageGuiAnalyzer`.

## What It Does

- launches a configured log source command, typically `adb logcat -s AccessTree`;
- extracts JSONL records produced by `AndroidPackageGuiAnalyzer`;
- stores events, snapshots, nodes, and ingest errors in SQLite through `aiosqlite`;
- exposes HTTP endpoints for listing snapshots and loading one snapshot in full;
- exposes HTTP endpoints for reading and saving UI configuration entries;
- serves a static Web UI at `/ui`;
- allows browsing snapshots as a tree with expand/collapse, full-text search highlighting, and saved field-filter rules.

## Project Layout

- `package_gui_analyzer_webui/` contains the FastAPI application and static UI.
- `config.example.yaml` shows the expected configuration format.
- `Dockerfile` builds a runnable container image.
- `build.sh` builds the Docker image.
- `run.sh` runs the container on `127.0.0.1:8181` and mounts a config file.
- `tests/` contains parser, API, and docker integration tests.

## Configuration

The service reads YAML configuration.

Example:

```yaml
adb_logcat_command:
  - adb
  - logcat
  - -s
  - AccessTree
database_path: /data/package-gui-analyzer-webui.sqlite3
host: 0.0.0.0
port: 8181
snapshot_list_limit: 200
restart_delay_seconds: 1.0
```

Fields:
- `adb_logcat_command`: command to execute for reading logs. It may be a YAML list or a shell-like string.
- `database_path`: SQLite database file used by the service.
- `host`: FastAPI bind host.
- `port`: FastAPI bind port.
- `snapshot_list_limit`: default maximum number of snapshots returned by the list endpoint.
- `restart_delay_seconds`: restart delay after the log source command exits.

## Running Locally

Install dependencies:

```bash
python3 -m pip install -e '.[test]'
```

Run the service:

```bash
python3 -m package_gui_analyzer_webui.main --config config.example.yaml
```

Open:

```text
http://127.0.0.1:8181/ui/
```

## Host Pipe Mode

If you do not want the service itself to launch `adb`, you can stream analyzer logs from the host and feed them into the service through a pipe.

Use this config:

```yaml
adb_logcat_command:
  - cat
database_path: ./data/package-gui-analyzer-webui.sqlite3
host: 127.0.0.1
port: 8181
snapshot_list_limit: 200
restart_delay_seconds: 1.0
```

Host-side helper script:

```bash
./pipe_adb_logcat.sh /full/path/to/adb
```

Run with local Python:

```bash
./pipe_adb_logcat.sh /full/path/to/adb | python3 -m package_gui_analyzer_webui.main --config ./config.yaml
```

Run with Docker:

```bash
./pipe_adb_logcat.sh /full/path/to/adb | docker run -i --rm \
  -p 127.0.0.1:8181:8181 \
  -v "$(pwd)/config.yaml:/app/config.yaml:ro" \
  package-gui-analyzer-webui:latest
```

In this mode the service reads from `stdin` indirectly through `cat`, while `adb logcat` remains fully on the host side.

## API

### `GET /api/health`

Returns basic service status and effective ingestion command.

### `GET /api/snapshots`

Returns a list of completed snapshots without full node details.

Query parameters:
- `limit`: page size, capped at 200
- `offset`: zero-based offset for pagination

Each item includes:
- snapshot id
- timestamp
- package name
- root class name
- node count
- completion flag
- linked event id and event type if available

Response envelope also includes:
- `limit`
- `offset`
- `nextOffset`

Incomplete snapshots are filtered out at the API level and do not appear in the left sidebar.

### `GET /api/snapshots/{snapshot_id}`

Returns one snapshot with full node details.

The response includes:
- snapshot metadata
- linked event summary
- full node list for tree reconstruction

### `GET /api/config/{key}`

Returns one saved config value by key.

### `PUT /api/config/{key}`

Stores one config value by key.

Current UI usage:
- `filter` stores the textarea content used for hiding noisy fields from displayed JSON objects.

## Web UI

The static UI is served from:

```text
/ui
```

Features:
- left panel with snapshot history;
- center panel with snapshot metadata, a scaled screen-map view, and full node tree;
- right panel with a saved field-filter editor;
- `Expand all` and `Collapse all` controls;
- search field that matches against serialized node properties;
- highlighted nodes where the search query matches;
- screen-map rectangles colored by a stable hash of `viewIdResourceName` or `className`;
- screen-map rectangle labels prefer node `text`, falling back to `hintText`, `contentDescription`, and only then a short node name;
- hovering a node in the tree highlights the corresponding rectangle in the screen map;
- the screen map stays pinned near the top of the center column while the tree is scrolled;
- clicking the screen map chooses the smallest node whose bounds contain the pointer, then expands the matching node in the tree, scrolls to it, and flashes it for quick orientation;
- display filtering rules such as `-rangeInfo` or `-boundsInScreen.left`;
- conditional null-only filtering rules such as `-?text`;
- comment lines starting with `#` inside the filter editor;
- `availableActions` are rendered in a readable form such as `CLICK`, `LONG_CLICK`, `SHOW_ON_SCREEN` instead of raw numeric ids when shown in the JSON view.

Node text fields shown in the UI use the current analyzer schema:
- `text` is the serialized node text value;
- `textIsMasked` tells whether that value is only a preview;
- legacy incoming logs that still use `textMasked` are accepted during ingestion for backward compatibility.

## Docker

Build the image:

```bash
./build.sh
```

Run the container:

```bash
./run.sh /path/to/config.yaml
```

The container is exposed on:

```text
http://127.0.0.1:8181/ui/
```

`run.sh` mounts:
- the config file to `/app/config.yaml`;
- a local `data/` directory to `/data` for SQLite persistence.

If you want Docker plus host-side `adb logcat`, use the host pipe mode shown above instead of `run.sh`.

## Tests

Run tests locally:

```bash
python3 -m pytest
```

Test coverage includes:
- parser unit tests;
- API ingest roundtrip tests with a mock log source;
- docker integration test that builds the image and runs the service in a container with a mock log source instead of real `adb logcat`.

If Docker is not available, the docker integration test is skipped.

## Relationship To AndroidPackageGuiAnalyzer

`AndroidPackageGuiAnalyzer` now emits JSONL snapshot records to `logcat` under the `AccessTree` tag. This service is built to consume those records directly, so the Android app and this Web UI can work together without any custom transport layer.
