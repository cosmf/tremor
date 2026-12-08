# Tremor

An earthquake companion for Romania: recent earthquakes around the Vrancea zone and the region, and
"I felt it" reports that work without a connection. Built for the Mobile Computing project (MSc Parallel
and Distributed Computer Systems, University POLITEHNICA of Bucharest, 2026-2027).

**Author:** Cosmin-Mihai Florescu (individual project).

## Status: M2, the data layer (tag `m2`)

| Milestone | Tag | What it is |
|---|---|---|
| M1 | `m1` | The Lab 3 prototype, the AI-use log and the reflection (submitted late, in December 2026) |
| M2 | `m2` | Labs 4-7: MVVM, Retrofit, Room as the single source of truth, offline-first sync with WorkManager |

What Tremor does now:

- Lists the earthquakes of the last 30 days in and around Romania (magnitude 2 or more) from the EMSC
  catalogue, newest first. It has an All / M3+ / M4+ filter and pull to refresh, and it shows when the
  list was last updated.
- Keeps everything in a Room database. The screens read only from it, so the app opens and works with no
  network, and says when the last refresh failed.
- "Did you feel it?": a felt report is saved on the phone first and sent in the background when there is
  a connection. Each report shows whether it is still waiting or was sent.
- Syncs in the background with WorkManager every two hours, but only on a network and a battery that is
  not low. New reports are uploaded as soon as a network is available.
- Can post a quiet "Tremor synced" notification. The app asks for the permission with a rationale, and
  works the same if it is refused.

## Owners

| Area | Owner | Lab | Where it lives |
|---|---|---|---|
| Architecture | Cosmin-Mihai Florescu | 4 | `ui/` (ViewModels, stateless screens), `AppContainer.kt`, `data/QuakeRepository.kt` |
| Networking | Cosmin-Mihai Florescu | 5 | `data/remote/` (Retrofit APIs, DTOs), `data/Errors.kt` |
| Persistence | Cosmin-Mihai Florescu | 6 | `data/local/` (Room), `data/OfflineFirstQuakeRepository.kt`, `data/Mappers.kt` |

Tremor is an individual project, so all three areas are mine, and so is the Lab 7 sync (`sync/`,
`ui/permission/`). I answer for all of them in the defence.

## Architecture

```mermaid
flowchart LR
    Screens["Compose screens (stateless)"] -- events --> VMs["ViewModels"]
    VMs -- "UiState (StateFlow)" --> Screens
    VMs --> Repo["OfflineFirstQuakeRepository"]
    Repo -- "reads (Flow) and writes" --> Room[("Room: single source of truth")]
    Repo -- "refresh: GET events" --> EMSC["EMSC catalogue (Retrofit)"]
    Repo -- "upload: POST reports" --> Collector["Report collector (stand-in)"]
    Worker["SyncWorker (WorkManager)"] -- "upload, then refresh" --> Repo
```

- **Unidirectional data flow.** Each screen gets one immutable `UiState` from its ViewModel as a
  `StateFlow`, and sends events up as lambdas. The screens hold no business state, so the ViewModels are
  tested without a device.
- **Single source of truth.** The UI never sees a network response. `refresh()` writes the catalogue into
  Room, and the screens observe Room with `Flow`. A foreground refresh, a background sync and a saved
  report all reach the screen the same way.
- **Three models.** Network DTOs (`data/remote`), Room entities (`data/local`) and domain models
  (`model/`), with all the mappers in one file. The catalogue's format can change without touching the UI.
- **State that survives.** The magnitude filter and the report draft live in `SavedStateHandle`, so they
  survive rotation and process death. The data itself survives in Room.
- **Dependencies by hand.** `AppContainer` builds the database, the APIs, the repository and the sync
  scheduler once, at app start. Hilt replaces it in M3 (Lab 8).

[`DECISIONS.md`](DECISIONS.md) explains these choices. It works through each lab's systems question with
the course's five questions: What binds? · What will you do? · What are you giving up? · What breaks? ·
What would change your mind?

