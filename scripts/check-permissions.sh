#!/usr/bin/env bash
# Fails if a built APK requests a permission outside the reviewed allowlist.
# The v1 privacy rule is zero network access; anything new needs a W8 review and an owner gate.
# Usage: scripts/check-permissions.sh path/to/app.apk
set -euo pipefail

apk="${1:?usage: check-permissions.sh <apk>}"
aapt2="$(ls -d "${ANDROID_HOME:?ANDROID_HOME is not set}"/build-tools/*/ | sort -V | tail -1)aapt2"

# Permissions reviewed and accepted. Health Connect permissions are added here release by release.
allowed=(
  "android.permission.WAKE_LOCK"                # WorkManager
  "android.permission.RECEIVE_BOOT_COMPLETED"   # WorkManager reschedules sync after reboot
  "android.permission.FOREGROUND_SERVICE"       # WorkManager long-running work
  "dev.baker272.vitals.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION" # AndroidX core, app-private
  "dev.baker272.vitals.debug.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION" # same, debug application id suffix
)
# Never allowed without a gate, checked explicitly so the failure message is clear.
forbidden=(
  "android.permission.INTERNET"
  "android.permission.ACCESS_NETWORK_STATE"
  "android.permission.ACCESS_WIFI_STATE"
  "android.permission.CHANGE_NETWORK_STATE"
)

requested="$("$aapt2" dump permissions "$apk" | sed -n "s/^uses-permission: name='\([^']*\)'.*/\1/p" | sort -u)"
status=0

for perm in $requested; do
  for bad in "${forbidden[@]}"; do
    if [[ "$perm" == "$bad" ]]; then
      echo "::error::Forbidden permission $perm. Network access is a gated capability (AGENTS.md, Gated capabilities)."
      status=1
      continue 2
    fi
  done
  ok=0
  for good in "${allowed[@]}"; do [[ "$perm" == "$good" ]] && ok=1; done
  if [[ $ok -eq 0 ]]; then
    echo "::error::Permission $perm is not in scripts/check-permissions.sh. Add it in a reviewed PR with a reason."
    status=1
  fi
done

if [[ $status -eq 0 ]]; then
  echo "Permission check passed:"
  echo "$requested" | sed 's/^/  /'
fi
exit $status
