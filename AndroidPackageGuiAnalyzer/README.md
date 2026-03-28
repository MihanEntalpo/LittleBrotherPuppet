# AndroidPackageGuiAnalyzer

AndroidPackageGuiAnalyzer is an Android application for local debugging of the Accessibility UI structure of a single third-party app on your own device.

The application is intended for engineering diagnostics:
- it listens to Accessibility events from one selected package;
- captures the active window tree;
- serializes nodes into JSONL;
- writes structured JSONL to logcat;
- shows collected snapshots inside the app.

The app does not send data over the network, does not request `INTERNET`, and stores logs only in app-private storage.

## Main Features

- Select one target application by package name.
- Pick the target application from the installed apps list with search by name or package.
- Open Android Accessibility settings to enable the service.
- Enable or disable logging globally.
- Enable masked text mode.
- Enable or disable local scripts.
- Write logs to `logcat`.
- Write logs to a local JSONL file.
- Capture only while the target app is in the foreground.
- Switch between capturing the full tree on every event and capturing only on significant events.
- Inspect saved events and snapshots inside the app.
- Search inside a snapshot by text preview, content description, view id, or class name.
- Filter snapshot nodes by clickability, scrollability, presence of text, or content description.
- View full node details and the path from root to node.
- Export collected logs via Android share sheet.
- Clear all collected logs.
- Open a debug screen with counters and service stats.
- Run the inspector in mock mode using a bundled JSONL example.

## User Screens

## Settings

The main screen contains:
- `Target package name` field
- `Pick app` button to choose from installed applications
- `Open Accessibility Settings`
- `Enable logging`
- `Mask text`
- `Write JSONL file`
- `Write logcat`
- `Capture only when target app in foreground`
- `Capture full tree on every event`
- `Mock mode`
- `Scripts`
- `Не читаем каналы в Максе`
- `Open inspector`
- `Export logs`
- `Clear logs`
- `Debug`

## Inspector

The inspector screen provides:
- recent events list from newest to oldest;
- linked snapshots for events that produced a tree capture;
- tree view of nodes with indentation by depth;
- node search;
- node filters;
- detailed node panel with all captured properties.

## Debug

The debug screen shows:
- total events count;
- total snapshots count;
- average nodes per snapshot;
- last seen target package;
- last recorded error.

## How to Use

1. Build and install the app.
2. Open the app.
3. Select the target package manually or with `Pick app`.
4. Tap `Open Accessibility Settings`.
5. Enable AndroidPackageGuiAnalyzer in Android Accessibility settings.
6. Return to the app and make sure logging is enabled.
7. Open the target app and interact with it.
8. Open `Inspector` to view captured events and trees.
9. Use `Export logs` if you need the JSONL file outside the app.

If you enable `Не читаем каналы в Максе`, the service checks the current tree on incoming events, but not more often than once every 100 ms. When it detects a Max channel screen by toolbar subtitle and the absence of the message input field, it clicks `ru.oneme.app:id/oneme_left_icon_button` to leave that channel screen.

## Build and Install

Build debug APK:

```bash
./gradlew assembleDebug
```

Install on a connected device or emulator:

```bash
./gradlew installDebug
```

The debug APK is also available at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Accessibility Service Setup

1. Launch the app.
2. Tap `Open Accessibility Settings`.
3. Find `AndroidPackageGuiAnalyzer`.
4. Enable the service.
5. Confirm the Android warning dialog if shown.

If the service was already enabled and you changed service code, reinstalling the app is usually not enough. Disable and enable the service again.

## Logs

### Logcat

The app writes structured logs using the tag:

```text
AccessTree
```

View them with:

```bash
adb logcat -s AccessTree
```

If you want to restrict logs to the app process:

```bash
adb logcat --pid=$(adb shell pidof -s com.example.androidpackageguianalyzer) -s AccessTree
```

When `Write logcat` is enabled, snapshot data is emitted as JSONL records in logcat, using the same logical record types as the local file:
- `event`
- `snapshot_start`
- `node`
- `snapshot_end`
- `error`

This makes the log stream directly consumable by `PackageGuiAnalyzerWebUI`.

### JSONL File

The local JSONL file is stored in app-private storage:

```text
/data/data/com.example.androidpackageguianalyzer/files/access_tree.jsonl
```

One line is one JSON object. Record types:
- `event`
- `snapshot_start`
- `node`
- `snapshot_end`
- `error`

You can export the file with the in-app `Export logs` button or copy it via adb:

```bash
adb shell run-as com.example.androidpackageguianalyzer cat /data/data/com.example.androidpackageguianalyzer/files/access_tree.jsonl > access_tree.jsonl
```

## Text Masking

Text masking is enabled by default.

In masked mode:
- full message text is not stored in `text`;
- `textLength` is preserved;
- only a short preview is saved;
- `textIsMasked` is written as `true`.

When `Mask text` is turned off:
- full text is written instead of the short preview;
- `text` contains the full value and `textIsMasked` is written as `false`;
- text-like fields such as `contentDescription`, `hintText`, `paneTitle`, `stateDescription`, and `error` are also stored unmasked;
- password fields still remain excluded.

This is meant to make diagnostics usable while reducing the amount of full user content written to disk.

## Mock Mode

Mock mode lets you open the inspector without enabling the Accessibility service.

When enabled:
- the app reads a bundled sample JSONL snapshot;
- the inspector works against that sample instead of the live log file.

This is useful for UI work on the inspector itself and for testing search and filtering.

## Limitations

- The app captures data only for one explicitly configured package at a time.
- The app does not perform gestures or global actions.
- The only built-in click automation is the optional `Не читаем каналы в Максе` script.
- The app does not create overlay windows.
- The app does not intercept notifications.
- The app currently depends on what the target application exposes through Accessibility.
- Some target apps produce transitional trees during animations, so a single snapshot may briefly contain mixed old and new UI states.

## Privacy and Safety

- No `INTERNET` permission.
- No server sync.
- No background analytics.
- No root required.
- Logs are stored only in app-private storage.
- Password fields are not serialized as plain text.

## Additional Documents

- `SPEC.md` contains the detailed product and technical specification.
- `DESIGN.md` contains the architecture summary.
