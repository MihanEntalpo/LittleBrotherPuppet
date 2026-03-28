# LittleBrotherPuppetAndroid

`LitBro Puppet` is the user-facing Android app name for the `LittleBrotherPuppetAndroid` project. It executes built-in Accessibility-based scenarios for selected third-party apps on your own device.

It is a runtime companion to the analyzer project, not a diagnostics tool. This app does not capture JSONL snapshots, does not include an inspector, and does not export logs. Its job is to watch configured applications and run hardcoded actions when a built-in rule matches.

## What It Does

- runs an `AccessibilityService`;
- listens only to packages configured on enabled scenario tabs;
- shows a main dashboard with total observed events and total performed actions;
- provides one tab per built-in scenario with its own package name and enable switch;
- writes readable log messages to `logcat` for debugging.

Current built-in scenarios:
- `Не смотрим каналы в Max`
- `Не смотрим видео в Instagram`

## Screens

### Main

The main tab shows:
- total received Accessibility events from configured target packages;
- total performed actions;
- last package and event type;
- last action;
- last log message;
- last error;
- current state of each built-in scenario.

It also contains a button to open Android Accessibility settings.

### Script Tabs

Each script gets its own tab with the same layout:
- script title and short description;
- `Package name` field;
- enable or disable switch;
- script-specific extra toggles when the scenario exposes additional behaviors;
- button to open Android Accessibility settings.

Current tabs:
- `Не смотрим каналы в Max`
- `Не смотрим видео в Instagram`

## Current Logic

### Не смотрим каналы в Max

Default package:

```text
ru.oneme.app
```

When enabled, the service checks incoming Accessibility events for this package, but not more often than once every 100 ms for this script. It treats the current screen as a public channel when:
- `ru.oneme.app:id/oneme_toolbar_subtitle` exists and matches a subscribers pattern;
- `ru.oneme.app:id/oneme_message_input_edit_text` is absent.

When both conditions hold, the app clicks:

```text
ru.oneme.app:id/oneme_left_icon_button
```

### Не смотрим видео в Instagram

Default package:

```text
com.instagram.android
```

The script tab contains:
- a common enable switch for the whole Instagram scenario;
- `Возвращаемся из Reels на главную`;
- `Возвращаемся из развёрнутого Reels`.

When `Возвращаемся из Reels на главную` is enabled, the service checks Instagram events no more often than once every 100 ms. If it detects the standard Reels screen and the `Дом` button is visible, it clicks `com.instagram.android:id/feed_tab`.

When `Возвращаемся из развёрнутого Reels` is enabled, the service detects the expanded Reels screen where the bottom `Дом` button is not visible but the comment composer is present. In that case it performs Android Back, waits for `com.instagram.android:id/feed_tab` to appear, and then clicks `Дом`.

## How To Use

1. Build and install the application.
2. Open the app.
3. Go to each script tab and confirm or change the package name.
4. Enable the scenarios you want.
5. Open `Открыть настройки Accessibility`.
6. Enable `LitBro Puppet` in Android Accessibility settings.
7. Return to the target app and interact with it.
8. Watch the main tab counters and `logcat` output.

If you reinstall or change service code, disable and enable the Accessibility service again. Android often keeps the old service instance until you toggle it manually.

## Build

```bash
./gradlew assembleDebug
```

Install:

```bash
./gradlew installDebug
```

APK path:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Logcat

The app writes logs with the tag:

```text
LittleBrotherPuppet
```

View them with:

```bash
adb logcat -s LittleBrotherPuppet
```

Only this app process:

```bash
adb logcat --pid=$(adb shell pidof -s com.example.littlebrotherpuppetandroid) -s LittleBrotherPuppet
```

Typical messages:
- service connected;
- event received for a matching package;
- channel detected in Max;
- Reels detected in Instagram;
- Android Back executed for expanded Reels;
- waiting for Home after Back;
- click executed;
- click failed;
- runtime errors.

## Constraints

- no `INTERNET` permission;
- no server communication;
- no overlay windows;
- no gesture injection;
- no user-defined scripts yet;
- only hardcoded built-in logic.

Current built-in actions:
- targeted node clicks;
- Android global Back for the expanded Instagram Reels escape path.

## Documents

- [SPEC.md](SPEC.md)
