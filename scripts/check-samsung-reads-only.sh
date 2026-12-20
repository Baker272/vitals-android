#!/usr/bin/env bash
# Fails if the Tier 2 module could write to Samsung Health or ask for write access (W8 condition, D15).
# Covers data writes, the write request types, write access and device registration (W8 S1).
# CI never compiles data/samsunghealth/src/sdk because the SDK is not public, so this text check covers it instead.
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
src="$root/data/samsunghealth/src"

if matches="$(grep -rnE '\b(insertData|updateData|deleteData|insertDataAsync|updateDataAsync|deleteDataAsync|registerDevice|registerDeviceAsync|InsertDataRequest|UpdateDataRequest|DeleteDataRequest|DeviceRegistrationRequest)\b|AccessType\.WRITE' "$src")"; then
  echo "::error::Tier 2 is read-only. Remove these from data/samsunghealth/src:"
  echo "$matches"
  exit 1
fi
echo "Samsung Health reads-only check passed."
