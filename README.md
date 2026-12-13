# Tremor

An earthquake companion for Romania: recent earthquakes around the Vrancea zone and the region, "I felt
it" reports that work without a connection, and a shake meter that measures shaking with the phone itself.
Built for the Mobile Computing project (MSc Parallel and Distributed Computer Systems, University
POLITEHNICA of Bucharest, 2026-2027).

**Authors:** Cosmin-Mihai Florescu and Mihai Brezniceanu (team of two).

## Status: M3, the final submission (tag `m3`)

| Milestone | Tag | What it is |
|---|---|---|
| M1 | `m1` | The Lab 3 prototype, the AI-use log and the reflection (submitted late, in December 2026) |
| M2 | `m2` | Labs 4-7: MVVM, Retrofit, Room as the single source of truth, offline-first sync with WorkManager |
| M3 | `m3` | Labs 8-10: Hilt, unit and UI tests, CI on every pull request, the on-device shake meter (the integrated concept) and [`SYSTEMS.md`](SYSTEMS.md) |

What Tremor does:

- Lists the earthquakes of the last 30 days in and around Romania (magnitude 2 or more) from the EMSC
  catalogue, newest first. It has an All / M3+ / M4+ filter and pull to refresh, and it shows when the
  list was last updated.
- Shows each earthquake with a map of the region around its epicentre (OpenStreetMap, loaded with Coil).
- Keeps everything in a Room database. The screens read only from it, so the app opens and works with no
  network, and says when the last refresh failed.
- "Did you feel it?": a felt report is saved on the phone first and sent in the background when there is
  a connection. Each report shows whether it is still waiting or was sent.
- **Shake meter (the integrated concept):** with the phone flat on a table, Tremor measures shaking with
  the accelerometer, on the phone, and suggests an intensity. "Measure with the phone" on an earthquake's
  page fills in the report with it. The motion data never leaves the phone.
- Syncs in the background with WorkManager every two hours, but only on a network and a battery that is
  not low. New reports are uploaded as soon as a network is available.
- Can post a quiet "Tremor synced" notification when there is news. The app asks for the permission with
  a rationale, and works the same if it is refused.

## Owners

| Area | Owner | Labs | Where it lives |
|---|---|---|---|
| Architecture | Cosmin-Mihai Florescu | 4 | `ui/` (ViewModels, stateless screens, navigation), `data/QuakeRepository.kt` |
| Networking | Cosmin-Mihai Florescu | 5 | `data/remote/` (Retrofit APIs, DTOs, the HTTP client), `data/Errors.kt`, `ui/detail/EpicentreMap.kt` (Coil) |
| Persistence and sync | Mihai Brezniceanu | 6-7 | `data/local/` (Room), `data/OfflineFirstQuakeRepository.kt`, `data/Mappers.kt`, `sync/` (WorkManager), `ui/permission/` |
| DI and testing | Cosmin-Mihai Florescu | 8-9 | `di/` (Hilt modules), `app/src/test/`, `app/src/androidTest/`, `.github/workflows/ci.yml` |
| Integrated concept | Cosmin-Mihai Florescu | 10 | `sensing/` (accelerometer, detector, intensity), `ui/meter/`, [`SYSTEMS.md`](SYSTEMS.md) |

Tremor is a team of two. Mihai Brezniceanu owns persistence and the Lab 7 sync; Cosmin-Mihai Florescu
owns the other four areas. Each owner answers for their areas in the defence.

## Architecture

```mermaid
flowchart LR
    Screens["Compose screens (stateless)"] -- events --> VMs["ViewModels (Hilt)"]
    VMs -- "UiState (StateFlow)" --> Screens
    VMs --> Repo["OfflineFirstQuakeRepository"]
    Repo -- "reads (Flow) and writes" --> Room[("Room: single source of truth")]
    Repo -- "refresh: GET events" --> EMSC["EMSC catalogue (Retrofit)"]
    Repo -- "upload: POST reports" --> Collector["Report collector (stand-in)"]
    Worker["SyncWorker (WorkManager)"] -- "upload, then refresh" --> Repo
    Sensor["Accelerometer, 50 Hz"] --> Detector["ShakeDetector: STA/LTA, on the phone"]
    Detector --> VMs
```

- **Unidirectional data flow.** Each screen gets one immutable `UiState` from its ViewModel as a
  `StateFlow`, and sends events up as lambdas. The screens hold no business state, so the ViewModels are
  tested without a device.
