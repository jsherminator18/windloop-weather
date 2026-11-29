#!/usr/bin/env bash
set -euo pipefail

bash scripts/codex-android.sh :app:assembleFreenetRelease

toolchain=${BREEZY_ANDROID_DIR:-/workspace/.breezy-android}
export JAVA_HOME="$toolchain/jdk-21"
export ANDROID_HOME="$toolchain/sdk"

key="$toolchain/radar-preview.p12"
if [[ ! -s "$key" ]]; then
    # This key signs test builds. Keep it outside the checkout and CI caches.
    (
        umask 077
        "$JAVA_HOME/bin/keytool" -genkeypair -storetype PKCS12 -keystore "$key" \
            -storepass android -keypass android -alias radar-preview \
            -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=Weather Radar Preview'
    )
fi

apk_dir=app/build/outputs/apk/freenet/release
unsigned="$apk_dir/app-freenet-universal-release-unsigned.apk"
signed="$apk_dir/weather-radar-preview.apk"
build_tools="$ANDROID_HOME/build-tools/37.0.0"

"$build_tools/apksigner" sign --ks "$key" --ks-pass pass:android --ks-key-alias radar-preview \
    --out "$signed" "$unsigned"
"$build_tools/apksigner" verify --verbose "$signed"
"$build_tools/zipalign" -c -P 16 4 "$signed"

analyzer="$ANDROID_HOME/cmdline-tools/19.0/bin/apkanalyzer"
test "$("$analyzer" manifest application-id "$signed")" = io.github.jsherminator18.weatherradarpreview
test "$("$analyzer" manifest debuggable "$signed")" = false
sha256sum "$signed"
