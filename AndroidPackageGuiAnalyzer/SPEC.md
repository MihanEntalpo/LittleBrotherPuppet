# AndroidPackageGuiAnalyzer Specification

## 1. Project Summary

AndroidPackageGuiAnalyzer is a single-module Android diagnostic application for inspecting the Accessibility tree of one selected third-party Android application on the local device.

Its purpose is not end-user automation. Its purpose is engineering visibility into Accessibility-exposed UI structure:
- which events are emitted;
- which nodes exist in the active window;
- which properties are stable enough to use as selectors;
- how the target application's UI changes between screens and transitions.

The project is designed for local debugging, reverse engineering of UI structure, and analysis of how specific screens can be detected through Accessibility.

## 2. Goals

Primary goals:
- capture Accessibility events for one configured package;
- retrieve `rootInActiveWindow`;
- serialize the node tree into a stable JSONL format;
- write structured JSONL records to logcat and local storage;
- allow in-app browsing of recorded events and trees;
- keep the implementation simple, local-only, and easy to extend.

Secondary goals:
- support offline inspection of exported logs;
- support mock mode for UI testing without a live Accessibility service;
- provide enough statistics to understand capture quality and runtime health.

## 3. Non-Goals

The project explicitly does not do the following at this stage:
- no gesture injection;
- no Back/Home/global actions;
- no overlay windows over other applications;
- no notification interception;
- no logging for all packages;
- no network communication;
- no cloud sync;
- no analytics backend;
- no root-only techniques.

## 4. Intended Use

Typical engineering workflow:
1. Install the app on a device or emulator.
2. Configure one target package.
3. Enable the Accessibility service.
4. Open the target application and interact with it.
5. Observe logcat output and inspect saved snapshots in-app.
6. Export JSONL if deeper offline analysis is required.

This allows an engineer to identify:
- stable `viewIdResourceName` values;
- repeated subtree shapes;
- meaningful `contentDescription` or `hintText` fields;
- screen signatures for transitions and state detection.

## 5. Functional Scope

## 5.1 Settings Screen

The main settings screen must provide:
- input for target package name;
- installed app picker with search;
- button to open Android Accessibility settings;
- toggles for logging behavior;
- button to open inspector;
- button to export logs;
- button to clear logs;
- button to open debug screen.
- script toggles for local automation rules.

Settings currently stored:
- target package
- enable logging
- mask text
- write JSONL
- write logcat
- capture only in foreground
- capture full tree on every event
- mock mode
- `Не читаем каналы в Максе`

Persistence mechanism:
- Android `SharedPreferences`

## 5.2 Accessibility Service

The service is implemented as an `AccessibilityService`.

Responsibilities:
- register required event types;
- retrieve window content;
- filter events by target package;
- optionally require the target package to be foreground;
- debounce noisy content-change events;
- throttle script checks independently from logging capture;
- capture event metadata;
- capture and serialize the current root tree;
- write records into in-memory buffers, logcat, and JSONL.

Watched event types:
- `TYPE_WINDOW_STATE_CHANGED`
- `TYPE_WINDOW_CONTENT_CHANGED`
- `TYPE_VIEW_CLICKED`
- `TYPE_VIEW_SCROLLED`
- `TYPE_VIEW_FOCUSED`

Key runtime behavior:
- only the configured package is processed;
- password fields do not expose plain text;
- if `mask text` is disabled, full text-like fields are serialized instead of previews;
- if `Не читаем каналы в Максе` is enabled, the service inspects the active tree on events no more than once per 100 ms and clicks `ru.oneme.app:id/oneme_left_icon_button` when it detects a Max channel view;
- heavy work is moved off the main thread;
- nodes are recycled as soon as they are serialized.

## 5.3 JSONL Logging

The app writes JSON Lines into app-private storage.

The same logical record format is also emitted to `logcat` when logcat logging is enabled, allowing external tools to ingest the stream directly from `adb logcat`.

Current file:
- `files/access_tree.jsonl`

Record types:
- `event`
- `snapshot_start`
- `node`
- `snapshot_end`
- `error`

Operational properties:
- append-only write model;
- bounded file size;
- suitable for external analysis tools;
- suitable for reloading into the built-in inspector.

## 5.4 In-App Inspector

The inspector allows:
- viewing events;
- selecting event-linked snapshots;
- exploring tree nodes as an indented list;
- searching nodes by visible metadata;
- filtering nodes by common boolean traits;
- seeing a full property panel for a selected node;
- reconstructing the path from root to node.

This screen is intended to make manual selector discovery fast without requiring raw JSON inspection.

## 5.5 Debug Screen

The debug screen exposes runtime counters and error state:
- total event count;
- total snapshot count;
- average nodes per snapshot;
- last target package seen;
- last error string.

