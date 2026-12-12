# Release and cloud build procedure

Owner: W7. Only the lead merges. Every build handed to the owner gets its own version bump PR.

## Checklist

1. Version bump PR merged (`versionName` and `versionCode` in `app/build.gradle.kts`, semantic version).
2. CI green on main.
3. W8 sign-off recorded if the release touches a gated capability or a permission.
4. Cloud build thread runs `scripts/setup-android-sdk.sh`, then `scripts/cloud-build.sh <version>`.
5. Signing: copy `keystore.properties` and the keystore from the private project files into the working tree for the build, then delete them. They never enter git.
6. Verify the staged APK: version matches, permission check passed, SHA-256 file written.
7. Post to the owner: short, casual, with a checklist of ten items or fewer saying what to tap and look for.

## Cloud build notes

- Android SDK is not preinstalled. `setup-android-sdk.sh` installs it to `/opt/android-sdk`.
- Output goes to `/mnt/project-files/vitals/releases/vitals-<version>.apk` plus `.sha256`.
- CI release builds are unsigned. Signing in CI via Actions secrets waits for owner approval.

## Dependency check (weekly)

Look up latest stable versions from Google Maven, Maven Central and the Gradle Plugin Portal. Open one PR per bump. Never bump Kotlin without checking Hilt compatibility.
