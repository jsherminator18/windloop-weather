#!/usr/bin/env bash
set -euo pipefail

# Installs the pinned Android tools if needed, then runs Gradle with the given tasks.
# Run from the root of the Windloop Weather checkout that will be built.
if [[ ! -x ./gradlew || ! -r .github/.java-version ]]; then
    printf '%s\n' 'Run this script from the Windloop Weather checkout root.' >&2
    exit 1
fi

if [[ "$(uname -sm)" != 'Linux x86_64' || "$(cat .github/.java-version)" != 21 ]]; then
    printf '%s\n' 'This setup targets x86_64 Linux and the upstream Java 21 build.' >&2
    exit 1
fi

breezy_tools=${BREEZY_ANDROID_DIR:-/workspace/.breezy-android}
export JAVA_HOME="$breezy_tools/jdk-21"
export ANDROID_HOME="$breezy_tools/sdk"
# Use this SDK even when the runner predefines a different legacy SDK path.
unset ANDROID_SDK_ROOT
export ANDROID_USER_HOME="$breezy_tools/android-user"
export GRADLE_USER_HOME="$breezy_tools/gradle"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$PATH"

mkdir -p "$ANDROID_HOME" "$ANDROID_USER_HOME" "$GRADLE_USER_HOME"
staging=$(mktemp -d "$breezy_tools/bootstrap.XXXXXX")
trap 'rm -rf -- "$staging"' EXIT

if [[ ! -x "$JAVA_HOME/bin/javac" ]]; then
    curl -fsSL --retry 2 \
        'https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.13.1%2B2/OpenJDK21U-jdk_x64_linux_hotspot_21.0.13.1_2.tar.gz' \
        -o "$staging/temurin.tar.gz"
    printf '%s  %s\n' bb8a93f9ae6e7a693b2b721e85dbeff26ae1a77447985a8d7afcdd9c7cf6222e "$staging/temurin.tar.gz" | sha256sum --check
    mkdir "$staging/jdk"
    tar -xzf "$staging/temurin.tar.gz" --strip-components=1 -C "$staging/jdk"
    # Use the operating system's trust store for the managed HTTPS proxy.
    if [[ -r /etc/ssl/certs/java/cacerts ]]; then
        ln -sfn /etc/ssl/certs/java/cacerts "$staging/jdk/lib/security/cacerts"
    fi
    mv -T "$staging/jdk" "$JAVA_HOME"
fi

sdkmanager="$ANDROID_HOME/cmdline-tools/19.0/bin/sdkmanager"
if [[ ! -x "$sdkmanager" ]]; then
    curl -fsSL --retry 2 \
        https://dl.google.com/android/repository/commandlinetools-linux-13114758_latest.zip \
        -o "$staging/commandlinetools.zip"
    printf '%s  %s\n' 5fdcc763663eefb86a5b8879697aa6088b041e70 "$staging/commandlinetools.zip" | sha1sum --check
    unzip -q "$staging/commandlinetools.zip" -d "$staging"
    mkdir -p "$ANDROID_HOME/cmdline-tools"
    mv -T "$staging/cmdline-tools" "$ANDROID_HOME/cmdline-tools/19.0"
fi

# curl uses the inherited proxy variables. The JVM tools need explicit options.
proxy_settings=$(python3 - <<'PY'
import os
from urllib.parse import urlsplit

for protocol in ("http", "https"):
    proxy_url = os.environ.get(f"{protocol}_proxy") or os.environ.get(f"{protocol.upper()}_PROXY")
    if proxy_url:
        proxy = urlsplit(proxy_url)
        if proxy.scheme != "http" or not proxy.hostname:
            raise SystemExit(f"Expected an HTTP forward proxy for {protocol.upper()}_PROXY")
        print(protocol, proxy.hostname, proxy.port or 80)
PY
)

gradle_proxy=()
sdk_proxy=()
while read -r protocol proxy_host proxy_port; do
    [[ -n "$protocol" ]] || continue
    gradle_proxy+=("-D$protocol.proxyHost=$proxy_host" "-D$protocol.proxyPort=$proxy_port")
    if [[ "$protocol" == https ]]; then
        sdk_proxy+=(--proxy=http "--proxy_host=$proxy_host" "--proxy_port=$proxy_port")
    fi
done <<< "$proxy_settings"

if [[ ! -s "$ANDROID_HOME/platforms/android-37.2/android.jar" ||
      ! -x "$ANDROID_HOME/build-tools/37.0.0/apksigner" ||
      ! -x "$ANDROID_HOME/platform-tools/adb" ||
      ! -s "$ANDROID_HOME/licenses/android-sdk-license" ]]; then
    # yes can receive SIGPIPE after sdkmanager exits. Preserve sdkmanager's status.
    (set +o pipefail; yes | "$sdkmanager" --sdk_root="$ANDROID_HOME" "${sdk_proxy[@]}" --licenses)
    "$sdkmanager" --sdk_root="$ANDROID_HOME" "${sdk_proxy[@]}" \
        "platforms;android-37.2" "build-tools;37.0.0" "platform-tools"
fi

if [[ "${1:-}" == --setup-only ]]; then
    "$JAVA_HOME/bin/javac" -version
    "$ANDROID_HOME/build-tools/37.0.0/aapt2" version
    "$ANDROID_HOME/platform-tools/adb" version
    ./gradlew "${gradle_proxy[@]}" --version
    exit
fi

if [[ $# -eq 0 ]]; then
    set -- :app:assembleBasicDebug
fi

mirror=()
if [[ "${GITHUB_ACTIONS:-}" != true ]]; then
    mirror=(--init-script scripts/maven-mirror.init.gradle.kts)
fi

./gradlew "${gradle_proxy[@]}" "${mirror[@]}" --no-daemon --console=plain --build-cache "$@"
