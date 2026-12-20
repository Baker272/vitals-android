#!/usr/bin/env bash
# Builds the debug-only Samsung Health Tier 2 audit APK from a cloud session (W9, W8 conditions A1 to A4).
# Usage: scripts/cloud-build-samsung-audit.sh [output-dir]
#
# The APK is a debug build: application id suffix ".debug", signed with the machine's debug key, never the release
# key. Tier 2 is switched on for this build only, through -Pvitals.samsungHealth.enabled=true; gradle.properties is
# not changed, so release builds stay gated off. The proprietary SDK is copied in from the private project files,
# checked against its known checksum, and removed again on exit.
set -euo pipefail

out="${1:-/mnt/project-files/vitals/audit}"
# Public cert fingerprint of the release key. The audit APK must never be signed with it.
release_cert="260d976d83156d99fc5ffa7aac4926b04e3258867e2de57152ff0f0abc9d93a2"
samsung_aar_src="/mnt/project-files/vitals/sdk/samsung-health-data-1.1.0/samsung-health-data-api-1.1.0.aar"
samsung_aar_sha256="f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654"

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$root"
samsung_aar_dest="data/samsunghealth/libs/$(basename "$samsung_aar_src")"
copied=0

cleanup() {
  [[ $copied -eq 1 ]] && rm -f "$samsung_aar_dest"
  return 0
}
trap cleanup EXIT

if [[ "$(sha256sum "$samsung_aar_src" | cut -d' ' -f1)" != "$samsung_aar_sha256" ]]; then
  echo "Samsung Health Data SDK checksum mismatch. Refusing to build with an unknown SDK." >&2
  exit 1
fi
if [[ ! -f "$samsung_aar_dest" ]]; then
  mkdir -p "$(dirname "$samsung_aar_dest")"
  cp "$samsung_aar_src" "$samsung_aar_dest"
  copied=1
fi

if [[ -z "${ANDROID_HOME:-}" ]]; then
  sdk="$(sed -n 's/^sdk\.dir=//p' local.properties 2>/dev/null || true)"
  export ANDROID_HOME="${sdk:-/opt/android-sdk}"
fi

./gradlew :app:assembleDebug -Pvitals.samsungHealth.enabled=true -Pvitals.warningsAsErrors=true

apk="$(ls app/build/outputs/apk/debug/*.apk | head -1)"
scripts/check-permissions.sh "$apk" debug

build_tools="$(ls -d "$ANDROID_HOME"/build-tools/*/ | sort -V | tail -1)"
package="$("${build_tools}aapt2" dump packagename "$apk")"
if [[ "$package" != *.debug ]]; then
  echo "Package is $package, expected a .debug application id. Refusing to stage it." >&2
  exit 1
fi
signer="$("${build_tools}apksigner" verify --print-certs "$apk" | sed -n 's/.*certificate SHA-256 digest: //p' | head -1)"
if [[ -z "$signer" || "$signer" == "$release_cert" ]]; then
  echo "The audit APK must be signed with a debug key, never the release key. Refusing to stage it." >&2
  exit 1
fi

mkdir -p "$out"
dest="$out/vitals-samsung-audit-debug.apk"
cp "$apk" "$dest"
(cd "$out" && sha256sum "$(basename "$dest")" > "$(basename "$dest").sha256")
echo "Staged $dest ($package, debug key)"
cat "$dest.sha256"