- **Single source of truth.** The UI never sees a network response. `refresh()` writes the catalogue into
  Room, and the screens observe Room with `Flow`. A foreground refresh, a background sync and a saved
  report all reach the screen the same way.
- **Three models.** Network DTOs (`data/remote`), Room entities (`data/local`) and domain models
  (`model/`), with all the mappers in one file. The catalogue's format can change without touching the UI.
- **State that survives.** The magnitude filter, the report draft and the earthquake on screen live in
  `SavedStateHandle`, so they survive rotation and process death. The data itself survives in Room.
- **Dependency injection with Hilt.** `di/AppModule.kt` provides the database, the HTTP client, the APIs
  and the repository; `BindingsModule` binds the interfaces (`SyncScheduler`, `AccelerometerSource`,
  `ShakeDetector`). The ViewModels are `@HiltViewModel` and the worker is a `@HiltWorker`. The tests
  construct the same classes with fakes.
- **The integrated concept: an on-device shake meter.** `sensing/` reads the accelerometer as a `Flow`,
  runs an STA/LTA trigger with a high-pass filter and a back-and-forth check, and turns the peak
  acceleration into an intensity (Wald et al., 1999). Where it runs, and why, is in
  [`SYSTEMS.md`](SYSTEMS.md).

[`DECISIONS.md`](DECISIONS.md) explains these choices lab by lab. [`SYSTEMS.md`](SYSTEMS.md) is the
one-page note on where Tremor's data and computation live. Both use the course's five questions: What
binds? · What will you do? · What are you giving up? · What breaks? · What would change your mind?

## Data sources

- **Earthquakes:** the EMSC catalogue (seismicportal.eu), through its FDSN event web service. The query
  covers a box around Romania (latitude 43-49° N, longitude 20-30.5° E), magnitude 2 or more, over the last
  30 days, at most 200 events. On 8 December 2026 that was 13 events, about 7 KB of JSON. USGS was tried
  first and rejected: it listed only 1 of those events (see [`AI_USE_LOG.md`](AI_USE_LOG.md)).
- **Maps:** one OpenStreetMap tile per earthquake (zoom 7, about 220 km across), loaded with Coil through
  the app's OkHttp client. As the tile usage policy requires, every request names Tremor in its
  User-Agent, the map shows "© OpenStreetMap contributors", tiles are cached on the phone, and nothing is
  prefetched.
- **Felt reports:** there is no public "did you feel it" collector for Romania, so the upload goes to a
  stand-in. JSONPlaceholder's `POST /posts` answers like a real server but stores nothing. Everything on
  the phone's side is real: the outbox, the retries, and the per-report id that lets a real server drop
  duplicates. A real collector needs a server of its own (see [`SYSTEMS.md`](SYSTEMS.md)).

## Try it offline

1. Open Tremor once with a connection, so the catalogue is saved on the phone.
2. Turn on airplane mode and reopen the app (force-stop it first if you like): the list comes from Room.
   Pull to refresh: "Last refresh failed: No connection. Showing what is saved on this phone."
3. Open an earthquake and save a felt report. It shows as waiting to be sent, and the list counts it.
   Maps you have already seen still show; a region you have not viewed says the map needs a connection.
4. Turn airplane mode off. Within seconds WorkManager uploads the report and it shows as sent. If
   notifications are allowed, "Tremor synced: 1 felt report(s) sent" appears.

To inspect the scheduled work, use Android Studio (App Inspection, Background Task Inspector) or
`adb shell dumpsys jobscheduler | grep -A3 tremor`.

## Try the shake meter

1. Put the phone flat on a table and open **Meter** in the list's top bar, or **Measure with the phone** on
   an earthquake's page.
2. Leave it still for a few seconds ("Listening…"), then shake the table back and forth for a few seconds.
   The meter shows "Shaking now" and, when the shaking stops, "Last shake: …" with the peak and how long
   it lasted.
3. Opened from an earthquake, **Use … for my report** goes back and selects that intensity in the report.

A knock on the table or a tilt is not reported as a shake. Carrying the phone around can be.

On the emulator, use **Extended controls → Virtual sensors**, or shake the virtual phone from a terminal
(gravity on y, a ±0.15 m/s² square wave on x for about six seconds):

```bash
adb emu sensor set acceleration 0:9.81:0   # still: wait a few seconds before shaking
for i in $(seq 25); do adb emu sensor set acceleration 0.15:9.81:0; sleep 0.12; adb emu sensor set acceleration -0.15:9.81:0; sleep 0.12; done
```

