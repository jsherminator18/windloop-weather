# Windloop Weather build and release guide

Windloop Weather is a personal Android fork of [Breezy Weather](https://github.com/breezy-weather/breezy-weather). The integrated radar builds on the full-screen map from [upstream pull request #2928](https://github.com/breezy-weather/breezy-weather/pull/2928).

- [Install the Standard beta APK](../INSTALL.md)
- [Use the Radar card and expanded map](RADAR.md)
- [Configure weather providers that need API keys](../HELP.md#weather-sources-in-the-beta)

## Build and check the beta

In Codex Cloud, use a checkout of the [`beta` branch](https://github.com/jsherminator18/windloop-weather/tree/beta). Run these commands from the checkout root.

- `bash scripts/codex-android.sh --setup-only` provisions the pinned Java and Android SDK toolchain and checks Gradle availability. Dependencies and toolchain downloads require network access on a fresh environment.
- `bash scripts/check-radar-preview.sh` checks formatting and shell script syntax, parses the workflow YAML when PyYAML is available, and compiles Kotlin for Standard and Freenet.
- `bash scripts/package-radar-preview.sh` builds and verifies a signed Standard APK at `app/build/outputs/apk/basic/release/windloop-weather-beta.apk`. The local test key stays in the Android tool directory for subsequent builds.

Enable the tracked pre-push hook in each clone with `git config --local core.hooksPath .githooks`. It checks a clean checkout of the beta commit being pushed. GitHub Actions packages and signs the beta and verifies that the APK includes the Radar tile labels and both toolbar layouts. The workflow checks live tile delivery separately because it depends on external services. [Beta workflow](https://github.com/jsherminator18/windloop-weather/actions/workflows/radar-preview.yml)

## Publish a release

Use a permanent PKCS#12 signing key with the alias `windloop`. Store its base64-encoded keystore in the repository Actions secret `WINDLOOP_KEYSTORE_BASE64` and its password in `WINDLOOP_KEYSTORE_PASSWORD`. Keep a separate secure backup of the keystore and password. [Repository Actions secrets](https://github.com/jsherminator18/windloop-weather/settings/secrets/actions)

From a terminal you control, you can create the keystore and upload it with GitHub CLI. Both password prompts should use the same password.

```sh
umask 077
keytool -genkeypair -storetype PKCS12 -keystore windloop-release.p12 -alias windloop \
  -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=Windloop Weather'
base64 < windloop-release.p12 | tr -d '\n' | gh secret set WINDLOOP_KEYSTORE_BASE64 --repo jsherminator18/windloop-weather
gh secret set WINDLOOP_KEYSTORE_PASSWORD --repo jsherminator18/windloop-weather
```

| Channel | Source branch | Example tag | Release asset |
| --- | --- | --- | --- |
| Stable | `main` | `windloop-v60205` | `windloop-weather.apk` |
| Beta | `beta` | `windloop-beta-60207` | `windloop-weather-beta.apk` |

Push the tested commit to its branch, then tag and push that commit. The numeric tag suffix becomes the Android version code. The release title uses the version name embedded in the APK, such as `6.2.4` or `6.2.4-beta.1`. Use a larger code than the previous release in the same channel. GitHub Actions checks the tagged commit’s branch, builds and verifies the signed APK, and publishes it with a SHA-256 checksum. Beta tags produce prereleases. Once the new beta publishes, the workflow removes older Windloop beta entries from Releases and keeps their Git tags. Branch pushes to `beta` produce development artifacts with test signatures. [Public releases](https://github.com/jsherminator18/windloop-weather/releases)

## Bring in upstream updates

1. Add the upstream remote once with `git remote add upstream https://github.com/breezy-weather/breezy-weather.git`.
2. Fetch new releases with `git fetch upstream --tags`. Start an update branch from the latest `beta`, then merge the chosen upstream release tag there.
3. Resolve conflicts and review the integrated Radar card, source settings, package ID, and attribution. Run the beta checks and try the signed Standard APK on a phone.
4. Merge the tested update into `beta`. Tag it for a beta release. When the beta is ready for stable, merge it into `main` and tag the merge commit for a stable release.

## Data and attribution

The fork retains Breezy Weather’s [LGPL-3.0 license](../LICENSE) and upstream attribution. [LibreWXR](https://librewxr.net/#licensing) provides radar imagery under CC BY 4.0. Italian radar imagery is credited to Radar-DPC and uses CC BY-SA 4.0. Satellite-derived observed precipitation is from NOAA Enterprise Rain Rate (RRQPE). The basemap is [OpenFreeMap](https://openfreemap.org/) with data from OpenStreetMap contributors.
