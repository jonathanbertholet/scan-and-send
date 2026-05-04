# Scan & Send

Android app for capturing document scans (camera) and sending them—for example via email—with a Compose-based UI.

**Repository:** [github.com/jonathanbertholet/scan-and-send](https://github.com/jonathanbertholet/scan-and-send)

- **Minimum SDK:** 29  
- **Namespace / application ID:** `com.scanandmail.app`

## Requirements

- [Android Studio](https://developer.android.com/studio) (recommended) or Gradle with a recent JDK compatible with Android Gradle Plugin in this repo.

## Build

```bash
./gradlew assembleDebug
```

Release builds expect signing properties to be set **locally only** (not committed). Add to `~/.gradle/gradle.properties` or uncomment and fill the `RELEASE_*` placeholders in comments at the bottom of [`gradle.properties`](gradle.properties).

## Licence

Specify your licence here if you distribute the project publicly.
