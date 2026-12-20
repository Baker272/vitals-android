#!/usr/bin/env bash
# Fails if a built APK requests a permission outside the reviewed allowlist.
# The v1 privacy rule is zero network access; anything new needs a W8 review and an owner gate.
# Usage: scripts/check-permissions.sh path/to/app.apk [release|debug]
# The debug profile also allows the Health Connect reads used by the debug-only W1 audit screen.
set -euo pipefail

apk="${1:?usage: check-permissions.sh <apk> [release|debug]}"
profile="${2:-release}"
aapt2="$(ls -d "${ANDROID_HOME:?ANDROID_HOME is not set}"/build-tools/*/ | sort -V | tail -1)aapt2"

# Permissions reviewed and accepted. Health Connect permissions are added here release by release.
allowed=(
  "android.permission.WAKE_LOCK"                # WorkManager
  "android.permission.RECEIVE_BOOT_COMPLETED"   # WorkManager reschedules sync after reboot
  "android.permission.FOREGROUND_SERVICE"       # WorkManager long-running work
  "dev.baker272.vitals.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION" # AndroidX core, app-private
  "dev.baker272.vitals.debug.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION" # same, debug application id suffix
  # App lock (decision D8, off by default). Touches neither the network nor health data. The app manifest removes the legacy
  # USE_FINGERPRINT that androidx.biometric also merges in, since minSdk 34 does not need it.
  "android.permission.USE_BIOMETRIC"            # BiometricPrompt for the optional app lock
  # v0.1 Health Connect reads (app/src/main/AndroidManifest.xml), W8 reviewed. Never history, background, route or write.
  "android.permission.health.READ_STEPS"
  "android.permission.health.READ_DISTANCE"
  "android.permission.health.READ_HEART_RATE"
  "android.permission.health.READ_OXYGEN_SATURATION"
  "android.permission.health.READ_SLEEP"
  "android.permission.health.READ_WEIGHT"
  "android.permission.health.READ_EXERCISE"
)
# Debug builds only: read access for the W1 data availability audit (app/src/debug/AndroidManifest.xml).
# Never history, background or write access.
if [[ "$profile" == "debug" ]]; then
  for type in STEPS DISTANCE FLOORS_CLIMBED ELEVATION_GAINED ACTIVE_CALORIES_BURNED TOTAL_CALORIES_BURNED \
    BASAL_METABOLIC_RATE EXERCISE SPEED POWER HEART_RATE RESTING_HEART_RATE HEART_RATE_VARIABILITY \
    OXYGEN_SATURATION RESPIRATORY_RATE SKIN_TEMPERATURE BODY_TEMPERATURE SLEEP \
    MINDFULNESS WEIGHT HEIGHT BODY_FAT LEAN_BODY_MASS BODY_WATER_MASS BONE_MASS VO2_MAX BLOOD_PRESSURE \
    BLOOD_GLUCOSE HYDRATION; do
    allowed+=("android.permission.health.READ_$type")
  done
fi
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

# Package visibility (<queries>): only Health Connect and, for Tier 2 (D15), Samsung Health and its watch plugin.
# Any other package, intent or provider query fails the build.
allowed_queries=(
  "com.google.android.apps.healthdata"     # Health Connect
  "com.sec.android.app.shealth"            # Samsung Health, Tier 2 SDK binding
  "com.samsung.android.wear.shealth"       # Samsung Health watch plugin, Tier 2 SDK
)
query_lines="$("$aapt2" dump xmltree --file AndroidManifest.xml "$apk" | awk '
  /E: queries/ { match($0, /^ */); depth = RLENGTH; inside = 1; next }
  inside { match($0, /^ */); if (RLENGTH <= depth) { inside = 0 } else { print } }')"
queried="$(echo "$query_lines" | sed -n "s/.*android:name([^)]*)=\"\([^\"]*\)\".*/\1/p" | sort -u)"
if echo "$query_lines" | grep -qE "E: (intent|provider)"; then
  echo "::error::Intent or provider queries are not allowed. Only the packages in scripts/check-permissions.sh."
  status=1
fi
for pkg in $queried; do
  ok=0
  for good in "${allowed_queries[@]}"; do [[ "$pkg" == "$good" ]] && ok=1; done
  if [[ $ok -eq 0 ]]; then
    echo "::error::Package query $pkg is not in scripts/check-permissions.sh. Add it in a reviewed PR with a reason."
    status=1
  fi
done

if [[ $status -eq 0 ]]; then
  echo "Permission check passed:"
  echo "$requested" | sed 's/^/  /'
  echo "Package queries:"
  echo "${queried:-  none}" | sed 's/^/  /'
fi
exit $status
