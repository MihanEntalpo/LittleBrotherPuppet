# LittleBrotherPuppet Workspace

This repository is a workspace for local Android Accessibility tooling. It groups projects that help inspect third-party app UI structure and apply small built-in runtime restrictions on a device you control.

## Projects

- `AndroidPackageGuiAnalyzer`
  Android diagnostic app. Captures Accessibility events and full node trees for one selected package, writes JSONL to app-private storage and `logcat`, and includes an in-app inspector.
- `PackageGuiAnalyzerWebUI`
  FastAPI service and browser UI for ingesting analyzer JSONL from `adb logcat`, storing it in SQLite, and browsing snapshots on a larger screen.
- `LittleBrotherPuppetAndroid`
  Runtime Android app with hardcoded built-in scripts such as leaving Max channels and escaping Instagram Reels.

## What This Repo Is For

The projects are intentionally split by responsibility:

- `AndroidPackageGuiAnalyzer` is for reverse engineering and selector discovery.
- `PackageGuiAnalyzerWebUI` is for offline or desktop inspection of captured snapshots.
- `LittleBrotherPuppetAndroid` is for running already-decided automation rules on-device.

This keeps analysis tooling separate from the runtime app that performs actions.

## How To Navigate

- Start with each project's own `README.md` and `SPEC.md`.
- `todo.md` contains longer-term ideas for turning hardcoded rules into declarative YAML-driven classification and policy layers.
- `puppet.png` is the source image currently used as the basis for the `LitBro Puppet` launcher icon.

## Repository Hygiene

This workspace is intended to be safe to publish as source code:

- local Android Studio and Gradle artifacts are ignored;
- local Python virtual environments, caches, and SQLite databases are ignored;
- local config files and exported analyzer data are ignored;
- generated APKs are ignored.
