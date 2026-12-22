# AGENTS.md

Windloop Weather is an Android fork of [Breezy Weather](https://github.com/breezy-weather/breezy-weather).

## Branches and releases

- Use `beta` for development and `main` for stable releases. Merge into `main`, create release tags, or publish releases only when explicitly requested.
- Keep Stable and Beta installable side by side. Preserve app IDs, branding, versioning, signing, release workflows, in-app updates, and existing user data.

## Upstream sync

- Use the latest Breezy Weather release from the requested branch, or use the exact tag or commit if one is specified. Check Git ancestry, prefer merges that preserve upstream history, and review automatic merges as well as conflicts.
- Preserve Windloop’s behavior for radar providers, forecasts and charts, animated backgrounds, widgets, global provider defaults and per-location overrides, and refresh and caching.

## Validation and privacy

- For Android changes, run `bash scripts/check-formatting-and-compile-kotlin.sh` and relevant tests. Review the diff and report any checks you could not run.
- Keep personal information, credentials, API secrets, and signing keys out of Git.
