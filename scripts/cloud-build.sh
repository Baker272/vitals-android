#!/usr/bin/env bash
# Builds, verifies and stages a SIGNED release APK from a cloud session.
# Usage: scripts/cloud-build.sh [--skip-tests] <expected-version> [output-dir]
# --skip-tests leaves out the unit test run and Android lint, which resolves the unit test classpath. Use it in cloud
# sessions where some test jars cannot be downloaded; CI already gates tests and lint on every PR, and spotless, detekt,
# the release assembly, and the signing and permission checks still run.
# Requires keystore.properties (and the keystore it points to) copied from the private project files.
# Both are removed from the working tree on exit. An unsigned APK is never staged.
set -euo pipefail

skip_tests=0
if [[ "${1:-}" == "--skip-tests" ]]; then
  skip_tests=1
  shift
fi

expected="${1:?usage: cloud-build.sh [--skip-tests] <expected-version> [output-dir]}"
out="${2:-/mnt/project-files/vitals/releases}"
# Public cert fingerprint of the release key. Safe to commit; it identifies the key, it is not the key.
expected_cert="260d976d83156d99fc5ffa7aac4926b04e3258867e2de57152ff0f0abc9d93a2"

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$root"

# Samsung Health Data SDK (Tier 2, D15). Proprietary, so it lives only in the private project files. It is copied in
# only when the gated capability is switched on in gradle.properties; until then release builds match public CI.
samsung_aar_src="/mnt/project-files/vitals/sdk/samsung-health-data-1.1.0/samsung-health-data-api-1.1.0.aar"
samsung_aar_sha256="f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654"
samsung_aar_dest="data/samsunghealth/libs/$(basename "$samsung_aar_src")"

cleanup() {
  rm -f "$samsung_aar_dest"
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

if grep -qx 'vitals.samsungHealth.enabled=true' gradle.properties 2>/dev/null; then
  if [[ "$(sha256sum "$samsung_aar_src" | cut -d' ' -f1)" != "$samsung_aar_sha256" ]]; then
    echo "Samsung Health Data SDK checksum mismatch. Refusing to build with an unknown SDK." >&2
    exit 1
  fi
  mkdir -p "$(dirname "$samsung_aar_dest")"
  cp "$samsung_aar_src" "$samsung_aar_dest"
  echo "Tier 2 is switched on: building with the Samsung Health Data SDK."
else
  rm -f data/samsunghealth/libs/*.aar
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

tasks=(spotlessCheck detekt :app:assembleRelease)
if [[ $skip_tests -eq 0 ]]; then
  tasks=(test lintDebug "${tasks[@]}")
else
  echo "Skipping unit tests and lint (--skip-tests). CI gates them on every PR."
fi
./gradlew "${tasks[@]}" -Pvitals.warningsAsErrors=true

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
