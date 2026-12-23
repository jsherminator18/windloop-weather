# Windloop Weather build and release guide

Windloop Weather is a personal Android fork of [Breezy Weather](https://github.com/breezy-weather/breezy-weather). The integrated radar builds on the full-screen map from [upstream pull request #2928](https://github.com/breezy-weather/breezy-weather/pull/2928).

- [Install Windloop Weather or Windloop Weather Beta](../INSTALL.md)
- [Use the Radar card and expanded map](RADAR.md)
- [Configure weather providers that need API keys](../HELP.md#weather-sources-and-api-keys)

## Build and check the beta

Use a checkout of the [`beta` branch](https://github.com/jsherminator18/windloop-weather/tree/beta) for development and run these commands from the repository root.

- `bash scripts/android.sh --setup-only` provisions the pinned Java and Android SDK toolchain and checks Gradle availability. Dependencies and toolchain downloads require network access on a fresh environment.
- `bash scripts/check-formatting-and-compile-kotlin.sh` is an optional local check. It checks formatting and shell script syntax, parses the workflow files when PyYAML is available, and compiles Kotlin only for Standard (`basicRelease`). We keep the Freenet source for upstream merges.
- `bash scripts/package-apk.sh` builds and verifies a Standard APK at `app/build/outputs/apk/basic/release/weather-fork-beta.apk`. The local test signing key stays in the Android tool directory for subsequent builds.

These scripts require x86_64 Linux. Outside GitHub Actions, they download libraries from Google's Maven Central mirror first because Maven Central often rate-limits cloud machines.

GitHub checks formatting, compiles the app, and runs unit tests on every push to any branch and on pull requests from forks. Changes that only touch Markdown files or `docs/` are skipped. [Checks](https://github.com/jsherminator18/windloop-weather/actions/workflows/checks.yml)

For releases, GitHub Actions packages and signs the app and verifies that the APK includes the Radar tile labels and both toolbar layouts. The workflow checks live tile delivery separately because it depends on external services. [Release workflow](https://github.com/jsherminator18/windloop-weather/actions/workflows/release.yml)

To build a development APK on GitHub, open **Actions → Windloop Weather APK → Run workflow**. The manual run uses generic branding and uploads the APK as an Actions artifact. It builds the selected branch in a fork and the latest `beta` commit in Windloop. A push to `beta` without a release tag does not start an APK build.

## Configure your fork

- Local builds and builds in downstream forks use the generic **No Name Weather** name and icon by default. To customize them, set `brand_name` and the launcher icons in `app/src/res_fork`. Set `app.application_id.stable` and `app.application_id.beta` in `gradle.properties` to two distinct Android package IDs you control before publishing.
- The workflow uses the repository it runs in for the source page, release page, and in-app update checks. Tagged builds check their own release channel. Local builds and manual workflow builds leave automatic app update checks disabled.
- Set `app.source_code_link`, `app.releases_link`, `app.install_instructions_link`, or `app.privacy_policy_link` in `gradle.properties` to override the links shown in the app. By default, the workflow links to the source branch, GitHub Releases, this guide, and `PRIVACY.md` in your fork. For local builds, add the links you need in `gradle.properties`.
- Add your own signing secrets to your fork before publishing a tagged APK. The workflow uses the app's configured name in the release title.

Only tagged builds from the Windloop repository select Windloop branding in Actions, and they must be signed with the official Windloop certificate. To preview that branding in a local debug build, run `APP_BRANDING=windloop bash scripts/android.sh :app:assembleBasicDebug`. Set `WINDLOOP_CHANNEL=stable` to preview the stable icon and name.

## Publish a release

Use a permanent PKCS#12 signing key with the alias `windloop`. Store its base64-encoded keystore in the repository Actions secret `WINDLOOP_KEYSTORE_BASE64` and its password in `WINDLOOP_KEYSTORE_PASSWORD`. Keep a separate secure backup of the keystore and password. [Repository Actions secrets](https://github.com/jsherminator18/windloop-weather/settings/secrets/actions)

From a terminal you control, you can create the keystore and upload it with GitHub CLI. Create it in a private folder outside the project so that it can never be committed. Both password prompts should use the same password.

```sh
umask 077
mkdir -p ~/windloop-signing
cd ~/windloop-signing
keytool -genkeypair -storetype PKCS12 -keystore windloop-release.p12 -alias windloop \
  -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=Windloop Weather'
base64 < windloop-release.p12 | tr -d '\n' | gh secret set WINDLOOP_KEYSTORE_BASE64 --repo jsherminator18/windloop-weather
gh secret set WINDLOOP_KEYSTORE_PASSWORD --repo jsherminator18/windloop-weather
```

| Channel | Source branch | Example tag | Release asset |
| --- | --- | --- | --- |
| Stable | `main` | `windloop-v60208` | `windloop-weather.apk` |
| Beta | `beta` | `windloop-beta-60207` | `windloop-weather-beta.apk` |

For a stable release, add the version to `CHANGELOG.md` on `beta`, merge `beta` into `main`, push, and wait for the checks to pass. Then open [**Actions → Publish stable**](https://github.com/jsherminator18/windloop-weather/actions/workflows/publish-stable.yml), choose **Run workflow**, keep `main` selected, and type the version to confirm it. From a computer, run `bash scripts/release-stable.sh <version>` on `main` instead. Both choose an Android version code higher than every existing Stable and Beta code. The release title uses the version shown in the app. GitHub Actions publishes the signed APK and a SHA-256 checksum. A new beta replaces the previous beta on Releases. [Public releases](https://github.com/jsherminator18/windloop-weather/releases)

To publish a beta from GitHub, wait for the checks on `beta` to pass, then open [**Actions → Publish beta**](https://github.com/jsherminator18/windloop-weather/actions/workflows/publish-beta.yml), choose **Run workflow**, and keep `main` selected. It runs the script below on the latest `beta` commit and starts the release.

To publish a beta from a computer, run `bash scripts/release-beta.sh` from a clean, committed `beta` checkout with GitHub CLI and Git access to `origin`. The script stops unless the GitHub checks have passed for the code being released. It checks the stable version and pushes the branch and next beta tag together. For Beta and Stable tags, GitHub Actions checks formatting, runs unit tests, and builds the signed Standard APK before publishing. The script prints an Actions link and saves its output under `build/release-logs/`.

The release workflow supplies the repository’s Issues URL as the NWS user-agent contact for tagged Windloop builds. Forks and local builds use their own `app.report_issue` value if configured. NWS also works with the app name and version alone.

When beta development starts for a new app version, update `windloopVersion` in `app/build.gradle.kts` and add that version’s first beta tag code to `firstBetaCodeByVersion`. For example, `windloop-beta-60217` starts `6.2.5-beta.1` and `windloop-beta-60218` builds `6.2.5-beta.2`. Keep the same starting code for later builds of that app version. Android continues to use the increasing numeric code from the tag for updates.

## Bring in upstream updates

1. Add the upstream remote once with `git remote add upstream https://github.com/breezy-weather/breezy-weather.git`.
2. Fetch new releases with `git fetch upstream --tags`. Start an update branch from the latest `beta`, then merge the chosen upstream release tag there.
3. Resolve conflicts and review the integrated Radar card, source settings, package ID, and attribution. Wait for the GitHub checks to pass and try the signed Standard APK on a phone.
4. Merge the tested update into `beta`. Tag it for a beta release. When the beta is ready for stable, merge it into `main` and tag the merge commit for a stable release.

## Data and attribution

The fork retains Breezy Weather’s [LGPL-3.0 license](../LICENSE) and upstream attribution. [LibreWXR](https://librewxr.net/#licensing) provides radar imagery under CC BY 4.0. Italian radar imagery is credited to Radar-DPC and uses CC BY-SA 4.0. Satellite-derived observed precipitation is from NOAA Enterprise Rain Rate (RRQPE). The basemap is [OpenFreeMap](https://openfreemap.org/) with data from OpenStreetMap contributors.
