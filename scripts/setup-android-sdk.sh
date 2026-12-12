#!/usr/bin/env bash
# Installs the Android SDK pieces the build needs in a cloud session, where nothing is preinstalled.
# Usage: scripts/setup-android-sdk.sh   (writes local.properties, which is git-ignored)
set -euo pipefail

sdk="${ANDROID_HOME:-/opt/android-sdk}"
tools_zip_version="${CMDLINE_TOOLS_VERSION:-17093898}"   # check developer.android.com/studio before bumping
platform="platforms;android-37.2"
build_tools="build-tools;37.0.0"

if [[ ! -x "$sdk/cmdline-tools/latest/bin/sdkmanager" ]]; then
  tmp="$(mktemp -d)"
  curl -fsSL -o "$tmp/tools.zip" "https://dl.google.com/android/repository/commandlinetools-linux-${tools_zip_version}_latest.zip"
  mkdir -p "$sdk/cmdline-tools"
  unzip -q "$tmp/tools.zip" -d "$tmp/out"
  rm -rf "$sdk/cmdline-tools/latest"
  mv "$tmp/out/cmdline-tools" "$sdk/cmdline-tools/latest"
  rm -rf "$tmp"
fi

yes | "$sdk/cmdline-tools/latest/bin/sdkmanager" --licenses > /dev/null || true
"$sdk/cmdline-tools/latest/bin/sdkmanager" "$platform" "$build_tools" > /dev/null

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
echo "sdk.dir=$sdk" > "$root/local.properties"
echo "Android SDK ready at $sdk"
