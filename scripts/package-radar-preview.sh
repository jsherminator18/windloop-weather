#!/usr/bin/env bash
set -euo pipefail

bash scripts/codex-android.sh "$@" :app:assembleBasicRelease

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
            -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=Windloop Weather Beta'
    )
fi

apk_dir=app/build/outputs/apk/basic/release
unsigned="$apk_dir/app-basic-universal-release-unsigned.apk"
signed="$apk_dir/windloop-weather-beta.apk"
build_tools="$ANDROID_HOME/build-tools/37.0.0"

"$build_tools/apksigner" sign --ks "$key" --ks-pass pass:android --ks-key-alias radar-preview \
    --out "$signed" "$unsigned"
"$build_tools/apksigner" verify --verbose "$signed"
"$build_tools/zipalign" -c -P 16 4 "$signed"

analyzer="$ANDROID_HOME/cmdline-tools/19.0/bin/apkanalyzer"
test "$("$analyzer" manifest application-id "$signed")" = io.github.jsherminator18.weatherradarpreview
test "$("$analyzer" manifest debuggable "$signed")" = false
python3 - "$build_tools/aapt2" "$signed" <<'PY'
import re
import subprocess
import sys

aapt, apk = sys.argv[1:]
badging = subprocess.check_output([aapt, "dump", "badging", apk], text=True)
if not re.search(r"^launchable-activity: .* label='Windloop Weather Beta'", badging, re.M):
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
sha256sum "$signed"
