# Workspace Rules

This directory is a workspace for projects intended to analyze and modify Android application behavior by using `AccessibilityService`.

## Project Documentation

Each project subdirectory must contain its own:
- `README.md`
- `SPEC.md`

Before making changes in a project, read both files to understand:
- what the project is for;
- how it works;
- what constraints and assumptions already exist.

## Change Discipline

If you change project logic, behavior, architecture, or user-facing functionality:
- update the project's `README.md`;
- update the project's `SPEC.md`.

These documents must stay aligned with the actual implementation.

## Project-Specific Verification

If you change `PackageGuiAnalyzerWebUI`, you must run its test suite after the changes.
