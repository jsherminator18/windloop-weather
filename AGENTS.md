# AGENTS.md

Windloop Weather is an Android fork of [Breezy Weather](https://github.com/breezy-weather/breezy-weather).

## Branches and releases

- Use `beta` for development and `main` for stable releases. Merge into `main`, create release tags, or publish releases only when explicitly requested.
- Keep Stable and Beta installable side by side. Preserve app IDs, branding, versioning, signing, release workflows, in-app updates, and existing user data.
- Before tagging a beta, check the latest stable release. The beta’s base version must be higher than stable. When starting a new beta series, update `windloopVersion` and `firstBetaCodeByVersion` so the first build is `-beta.1`.
- After triggering a GitHub Actions workflow, report the run link if available or the release tag. Do not poll or wait for completion unless explicitly asked.

## Upstream sync

- Use the latest Breezy Weather release from the requested branch, or use the exact tag or commit if one is specified. Prefer merging upstream releases with their commit history intact.
- Preserve Windloop’s behavior for radar providers, forecasts and charts, animated backgrounds, widgets, global provider defaults and per-location overrides, and refresh and caching.

## Validation and privacy

- When compilation is needed, batch all requested changes and compile once after the full batch is complete. Compile earlier only if the user explicitly asks.
- Beta release validation runs in GitHub Actions. The tagged workflow checks formatting, runs Standard (`basic`) unit tests, and builds the Standard APK before publishing.
- Before tagging a stable release, run `bash scripts/check-formatting-and-compile-kotlin.sh` and relevant Standard (`basic`) Android tests. Report any checks you could not run.
- Review the diff for every change.
- Keep personal information, credentials, API secrets, and signing keys out of Git.
