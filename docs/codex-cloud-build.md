# Build Breezy Weather in Codex Cloud

The Phase 1 baseline is upstream `main` at `118b5d82be000c847c5c124bbeabef39e4644c1b`. The build uses upstream's **Basic Debug** variant with the default fork configuration. Upstream supplies the debug package ID `org.breezyweather.debug`, so Android can install it alongside the official release package `org.breezyweather`. Debug APKs can update an earlier build only when the signing certificate matches.

## Reusable environment

- Select this GitHub fork as a repository in a saved **Codex Cloud** environment. This setup targets x86-64 Linux.
- Use restricted network access with the **Package managers** preset plus `jitpack.io` and `www.jitpack.io`. The repository uses Google Maven, Maven Central, Gradle Plugin Portal, and `www.jitpack.io`. Google hosts the Android SDK, and the Gradle and Temurin downloads also use GitHub release assets.
- Run `bash scripts/codex-android.sh --setup-only` from a checkout of this setup branch to provision Java and the Android SDK. It uses the managed HTTPS proxy and Java trust store when required by the environment. It accepts the Android SDK licenses when installing the SDK.
- Keep `/workspace/.breezy-android` in the environment snapshot if the setup UI supports it. The directory holds the JDK and SDK plus the Gradle wrapper distribution, downloaded dependencies, and task output cache. The script provisions an empty directory on demand. Set `BREEZY_ANDROID_DIR` to use another absolute path. Keep `android-user/debug.keystore` private if you preserve it for test APK updates.
- Save and publish the environment configuration from its settings for future tasks. When starting from it, select the development branch or use a separate clean checkout for baseline comparisons. The script and package-manager preset are sufficient to repopulate the build cache when the snapshot is unavailable.

The setup downloads Temurin JDK 21.0.13.1+2 and Android command-line tools 19.0 with checksum verification. The Android Gradle build pins compile SDK 37.2 and Build Tools 37.0.0. The build uses the project's Gradle 9.9.2 wrapper and Android Gradle Plugin 9.5.3. SDK Manager installs the available Platform Tools release for optional device tooling.

## Compile the upstream baseline

From a checkout containing the setup script, create a clean upstream worktree and run the script against it. The APK build uses that worktree's source and Gradle wrapper.

```bash
setup_checkout=$(pwd -P)
baseline=118b5d82be000c847c5c124bbeabef39e4644c1b
git fetch https://github.com/breezy-weather/breezy-weather.git main
git worktree add --detach ../breezy-upstream-baseline "$baseline"
cd ../breezy-upstream-baseline
git rev-parse HEAD
git status --porcelain
bash "$setup_checkout/scripts/codex-android.sh"
git status --porcelain
```

The build enables Gradle's task output cache and defaults to `:app:assembleBasicDebug`. Optionally pass Gradle arguments and tasks. For example, `--offline :app:assembleBasicDebug` checks whether this environment already has the dependencies. The universal APK contains native libraries for ARM and x86 phones and emulators. It supports Android 7.0 and newer, as specified by the project's minimum SDK.

```bash
apk=app/build/outputs/apk/basic/debug/app-basic-universal-debug.apk
tools="${BREEZY_ANDROID_DIR:-/workspace/.breezy-android}/sdk/build-tools/37.0.0"
"$tools/apksigner" verify --verbose "$apk"
"$tools/aapt2" dump badging "$apk" | sed -n '1,6p'
sha256sum "$apk"
```

The checksum identifies a specific file. Builds from separately provisioned environments can use different debug signing keys and can produce different checksums.

## Baseline verification

Codex Cloud assembled the universal Basic Debug APK from the pinned upstream commit with the fork defaults. The APK is signed with an Android debug certificate, contains all four supported architectures, and passes Android's signature and alignment checks. The package is `org.breezyweather.debug`, version `6.2.3-r6380`. Android shows the default fork app label, **No Name Weather**.

A separate checkout provisioned from an empty tool directory also produced a verified APK. A repeat build with `--offline` confirmed that the Gradle dependency cache was populated. `spotlessCheck` passed. The upstream `:weather-unit:testDebugUnitTest` run had six failures out of 17 because the tests call Android's `android.icu.text.NumberFormat` in the JVM test environment. Device installation and launch are separate checks.

Open the baseline workflow run while signed in to GitHub. Download the artifact ZIP, extract `app-basic-universal-debug.apk`, and open it on your phone. The run builds the pinned upstream commit in a clean worktree and keeps its APK artifact for 14 days. [Baseline workflow run](https://github.com/jsherminator18/breezy-weather-radar/actions/runs/46295287795#artifacts)

## How the existing workflows fit

| Workflow | Build coverage |
| --- | --- |
| [Pull request CI](../.github/workflows/pull-request.yml) | Using Ubuntu 26.04, Temurin, and Gradle caching, checks dependencies and formatting, assembles Basic Debug with upstream branding, and uploads a universal APK. It runs for pull requests targeting `main` or `dev`. |
| [Push CI](../.github/workflows/push.yml) | On `main` and version tags, checks formatting and assembles Basic Release. Signing, the Freenet APK, and drafting the release are gated on an upstream version tag. |

The fork can reuse the existing Java, Gradle, and artifact steps in a fork-specific workflow. For redistributable modified APKs, use the fork configuration with distinct identity and branding and retain the upstream license and attribution. [Upstream fork requirements](../README.md#-license)

## Keep the fork current

Keep the fork's `main` aligned with upstream and the radar work on a development branch. Fetch upstream when starting an update and review its changes to build files, the weather screen, and settings before merging into the development branch. Use an integration branch to resolve conflicts and verify the APK before merging the update. Keep one fork signing key for builds that should update in place. Use a direct fast-forward when advancing the fork's aligned `main`.
