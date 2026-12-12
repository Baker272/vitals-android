#!/usr/bin/env bash
# Builds, verifies and stages a SIGNED release APK from a cloud session.
# Usage: scripts/cloud-build.sh <expected-version> [output-dir]
# Requires keystore.properties (and the keystore it points to) copied from the private project files.
# Both are removed from the working tree on exit. An unsigned APK is never staged.
set -euo pipefail

expected="${1:?usage: cloud-build.sh <expected-version> [output-dir]}"
out="${2:-/mnt/project-files/vitals/releases}"
# Public cert fingerprint of the release key. Safe to commit; it identifies the key, it is not the key.
expected_cert="260d976d83156d99fc5ffa7aac4926b04e3258867e2de57152ff0f0abc9d93a2"

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$root"

cleanup() {
  store_file="$(sed -n 's/^store_file=//p' keystore.properties 2>/dev/null || true)"
  rm -f keystore.properties
  [[ -n "$store_file" && "$store_file" == "$root"/* ]] && rm -f "$store_file"
  return 0
}
trap cleanup EXIT

if [[ ! -f keystore.properties ]]; then
  echo "keystore.properties is missing. Copy it and the keystore from the private project files first." >&2
  exit 1
fi

if [[ -z "${ANDROID_HOME:-}" ]]; then
  sdk="$(sed -n 's/^sdk\.dir=//p' local.properties 2>/dev/null || true)"
  export ANDROID_HOME="${sdk:-/opt/android-sdk}"
fi

actual="$(sed -n 's/.*versionName = "\([^"]*\)".*/\1/p' app/build.gradle.kts | head -1)"
if [[ "$actual" != "$expected" ]]; then
  echo "Version mismatch: app/build.gradle.kts has $actual, expected $expected. Land the version bump PR first." >&2
  exit 1
fi

./gradlew spotlessCheck detekt test lintDebug :app:assembleRelease -Pvitals.warningsAsErrors=true

apk="$(ls app/build/outputs/apk/release/*.apk | head -1)"
if [[ "$(basename "$apk")" == *unsigned* ]]; then
  echo "Release output is $(basename "$apk"), which is unsigned. Refusing to stage it." >&2
  exit 1
fi
scripts/check-permissions.sh "$apk"

apksigner="$(ls -d "$ANDROID_HOME"/build-tools/*/ | sort -V | tail -1)apksigner"
signer="$("$apksigner" verify --print-certs "$apk" | sed -n 's/.*certificate SHA-256 digest: //p' | head -1)"
if [[ "$signer" != "$expected_cert" ]]; then
  echo "Signer certificate mismatch. Got '$signer'. The owner could not install this over the existing build." >&2
  exit 1
fi

mkdir -p "$out"
dest="$out/vitals-$expected.apk"
cp "$apk" "$dest"
(cd "$out" && sha256sum "vitals-$expected.apk" > "vitals-$expected.apk.sha256")
echo "Staged $dest"
cat "$dest.sha256"
