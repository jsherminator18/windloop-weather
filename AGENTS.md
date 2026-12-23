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

- Run applicable local checks that do not compile the app, such as `git diff --check`, `bash scripts/codex-android.sh spotlessCheck`, shell syntax checks, and workflow YAML validation.
- Batch requested changes before starting a GitHub Actions build. Use GitHub Actions for app compilation, APK builds, and tests that require compilation. Compile locally only if the user explicitly asks.
- The tagged beta workflow checks formatting, runs Standard (`basic`) unit tests, and builds the Standard APK before publishing. For stable releases, use GitHub Actions for relevant Standard Android checks. Report any checks you could not run.
- Review the diff for every change.
- Keep personal information, credentials, API secrets, and signing keys out of Git.
