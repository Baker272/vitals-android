#!/usr/bin/env bash
# Builds, verifies and stages a release APK from a cloud session.
# Usage: scripts/cloud-build.sh <expected-version> [output-dir]
# Signs with keystore.properties when present (copied from the private project files), otherwise stages unsigned.
set -euo pipefail

expected="${1:?usage: cloud-build.sh <expected-version> [output-dir]}"
out="${2:-/mnt/project-files/vitals/releases}"
root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$root"

actual="$(sed -n 's/.*versionName = "\([^"]*\)".*/\1/p' app/build.gradle.kts | head -1)"
if [[ "$actual" != "$expected" ]]; then
  echo "Version mismatch: app/build.gradle.kts has $actual, expected $expected. Land the version bump PR first." >&2
  exit 1
fi

./gradlew spotlessCheck detekt test lintDebug :app:assembleRelease -Pvitals.warningsAsErrors=true

apk="$(ls app/build/outputs/apk/release/*.apk | head -1)"
scripts/check-permissions.sh "$apk"

mkdir -p "$out"
dest="$out/vitals-$expected.apk"
cp "$apk" "$dest"
(cd "$out" && sha256sum "vitals-$expected.apk" > "vitals-$expected.apk.sha256")
echo "Staged $dest"
cat "$dest.sha256"
