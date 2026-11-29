#!/usr/bin/env bash
set -euo pipefail

for script in scripts/codex-android.sh scripts/package-radar-preview.sh .githooks/pre-push; do
    bash -n "$script"
done

bash scripts/package-radar-preview.sh spotlessCheck :app:compileFreenetReleaseKotlin

toolchain=${BREEZY_ANDROID_DIR:-/workspace/.breezy-android}
python3 - "$toolchain/sdk/build-tools/37.0.0/aapt2" <<'PY'
import re
import subprocess
import sys

aapt = sys.argv[1]
apk = "app/build/outputs/apk/basic/release/weather-radar-preview.apk"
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