This is intended for quick validation that the capture pipeline is alive and stable.

## 5.6 Mock Mode

Mock mode loads a bundled JSONL sample from assets and renders it in the inspector.

Purpose:
- develop the inspector UI without a live service;
- validate search and filters;
- demo the app behavior without reproducing target-app flows.

## 5.7 Scripts

The settings screen exposes a `Scripts` section for opt-in local automation rules.

Current script:
- `Не читаем каналы в Максе`

Detection rule:
- target package is already filtered by the service;
- the active tree contains `ru.oneme.app:id/oneme_toolbar_subtitle`;
- that subtitle text matches `\d+( \d+)? подписчик.*` in spirit, implemented more permissively for grouped thousands;
- the active tree does not contain `ru.oneme.app:id/oneme_message_input_edit_text`.

Action:
- click `ru.oneme.app:id/oneme_left_icon_button`

Performance rule:
- run this check on Accessibility events, but not more often than once every 100 ms.

## 6. Data Model

## 6.1 Event Record

Each captured event stores:
- timestamp
- package name
- event class name
- event type and readable event type name
- event text list
- event content description
- short source node summary
- window id
- password flag
- linked snapshot id if a snapshot was taken

## 6.2 Node Record

Each serialized node stores:
- snapshot-local node id
- parent id
- depth
- class name
- package name
- view id resource name
- serialized text value
- text masking flag
- text length
- content description
- pane title
- state description
- hint text
- error text
- bounds in screen
- booleans such as clickable, scrollable, editable, focused, visible
- child count
- collection info
- collection item info
- range info
- available actions

The node model is intentionally verbose so that offline analysis can be done without re-querying the device.

Text field behavior:
- `text` always stores the serialized node text value;
- when `mask text` is enabled, `text` contains only the preview and `textIsMasked = true`;
- when `mask text` is disabled, `text` contains the full value and `textIsMasked = false`.

## 7. Screen Signature Discovery

One of the core uses of the project is deriving stable UI selectors from Accessibility snapshots.

Typical signals:
- `viewIdResourceName`
- `className`
- `hintText`
- `contentDescription`
- toolbar title/subtitle patterns
- presence or absence of specific action buttons
- coexistence of specific containers in the same snapshot

Example usage:
- detect search screen by presence of a search `EditText` and search results `RecyclerView`;
- detect channel preview by presence of toolbar, follower count, and `Join` button;
- detect open chat by message list plus message input field.

## 8. Architecture

The project currently uses a simple single-module structure.

Main components:
- `MainActivity`
- Compose UI screens
- `MainViewModel`
- `SettingsStore`
- `AccessTreeService`
- `JsonlLogger`
- `JsonlParser`
- `LogRepository`

Data flow:
1. settings are stored in preferences;
2. service reads current settings;
3. service receives an event;
4. service filters or debounces it;
5. service serializes the root tree if needed;
6. data is written to logcat, JSONL, and in-memory repository;
7. inspector loads and parses JSONL for display.

## 9. Performance Strategy

Performance constraints:
- Accessibility events can arrive in bursts;
- content-change events are especially noisy;
- node objects must not be retained;
- inspector should remain usable on-device.

Current mitigations:
- background handler thread for heavy capture work;
- debounce for `TYPE_WINDOW_CONTENT_CHANGED`;
- immediate node recycling;
- bounded in-memory history;
- bounded JSONL file size.

## 10. Safety and Privacy Requirements

Security and privacy constraints are central to the project.

Required behavior:
- no `INTERNET` permission;
- no sending data off-device;
- only one explicit package is logged;
- logs stored only in app-private storage;
- text masking enabled by default;
- password fields must not be stored as plain text.

Rationale:
- keep the tool suitable for local engineering diagnostics;
- reduce accidental over-collection;
- avoid turning the tool into a general-purpose surveillance utility.

## 11. Current Limitations

Known limitations of the current implementation:
- some target applications emit partial or transitional trees during UI animation;
- snapshots may briefly contain overlapping old and new subtrees;
- screen detection should therefore prefer confirmation across multiple snapshots;
- the quality of selectors depends entirely on what the target app exposes through Accessibility;
- current implementation is optimized for inspection and local experimentation, not large-scale long-running capture.

## 12. Expected Future Extensions

Likely next-step extensions:
- stronger privacy masking for `contentDescription`;
- richer export and import flows;
- screen-signature labeling inside the app;
- automatic transition detection based on snapshot rules;
- better storage indexing for larger logs;
- tools for comparing two snapshots or two screen states.

## 13. Success Criteria

The project is successful if an engineer can:
- point it at one target package;
- enable the service without special privileges;
- observe Accessibility events in logcat;
- inspect captured trees in-app;
- export JSONL for offline analysis;
- identify stable UI anchors for navigation or screen classification.
