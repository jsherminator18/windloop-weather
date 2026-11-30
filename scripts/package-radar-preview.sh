#!/usr/bin/env bash
set -euo pipefail

if [[ -n "${WINDLOOP_VERSION_CODE:-}" ]]; then
    : "${WINDLOOP_KEYSTORE_BASE64:?Set the permanent Windloop signing keystore secret}"
    : "${WINDLOOP_KEYSTORE_PASSWORD:?Set the permanent Windloop signing password secret}"
fi

bash scripts/codex-android.sh "$@" :app:assembleBasicRelease

toolchain=${BREEZY_ANDROID_DIR:-/workspace/.breezy-android}
export JAVA_HOME="$toolchain/jdk-21"
export ANDROID_HOME="$toolchain/sdk"

channel=${WINDLOOP_CHANNEL:-beta}
if [[ "$channel" == stable ]]; then
    app_id=io.github.jsherminator18.windloopweather
    app_label='Windloop Weather'
    asset=windloop-weather.apk
else
    app_id=io.github.jsherminator18.weatherradarpreview
    app_label='Windloop Weather Beta'
    asset=windloop-weather-beta.apk
fi

if [[ -n "${WINDLOOP_VERSION_CODE:-}" ]]; then
    key=$(mktemp)
    trap 'rm -f -- "$key"' EXIT
    printf '%s' "$WINDLOOP_KEYSTORE_BASE64" | base64 --decode > "$key"
    alias=windloop
    password=env:WINDLOOP_KEYSTORE_PASSWORD
else
    key="$toolchain/radar-preview.p12"
    if [[ ! -s "$key" ]]; then
        # This key is only for local and branch artifacts.
        (
            umask 077
            "$JAVA_HOME/bin/keytool" -genkeypair -storetype PKCS12 -keystore "$key" \
                -storepass android -keypass android -alias radar-preview \
                -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=Windloop Weather Test'
        )
    fi
    alias=radar-preview
    password=pass:android
fi

apk_dir=app/build/outputs/apk/basic/release
unsigned="$apk_dir/app-basic-universal-release-unsigned.apk"
signed="$apk_dir/$asset"
build_tools="$ANDROID_HOME/build-tools/37.0.0"

"$build_tools/apksigner" sign --ks "$key" --ks-pass "$password" --ks-key-alias "$alias" \
    --out "$signed" "$unsigned"
"$build_tools/apksigner" verify --verbose "$signed"
"$build_tools/zipalign" -c -P 16 4 "$signed"

analyzer="$ANDROID_HOME/cmdline-tools/19.0/bin/apkanalyzer"
test "$("$analyzer" manifest application-id "$signed")" = "$app_id"
test "$("$analyzer" manifest debuggable "$signed")" = false
if [[ -n "${WINDLOOP_VERSION_CODE:-}" ]]; then
    test "$("$analyzer" manifest version-code "$signed")" = "$WINDLOOP_VERSION_CODE"
fi
python3 - "$build_tools/aapt2" "$signed" "$app_label" <<'PY'
import re
import subprocess
import sys

aapt, apk, label = sys.argv[1:]
badging = subprocess.check_output([aapt, "dump", "badging", apk], text=True)
if not re.search(rf"^launchable-activity: .* label='{re.escape(label)}'", badging, re.M):
    raise SystemExit("The packaged APK launcher label is incorrect")

resources = subprocess.check_output([aapt, "dump", "resources", apk], text=True)
if re.search(r"\bid/action_open_radar\b", resources):
    raise SystemExit("The packaged APK still contains the Radar toolbar shortcut")

for name, label in (("map_radar", "Radar"), ("action_open_radar", "Open weather map")):
    if not re.search(rf'resource 0x\w+ string/{name}\n\s+\(\) "{label}"', resources):
        raise SystemExit(f"The packaged APK is missing the Radar tile label '{label}'")

menu = re.search(r"menu/activity_main\n((?:\s+\([^\n]+\n)+)", resources)
if not menu or set(re.findall(r"^\s+\((|w640dp)\) \(file\)", menu[1], re.M)) != {"", "w640dp"}:
    raise SystemExit("The packaged APK is missing a home toolbar layout")
print("Verified the home toolbar layouts and Radar tile labels")
PY
if [[ -n "${GITHUB_OUTPUT:-}" ]]; then
    version_name=$("$analyzer" manifest version-name "$signed")
    [[ "$version_name" =~ ^[0-9]+\.[0-9]+\.[0-9]+(-beta\.[1-9][0-9]*)?$ ]]
    printf 'version_name=%s\n' "$version_name" >> "$GITHUB_OUTPUT"
fi
sha256sum "$signed"
