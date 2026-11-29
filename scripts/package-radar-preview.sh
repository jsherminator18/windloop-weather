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
radar_id = re.search(r"resource (0x\w+) id/action_open_radar", resources)
radar_title = re.search(r'resource (0x\w+) string/map_radar\n\s+\(\) "Radar"', resources)
menu = re.search(r"menu/activity_main\n((?:\s+\([^\n]+\n)+)", resources)
if not (radar_id and radar_title and menu):
    raise SystemExit("The packaged APK is missing the home toolbar or Radar label")

layouts = re.findall(r"^\s+\((|w640dp)\) \(file\) (\S+)", menu[1], re.M)
if {qualifier for qualifier, _ in layouts} != {"", "w640dp"}:
    raise SystemExit("The packaged APK is missing a home toolbar layout")

for qualifier, path in layouts:
    layout = subprocess.check_output([aapt, "dump", "xmltree", "--file", path, apk], text=True)
    items = re.split(r"\n\s+E: item ", layout)
    radar = next((item for item in items if f"=@{radar_id[1]}" in item), "")
    label = qualifier or "default"
    if not re.search(rf":title\(0x\w+\)=@{radar_title[1]}", radar):
        raise SystemExit(f"The {label} home toolbar is missing its Radar label")
    if not re.search(r":showAsAction\(0x\w+\)=0x00000002", radar):
        raise SystemExit(f"The {label} home toolbar can hide Radar in the overflow menu")
    print(f"Verified the packaged Radar action in the {label} home toolbar")
PY
sha256sum "$signed"
