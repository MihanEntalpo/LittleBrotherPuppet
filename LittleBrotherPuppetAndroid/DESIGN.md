# Design

## Overview

LittleBrotherPuppetAndroid is a single-module Android app that runs a small catalog of built-in `AccessibilityService` scenarios. The UI is intentionally simple: one shared dashboard tab plus one tab per built-in scenario.

Unlike the analyzer project, this app does not capture trees, does not serialize JSONL, and does not expose an inspector. It is focused on runtime decision making and actions.

## Key Components

- `ScriptCatalog`: central in-code registry of built-in scenarios, their default packages, titles, descriptions, throttling intervals, implementation status, and optional per-script toggle definitions.
- `SettingsStore`: `SharedPreferences` layer that stores `packageName`, `enabled`, and per-script option flags.
- `AccessTreeService`: background service that receives Accessibility events, filters them by enabled script packages, throttles per-script checks, and executes actions, including the two-step Instagram `Back -> wait Home -> click Home` flow.
- `LogRepository`: in-memory `StateFlow` with runtime counters and last-known operational messages for the main screen.
- `MainActivity` and Compose screens: shared tab UI driven by the same script catalog used by the service.

## Data Flow

1. User configures package names, enables scripts, and toggles script-specific options on script tabs.
2. Settings are persisted through `SettingsStore`.
3. `AccessTreeService` receives Accessibility events and filters them to enabled scripts whose configured package matches the event package.
4. For every matching script, the service applies a per-script throttle and runs the corresponding hardcoded handler on a background thread.
5. Some handlers can keep short-lived in-memory state between events. The Instagram expanded-Reels handler uses this to remember that it has already pressed Back and is now waiting for `Дом`.
6. The service writes readable logcat messages and updates `LogRepository`.
7. The main tab observes `LogRepository` through `StateFlow` and renders live counters and last actions.

## Extensibility

Adding a new script is intended to be uniform:

1. Add a new `ScriptId`.
2. Register a new `ScriptDefinition` in `ScriptCatalog`.
3. Add title and description strings.
4. Implement the new branch in `AccessTreeService.runScript`.

The UI automatically gets a new tab because it iterates over the catalog.

## Safety

- No network permission.
- No overlay windows.
- No unrestricted global actions.
- Actions are limited to targeted node clicks and the hardcoded Android Back used by the Instagram expanded-Reels exit flow.
