# LittleBrotherPuppetAndroid Specification

## 1. Summary

LittleBrotherPuppetAndroid is the project name. The installed Android application is presented to the user as `LitBro Puppet` and executes built-in hardcoded Accessibility scenarios.

It is intentionally separate from the analyzer project. The analyzer is used to study UI structure and discover selectors. LittleBrotherPuppetAndroid is used to apply already decided rules and actions at runtime on the device.

The application is local-only and does not send any data to the network.

## 2. Product Goals

Primary goals:
- run an `AccessibilityService` for a small set of predefined scripts;
- give each script its own tab with a package name and enable switch;
- allow script-specific sub-toggles when a built-in scenario contains multiple behaviors;
- show a simple dashboard with event and action counters;
- write readable operational logs to `logcat`;
- keep the code structured so new built-in scripts can be added with the same UI pattern.

Secondary goals:
- reuse selector knowledge learned in the analyzer project;
- make debugging easy over USB through `adb logcat`;
- keep the implementation compact and maintainable.

## 3. Non-Goals

At this stage the app does not do the following:
- no JSONL capture;
- no inspector UI;
- no snapshot browser;
- no export logs feature;
- no mock mode;
- no network access;
- no user-defined scripting language yet;
- no overlay windows;
- no gesture injection;
- no unrestricted global Back/Home actions beyond hardcoded escape flows.

## 4. User Interface

The app uses a single-module Compose UI with a shared tab layout.

Tabs:
1. `Главная`
2. `Не смотрим каналы в Max`
3. `Не смотрим видео в Instagram`

### 4.1 Main Tab

The main tab shows:
- total observed Accessibility events from packages owned by enabled scripts;
- total performed actions;
- last event package;
- last event type;
- last action;
- last log message;
- last error;
- current enabled or disabled state and package of each built-in script.

It also exposes a button that opens system Accessibility settings.

### 4.2 Script Tabs

Every script tab uses the same layout:
- script title;
- script description;
- `Package name` text field;
- `Enable script` switch;
- zero or more script-specific toggle rows;
- button to open system Accessibility settings.

This layout is driven by a shared in-code script catalog so later tabs can be added without inventing new screen structure.

## 5. Settings Model

Settings are stored in `SharedPreferences`.

Per script the app stores:
- configured package name;
- enabled flag.
- per-script boolean options for additional built-in behaviors.

There is no longer any global analyzer-style settings such as:
- target package picker;
- log file toggles;
- text masking;
- mock mode;
- export options.

## 6. Script Catalog

Scripts are defined in a central catalog with:
- stable script id;
- title resource;
- description resource;
- default package name;
- minimum check interval;
- implemented flag;
- optional per-script toggle definitions.

Current catalog entries:
- `MAX_NO_CHANNELS`
- `INSTAGRAM_NO_VIDEO`

This catalog is used both by the UI and by the service dispatcher.

## 7. Accessibility Service

The runtime logic is implemented in a single `AccessibilityService`.

The service:
- subscribes to
  - `TYPE_WINDOW_STATE_CHANGED`
  - `TYPE_WINDOW_CONTENT_CHANGED`
  - `TYPE_VIEW_CLICKED`
  - `TYPE_VIEW_SCROLLED`
  - `TYPE_VIEW_FOCUSED`
- enables `FLAG_REPORT_VIEW_IDS`;
- filters incoming events by enabled script package names;
- moves heavy work to a background `HandlerThread`;
- runs script checks independently per script with throttling;
- logs every important step to `logcat`.

Per relevant event the service:
1. determines which enabled scripts match the event package;
2. records event statistics;
3. runs each matching script if its throttle window allows it;
4. records actions and errors.

## 8. Implemented Script Logic

## 8.1 Не смотрим каналы в Max

Default package:
- `ru.oneme.app`

Detection:
- `ru.oneme.app:id/oneme_toolbar_subtitle` exists;
- subtitle text matches the pattern of subscribers count such as `102 505 подписчиков`;
- `ru.oneme.app:id/oneme_message_input_edit_text` does not exist.

Action:
- perform `ACTION_CLICK` on `ru.oneme.app:id/oneme_left_icon_button`

Throttle:
- no more often than once every `100 ms`

Logging examples:
- event received;
- channel not detected;
- channel detected but message input exists;
- channel detected and back click executed;
- channel detected but back button not found;
- click failed.

## 8.2 Не смотрим видео в Instagram

Default package:
- `com.instagram.android`

The script exposes two additional boolean options:
- `Возвращаемся из Reels на главную`
- `Возвращаемся из развёрнутого Reels`

Shared throttle:
- no more often than once every `100 ms`

Detection for standard Reels:
- `com.instagram.android:id/clips_viewer_view_pager` is visible;
- `com.instagram.android:id/clips_media_component` is visible;
- `com.instagram.android:id/clips_video_container` is visible;
- `com.instagram.android:id/clips_tab` is visible and selected;
- `com.instagram.android:id/feed_tab` is visible and clickable.

Action for standard Reels:
- click `com.instagram.android:id/feed_tab`

Detection for expanded Reels without Home:
- `com.instagram.android:id/clips_viewer_view_pager` is visible;
- `com.instagram.android:id/clips_media_component` is visible;
- `com.instagram.android:id/clips_video_container` is visible;
- `com.instagram.android:id/comment_composer_text_view` is visible;
- `com.instagram.android:id/feed_tab` is absent.

Two-step action for expanded Reels:
1. perform Android global `Back`
2. enter a waiting state
3. on following events, when `com.instagram.android:id/feed_tab` appears, click `Дом`

This waiting state is kept in memory inside the service and is reset when the Home click succeeds or when the Instagram script is disabled.

## 9. Statistics Model

The app keeps in-memory runtime stats via a repository backed by `StateFlow`.

Tracked fields:
- `observedEventsCount`
- `actionsCount`
- `lastEventPackage`
- `lastEventType`
- `lastAction`
- `lastLogMessage`
- `lastError`

The main screen reads this state directly and updates live while the service runs.

## 10. Logging

The app writes human-readable logs with tag:
- `LittleBrotherPuppet`

Purpose:
- USB debugging via `adb logcat`;
- understanding why a script did or did not trigger;
- seeing service lifecycle changes and runtime failures.

The format is intentionally descriptive rather than JSON because this app is meant for runtime behavior debugging, not structural analysis.

## 11. Safety Constraints

- no `INTERNET` permission;
- no cloud sync;
- no analytics;
- no root requirement;
- no overlay UI;
- no gestures;
- no unrestricted global actions;
- actions are limited to targeted node clicks and the hardcoded Android Back used by the expanded Instagram Reels exit flow.

## 12. Extensibility

The project is structured so new built-in scripts can be added in a consistent way:
1. add a new `ScriptId`;
2. register a new `ScriptDefinition` in the catalog;
3. add strings for title and description;
4. implement runtime logic in the service dispatcher.

The tab UI and settings persistence automatically follow the catalog structure, so adding a new script mostly requires code in one place plus its handler.