## Build, run and test

Requirements: JDK 17 or newer (built with JDK 21) and the Android SDK with platform 37. Android Studio
installs both. Toolchain: AGP 9.5.1, Kotlin 2.4.21, Gradle 9.7.0 (wrapper), minSdk 26, targetSdk 37.
Libraries: Compose (BOM 2026.09.00), Navigation Compose, Hilt 2.60.1, Retrofit 3, Room 2.8.5,
WorkManager 2.12, Coil 3.6.

```bash
./gradlew assembleDebug               # build the APK
./gradlew installDebug                # install on a running emulator or a connected phone
./gradlew testDebugUnitTest           # 39 JVM tests, with fakes, no device
./gradlew lintDebug                   # Android lint
./gradlew connectedDebugAndroidTest   # 21 instrumented tests (needs a device or an emulator)
```

The JVM tests cover the ViewModels (with a fake repository and a test dispatcher), the repository (with a
fake DAO and fake APIs), the JSON mapping, the shake detector on synthetic 50 Hz signals (still, shaking,
a knock, a tilt, a steady vibration), the intensity estimate, the map tile arithmetic and the detector's
cost. The instrumented tests cover the Room DAO, the sync worker, the Compose screens and the real
accelerometer.

## Continuous integration

[`.github/workflows/ci.yml`](.github/workflows/ci.yml) runs on every pull request and every push to
`main`, in three jobs. Branch protection on `main` requires all three to pass before a pull request can
merge:

- **Unit tests and lint:** `testDebugUnitTest` and `lintDebug`. This is the fast gate.
- **Instrumented tests:** `connectedDebugAndroidTest` on an API 35 emulator (x86_64, with KVM).
- **Release build:** `assembleRelease`.

Why the tests are split this way is in [`DECISIONS.md`](DECISIONS.md) (Lab 9).

## How the work landed

Each lab was a branch, merged into `main` through a pull request with a merge commit (not squash), so the
history shows every step:

- M2: `m2/architecture` (Lab 4), `m2/networking` (Lab 5), `m2/persistence` (Lab 6), `m2/offline-sync`
  (Lab 7), `m2/docs`.
- M3: `m3/ci` (Lab 9: the workflow), `m3/hilt` (Lab 8), `m3/ui-tests` (Lab 9: Compose UI tests),
  `m3/shake-meter` (Lab 10), `m3/map` (the epicentre map with Coil), `m3/docs` (this README,
  `SYSTEMS.md`, the decisions and the AI log).

The tags `m2` and `m3` mark `main` after each milestone's last merge. The CI workflow was merged first, so
every later M3 pull request had to pass it. Until 13 December the repository had one
collaborator, so pull requests #1-#12 were merged by their author without a teammate's review. Mihai
Brezniceanu joined on 13 December; since then the other team member reviews every pull request.

## Known limits

- The report collector is a stand-in: it accepts reports and discards them.
- The shake meter listens only while its screen is open, and one phone cannot tell an earthquake from
  someone walking with it (see [`SYSTEMS.md`](SYSTEMS.md)).
- The intensity is an estimate from one phone's peak acceleration, not a seismometer's measurement; the
  user confirms it. The detector's thresholds were tested on synthetic signals, not on a recorded
  earthquake, and its cost was measured on the emulator, not on a real phone.
- The map of a region you have never viewed does not show offline: the tile policy forbids prefetching.
- If the catalogue deletes an earthquake, it stays in the cache until it is 60 days old. Revisions (a new
  magnitude, say) do arrive, because events are upserted by their catalogue id.
- After an upload of reports only, the "Last refresh failed" line stays until the next refresh. Uploading
  a report does not fetch the catalogue.
- One query returns at most the 200 newest events. In a sequence of more than 200 events in 30 days, older
  events the phone has not seen yet are missed.
- CI runs the instrumented tests on API 35, while the app targets API 37. They also pass on a local API 37
  emulator.

## Documents

- [`SYSTEMS.md`](SYSTEMS.md): the one-page systems note: where data and computation live, and why.
- [`DECISIONS.md`](DECISIONS.md): the design decisions of Labs 4-10, worked through the five questions.
- [`AI_USE_LOG.md`](AI_USE_LOG.md): how AI was used, and what was accepted or rejected.
- [`app-idea.md`](app-idea.md): the idea and its mobile-computing framing.
- [`reflection.md`](reflection.md): the M1 stress test, and what production needed.
