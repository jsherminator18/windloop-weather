# AGENTS.md

Windloop Weather is an Android fork of [Breezy Weather](https://github.com/breezy-weather/breezy-weather).

## Project map

Main code is in `app/src/main/kotlin/org/breezyweather/`.

- `ui/radar/`: radar map and playback
- `ui/main/`: home screen
- `ui/details/`: forecast detail pages
- `remoteviews/`: home screen widgets
- `sources/`: weather providers
- `background/updater/`: in-app updates

Elsewhere:

- `data/src/main/sqldelight/`: database. For schema changes, add a new numbered migration. Never edit a released one.
- `app/src/res_windloop*`: Windloop branding
- `scripts/android.sh`: installs the Android tools and runs Gradle on x86_64 Linux
- `.github/workflows/checks.yml`: checks every push to `beta` and `main`. It never publishes.
- `.github/workflows/release.yml`: builds and publishes **every** release. Edit it carefully.

Guides: [build and release](docs/BUILD_AND_RELEASE.md), [adding a weather source](CONTRIBUTING.md#add-a-weather-source).

## Branches and releases

- Use `beta` for development and `main` for stable releases. Merge into `main`, create release tags, or publish releases only when explicitly requested.
- When merging `beta` into `main`, keep `main`'s version of `AGENTS.md`. It is intentionally a short pointer to this file.
- Keep Stable and Beta installable side by side. Preserve app IDs, branding, versioning, signing, release workflows, in-app updates, and existing user data.
- To publish a beta, push to `beta`, wait for the checks to pass, then run `bash scripts/release-beta.sh`. Don't create beta tags by hand. If the script stops, report the reason instead of working around it.
- Before the first beta of a new version, update `windloopVersion` and add its first build number to `firstBetaCodeByVersion` in `app/build.gradle.kts`.
- To publish a stable release, merge `beta` into `main`, push, wait for the checks on `main` to pass, then tag.
- After starting a release or manual build, report the run link if available or the release tag. Do not wait for it to finish unless asked.

## Upstream sync

- Use the latest Breezy Weather release from the requested branch, or use the exact tag or commit if one is specified. Prefer merging upstream releases with their commit history intact.
- Preserve Windloop’s behavior for radar providers, forecasts and charts, animated backgrounds, widgets, global provider defaults and per-location overrides, and refresh and caching.

## Validation and privacy

- Before pushing, run the local checks that do not compile the app: `git diff --check`, `bash scripts/android.sh spotlessCheck`, and `bash -n` on changed shell scripts.
- Compile locally only if the user explicitly asks. GitHub Actions checks formatting, compiles the Standard (`basic`) debug app, and runs unit tests on every push to `beta` or `main`. Changes that only touch Markdown files or `docs/` are skipped.
- Batch related changes into one push. After pushing, wait for the checks to finish and fix any failures your change caused. Report failures you did not cause.
- To run the app's unit tests locally when asked, use `bash scripts/android.sh :app:testBasicDebugUnitTest`. Six number-formatting tests in `weather-unit` fail outside a real device, so GitHub skips them.
- Review the diff for every change. Report any checks you could not run.
- Keep personal information, credentials, API secrets, and signing keys out of Git.
