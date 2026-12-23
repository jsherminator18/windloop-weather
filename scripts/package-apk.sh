#!/usr/bin/env bash
set -euo pipefail

# Builds, signs, and verifies the Standard APK. release.yml uses this for every release.

if [[ -n "${WINDLOOP_VERSION_CODE:-}" ]]; then
    : "${WINDLOOP_KEYSTORE_BASE64:?Set the permanent Windloop signing keystore secret}"
    : "${WINDLOOP_KEYSTORE_PASSWORD:?Set the permanent Windloop signing password secret}"
fi

bash scripts/android.sh "$@" :app:assembleBasicRelease

toolchain=${BREEZY_ANDROID_DIR:-/workspace/.breezy-android}
export JAVA_HOME="$toolchain/jdk-21"
export ANDROID_HOME="$toolchain/sdk"

channel=${WINDLOOP_CHANNEL:-beta}
branding=${APP_BRANDING:-fork}
if [[ "$branding" == windloop ]]; then
    property_prefix=windloop
    app_resources="app/src/res_windloop_$channel/values/strings.xml"
    asset_base=windloop-weather
else
    property_prefix=app
    app_resources=app/src/res_fork/values/strings.xml
    asset_base=weather-fork
fi
app_id=$(awk -F= -v key="$property_prefix.application_id.$channel" '$1 == key { print $2 }' gradle.properties)
if [[ "$channel" == beta ]]; then
    asset_base+=-beta
fi
asset=${APP_RELEASE_ASSET:-$asset_base.apk}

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
if [[ "$branding" == windloop && -n "${WINDLOOP_VERSION_CODE:-}" ]]; then
    expected_certificate=$(awk -F= '$1 == "windloop.signing_certificate_sha256" { print $2 }' gradle.properties)
    certificate_report=$("$build_tools/apksigner" verify --print-certs "$signed")
    actual_certificate=$(awk '/certificate SHA-256 digest:/ { print $NF }' <<< "$certificate_report")
    if [[ "$actual_certificate" != "$expected_certificate" || -z "$expected_certificate" ]]; then
        echo "Tagged Windloop releases must use the official signing certificate." >&2
        exit 1
    fi
fi
"$build_tools/zipalign" -c -P 16 4 "$signed"

analyzer="$ANDROID_HOME/cmdline-tools/19.0/bin/apkanalyzer"
test "$("$analyzer" manifest application-id "$signed")" = "$app_id"
test "$("$analyzer" manifest debuggable "$signed")" = false
if [[ -n "${WINDLOOP_VERSION_CODE:-}" ]]; then
    test "$("$analyzer" manifest version-code "$signed")" = "$WINDLOOP_VERSION_CODE"
fi
python3 - "$build_tools/aapt2" "$signed" "$app_resources" <<'PY'
import os
import re
import subprocess
import sys
from xml.etree import ElementTree

aapt, apk, app_resources = sys.argv[1:]
app_label = ElementTree.parse(app_resources).findtext("./string[@name='brand_name']")
if not app_label or "\n" in app_label or "\r" in app_label:
    raise SystemExit("Set a single-line brand_name in the channel's resources")
badging = subprocess.check_output([aapt, "dump", "badging", apk], text=True)
if not re.search(rf"^launchable-activity: .* label='{re.escape(app_label)}'", badging, re.M):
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
if output_path := os.environ.get("GITHUB_OUTPUT"):
    with open(output_path, "a") as output:
        print(f"app_label={app_label}", file=output)
PY
if [[ -n "${GITHUB_OUTPUT:-}" ]]; then
    version_name=$("$analyzer" manifest version-name "$signed")
    [[ "$version_name" =~ ^[0-9]+\.[0-9]+\.[0-9]+(-beta\.[1-9][0-9]*)?$ ]]
    printf 'version_name=%s\n' "$version_name" >> "$GITHUB_OUTPUT"
fi
sha256sum "$signed"
