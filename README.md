# Tremor

An earthquake companion for Romania: recent earthquakes around the Vrancea zone and the region, plus
"I felt it" reports. Built for the Mobile Computing project (MSc Parallel and Distributed Computer
Systems, University POLITEHNICA of Bucharest, 2026-2027).

**Author:** Cosmin-Mihai Florescu (individual project).

## Status: M1, the Lab 3 prototype (tag `m1`)

M1 was due on 1 November 2026 and was submitted late, in December 2026.

What the prototype does:

- A list of recent earthquakes (hardcoded sample data), newest first, with an All / M3+ / M4+ filter.
- A detail screen per earthquake: magnitude, time, depth, epicentre, and distance from Bucharest.
- A "Did you feel it?" form that records a felt report in memory.
- A `+500` action in the top bar that loads 500 generated earthquakes for the stress test.

What it deliberately does not do yet (no ViewModel, network, database, background sync or tests) is
listed in [`reflection.md`](reflection.md), with the lab that fixes each gap.

## Documents

- [`app-idea.md`](app-idea.md): the idea and its mobile-computing framing.
- [`AI_USE_LOG.md`](AI_USE_LOG.md): how AI was used, and what was accepted or rejected.
- [`reflection.md`](reflection.md): what broke under the Lab 3 stress test and what production needs.

## Build and run

Requirements: JDK 17 or newer (built with JDK 21) and the Android SDK with platform 37. Android Studio
installs both. Toolchain: AGP 9.5.1, Kotlin 2.4.21, Gradle 9.7.0 (wrapper), minSdk 26, targetSdk 37.

```bash
./gradlew assembleDebug      # build the APK
./gradlew installDebug       # install on a running emulator or a connected phone
```

Or open the folder in Android Studio and press Run.