## Data sources

- **Earthquakes:** the EMSC catalogue (seismicportal.eu), through its FDSN event web service. The query
  covers a box around Romania (latitude 43-49° N, longitude 20-30.5° E), magnitude 2 or more, over the last
  30 days, at most 200 events. On 8 December 2026 that was 13 events, about 7 KB of JSON. USGS was tried
  first and rejected: it listed only 1 of those events (see [`AI_USE_LOG.md`](AI_USE_LOG.md)).
- **Felt reports:** there is no public "did you feel it" collector for Romania, so the upload goes to a
  stand-in. JSONPlaceholder's `POST /posts` answers like a real server but stores nothing. Everything on
  the phone's side is real: the outbox, the retries, and the per-report id that lets a real server drop
  duplicates. Choosing a real backend is part of M3.

## Try it offline

1. Open Tremor once with a connection, so the catalogue is saved on the phone.
2. Turn on airplane mode and reopen the app (force-stop it first if you like): the list comes from Room.
   Pull to refresh: "Last refresh failed: No connection. Showing what is saved on this phone."
3. Open an earthquake and save a felt report. It shows as waiting to be sent, and the list counts it.
4. Turn airplane mode off. Within seconds WorkManager uploads the report and it shows as sent. If
   notifications are allowed, "Tremor synced: 1 felt report(s) sent" appears.

To inspect the scheduled work, use Android Studio (App Inspection, Background Task Inspector) or
`adb shell dumpsys jobscheduler | grep -A3 tremor`.

## Build, run and test

Requirements: JDK 17 or newer (built with JDK 21) and the Android SDK with platform 37. Android Studio
installs both. Toolchain: AGP 9.5.1, Kotlin 2.4.21, Gradle 9.7.0 (wrapper), minSdk 26, targetSdk 37.

```bash
./gradlew assembleDebug               # build the APK
./gradlew installDebug                # install on a running emulator or a connected phone
./gradlew testDebugUnitTest           # 22 JVM tests: ViewModels, repository, JSON mapping, domain model
./gradlew connectedDebugAndroidTest   # 7 instrumented tests: Room DAO and the sync worker (needs a device)
```

Or open the folder in Android Studio and press Run.

## How the work landed

Each lab was a branch, merged into `main` through a pull request with a merge commit (not squash), so the
history shows every step:

- `m2/architecture` (Lab 4)
- `m2/networking` (Lab 5)
- `m2/persistence` (Lab 6)
- `m2/offline-sync` (Lab 7)
- `m2/docs` (this README, the decisions and the AI log)

The tag `m2` marks `main` after the last merge. This is a solo project, so there is no teammate to review
the pull requests: I reviewed and merged my own. CI (GitHub Actions) comes with Lab 9, in M3.

## Known limits (M2)

- The report collector is a stand-in: it accepts reports and discards them.
- If the catalogue deletes an earthquake, it stays in the cache until it is 60 days old. Revisions (a new
  magnitude, say) do arrive, because events are upserted by their catalogue id.
- After an upload of reports only, the "Last refresh failed" line stays until the next refresh: pull to
  refresh, the next app start, or the next periodic sync. Uploading a report does not fetch the catalogue.
- One query returns at most the 200 newest events. In a sequence of more than 200 events in 30 days, older
  events the phone has not seen yet are missed.
- No dependency injection framework, no UI tests and no CI yet: those are M3 (Labs 8-9).

## Documents

- [`DECISIONS.md`](DECISIONS.md): the M2 design decisions, worked through the five questions.
- [`AI_USE_LOG.md`](AI_USE_LOG.md): how AI was used, and what was accepted or rejected.
- [`app-idea.md`](app-idea.md): the idea and its mobile-computing framing.
- [`reflection.md`](reflection.md): the M1 stress test, and what production needed (M2 answers most of it).
