# Weather Radar Preview guide

Weather Radar Preview is a personal Android fork of [Breezy Weather](https://github.com/breezy-weather/breezy-weather). The integrated radar builds on the full-screen map from [upstream pull request #2928](https://github.com/breezy-weather/breezy-weather/pull/2928).

- [Install the Standard preview APK](../INSTALL.md)
- [Use the Radar card and expanded map](RADAR.md)
- [Configure weather providers that need API keys](../HELP.md#weather-sources-in-the-preview)

## Build and check the preview

In Codex Cloud, use a checkout of the [`radar/upstream-preview` branch](https://github.com/jsherminator18/breezy-weather-radar/tree/radar/upstream-preview). Run these commands from the checkout root.

- `bash scripts/codex-android.sh --setup-only` provisions the pinned Java and Android SDK toolchain and checks Gradle availability. Dependencies and toolchain downloads require network access on a fresh environment.
- `bash scripts/check-radar-preview.sh` checks formatting and shell script syntax, parses the workflow YAML when PyYAML is available, and compiles Kotlin for Standard and Freenet.
- `bash scripts/package-radar-preview.sh` builds and verifies a signed Standard APK at `app/build/outputs/apk/basic/release/weather-radar-preview.apk`. The local test key stays in the Android tool directory for subsequent builds.

Enable the tracked pre-push hook in each clone with `git config --local core.hooksPath .githooks`. It checks a clean checkout of the preview commit being pushed. GitHub Actions packages and signs the preview and checks the Radar shortcut in both packaged toolbar layouts. The workflow checks live tile delivery separately because it depends on external services. [Preview workflow](https://github.com/jsherminator18/breezy-weather-radar/actions/workflows/radar-preview.yml)

## Publish a public preview

Push the tested commit to `radar/upstream-preview`, then create and push a unique tag starting with `radar-preview-`, such as `radar-preview-6.2.3-1`. GitHub Actions builds the tagged commit and publishes a prerelease with the Standard APK and its SHA-256 checksum. Branch pushes continue to produce development artifacts. [Public releases](https://github.com/jsherminator18/breezy-weather-radar/releases)

## Bring in upstream updates

1. Add the upstream remote once with `git remote add upstream https://github.com/breezy-weather/breezy-weather.git`.
2. Fetch new releases with `git fetch upstream --tags`. Start an update branch from the latest `radar/upstream-preview`, then merge the chosen upstream release tag there.
3. Resolve conflicts and review the integrated Radar card, source settings, package ID, and attribution. Run the preview checks and try the signed Standard APK on a phone.
4. Merge the tested update into `radar/upstream-preview`. Tag that commit when it is ready for a public preview.

## Data and attribution

The fork retains Breezy Weather’s [LGPL-3.0 license](../LICENSE) and upstream attribution. [LibreWXR](https://librewxr.net/#licensing) provides radar imagery under CC BY 4.0. Italian radar imagery is credited to Radar-DPC and uses CC BY-SA 4.0. Satellite-derived observed precipitation is from NOAA Enterprise Rain Rate (RRQPE). The basemap is [OpenFreeMap](https://openfreemap.org/) with data from OpenStreetMap contributors.
