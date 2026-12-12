# Decision log

Each entry: date, decision, options, choice, reason. Newest last. Only the lead edits this file, from owner decisions or reviewed proposals.

## Owner decisions confirmed 2026-12-12

| # | Decision | Options considered | Choice | Reason |
|---|---|---|---|---|
| D1 | App name and package | `vitals` with a handle-based id, other names | `vitals`, `dev.baker272.vitals` | Short, neutral, no real name in the id |
| D2 | Distribution | Play Store, sideloaded APK | Sideloaded release APK | Personal app, one device |
| D3 | Display units | US, metric | US units, switchable | Owner preference |
| D4 | First metrics in v0.1 | All candidates, a core set | Steps, heart rate, sleep, weight, workouts | Smallest set that answers "am I holding steady" |
| D5 | Chart library | Vico, in-house Canvas | Vico 3.x unless the W3 spike finds a blocker | Compose-native, maintained |
| D6 | Tier 2 Samsung Health Data SDK | Build now, decide after audit | Decide after the W1 audit report | Only worth it if Health Connect has real gaps |
| D7 | Watch companion | Early, after v0.3 | Not before v0.3 ships | Battery and scope |
| D8 | App lock | On by default, off by default | Off by default, biometric toggle in Settings | "Today in under 2 seconds" and the widget would show values regardless |
| D9 | Visual direction | Pick now, two mockups | Two mockup directions from W2, owner picks | Design process: mockup, reaction, implementation |
| D10 | Insight style | Rules, language model | Deterministic rules only in v1 | Every sentence must trace to a rule and numbers |
| D11 | Tier 2b export import | Skip, add | Add, gated, after v0.2 | ECG, stress, antioxidant index and vascular load appear to have no API |
| D12 | Release signing key | Debug key, generated key | Generated in Phase 0, kept in private project files; CI secrets later on owner approval | A lost key forces uninstall and data loss on update |
| D13 | Real data in the repository | Anonymized summaries only | Never; audit output stays in private project files | Repository is public |
| D14 | Repository visibility | Private, public | Public | Owner choice, unlimited Actions minutes |

## 2026-12-12 Phase 0 toolchain

- **Decision:** AGP 9.5.3, Gradle 9.9.4, Kotlin 2.4.21, KSP 2.3.15, Hilt 2.61, compile SDK 37.2, target SDK 37, min SDK 34, JDK 17 bytecode.
- **Options:** Kotlin 2.5.0 (newest).
- **Choice:** Kotlin 2.4.21.
- **Reason:** Hilt 2.61's metadata reader rejects Kotlin 2.5 metadata. Compose 1.13 requires compiling against API 37.1 or later, hence compile SDK 37.2.

## 2026-12-12 Static analysis

- **Decision:** Spotless with ktlint 1.8.0 for formatting, detekt 1.23.8 for code smells.
- **Reason:** detekt 2.x is still alpha. detekt 1.23 embeds Kotlin 2.0, so its classpath is pinned separately in the root build file.

## 2026-12-12 No network permission enforcement

- **Decision:** `scripts/check-permissions.sh` runs on debug and release APKs in CI with an explicit allowlist. The app manifest removes WorkManager's `ACCESS_NETWORK_STATE`.
- **Reason:** The privacy rule must be enforced by the build, not by review alone.
