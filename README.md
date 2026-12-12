# vitals

A personal, local-first Android health dashboard for a foldable phone. It reads wearable data already in Health Connect, shows it clearly on both screens, and answers one question first: am I holding steady?

- No account, no cloud, no network permission.
- Not a medical device. For general wellness information only.

## Build

Requirements: JDK 21, Android SDK with platform 37.2 and build tools 37.0.0.

```sh
echo "sdk.dir=$ANDROID_HOME" > local.properties
./gradlew assembleDebug
```

Signed release builds read `keystore.properties` (git-ignored). Without it, the release APK is unsigned.

## Contributing

All work follows [AGENTS.md](AGENTS.md). Workstream briefs are in [docs/briefs](docs/briefs). Decisions are logged in [docs/decisions.md](docs/decisions.md).
