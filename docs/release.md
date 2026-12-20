# Release and cloud build procedure

Owner: W7. Only the lead merges. Every build handed to the owner gets its own version bump PR.

## Checklist

1. Version bump PR merged (`versionName` and `versionCode` in `app/build.gradle.kts`, semantic version).
2. CI green on main.
3. W8 sign-off recorded if the release touches a gated capability or a permission.
4. Cloud build thread runs `scripts/setup-android-sdk.sh`, then `scripts/cloud-build.sh <version>`. In cloud sessions where test jars cannot download (repo.maven.apache.org redirects some to a blocked mirror), use `scripts/cloud-build.sh --skip-tests <version>`; it skips unit tests and Android lint (lint resolves the test classpath). CI already gates both; spotless, detekt, the release assembly, and the signing and permission checks still run.
5. Signing: copy `keystore.properties` and the keystore from the private project files into the working tree. `cloud-build.sh` fails without them, never stages an unsigned APK, and deletes both on exit. They never enter git.
6. The script verifies the version, the permission check, and that the signer certificate SHA-256 matches the release key (`260d976d...d93a2`, a public fingerprint) so the owner can install over the previous build. It then writes the SHA-256 file.
7. Post to the owner: short, casual, with a checklist of ten items or fewer saying what to tap and look for.

## Cloud build notes

- Android SDK is not preinstalled. `setup-android-sdk.sh` installs it to `/opt/android-sdk`.
- Output goes to `/mnt/project-files/vitals/releases/vitals-<version>.apk` plus `.sha256`.
- CI release builds are unsigned. Signing in CI via Actions secrets waits for owner approval.

## Dependency check (weekly)

Look up latest stable versions from Google Maven, Maven Central and the Gradle Plugin Portal. Open one PR per bump. Never bump Kotlin without checking Hilt compatibility.
