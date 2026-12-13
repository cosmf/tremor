# AI-use log

Append-only. One section per team member: Cosmin-Mihai Florescu and Mihai Brezniceanu.

## Cosmin-Mihai Florescu

**How this was built.** M1 was built late, on 8 December 2026, in one long session with Claude Code
(Anthropic's agentic coding tool, model Claude Opus 5.5) doing the typing and running the tools, from my
instructions. I chose the app idea (from its two proposals), working individually, and the repository.
Rows marked *(agent)* record decisions the agent took under that delegation; they are mine to own and
explain in the defence.

### M1: Lab 3 prototype

| Date | What I was trying to do | Tool + prompt (short) | What it produced | Accepted / rejected / changed, and why | How I verified it |
|---|---|---|---|---|---|
| 2026-12-08 | Pick an app worth building for the whole project | Claude Code: "Analyse the course material (handouts, labs repo) and solve M1 and M2; ask me which app idea to build" | Two proposals: Tremor (earthquake companion for Romania) and a pantry scanner on Open Food Facts | Accepted Tremor: it meets all four Lab 3 criteria strongly (data worth keeping, network, a reason to be offline, a placement question) and matters in Bucharest. Rejected the pantry scanner: a weaker reason to work offline. | Checked that a real, free data source exists before committing (next row) |
| 2026-12-08 | Choose the remote catalogue for Lab 5 | Same session: query USGS and EMSC with the same Romania box (lat 43-49, lon 20-30.5, M2+, last 30 days) | USGS returned 1 event (an M5.3 in Vrancea on 18 Nov 2026); EMSC returned 13 | *(agent)* Rejected USGS as the main source: it only lists the larger events here. EMSC (seismicportal.eu FDSN) it is; USGS stays a documented alternative. | The two HTTP queries and their counts |
| 2026-12-08 | Create the project | "Create a Compose project with the same pinned versions as the labs" | Gradle files reusing the labs' version catalog (AGP 9.5.1, Kotlin 2.4.21, Gradle 9.7.0, compileSdk 37), the wrapper copied from the labs repo, an adaptive seismogram icon | *(agent)* Accepted: identical versions to the labs mean no toolchain surprises. Changed: created on the command line instead of the Android Studio wizard, so the first commit is a skeleton, not template output. | `./gradlew assembleDebug` |
| 2026-12-08 | Model the data and invent sample data | "Model a quake and a felt report; make sample data shaped like Romanian seismicity" | `Quake`, `FeltReport`, a five-step simplified Mercalli `Intensity`, 12 made-up events | *(agent)* Accepted; Vrancea events kept at 90-140 km depth to match the real source. Changed: the list says "sample data" on screen so nobody mistakes it for a real catalogue. | Read on the emulator |
| 2026-12-08 | Build the two screens and navigation | "List screen with a magnitude filter; detail screen with a 'Did you feel it?' form; type-safe navigation" | Stateless-looking screens, but with state in plain `remember` and reports held at the NavHost | *(agent)* Kept the naive state on purpose: Lab 3 asks to find the ceiling, not to hide it. Added a `+500` action so the 500-items check can actually be run. | Built, installed on a Pixel 8 emulator (API 37), clicked through with `adb` |
| 2026-12-08 | Run the Part 4 stress test | "Script the Lab 3 checks with adb and record what actually happens" | Rotation, force-stop, process death (`am kill`), airplane mode, 500 items with `dumpsys gfxinfo`; results in `reflection.md` | Accepted the measurements as they came out. Flagged the 500-item jank (94% janky frames) as unrepresentative: debug build on a software-rendered emulator. | `adb` output and screenshots |
| 2026-12-08 | Check the generated UI for defects | Reviewing the screenshots | Found: the keyboard pans the whole window and pushes the top bar under the status bar | Recorded in `reflection.md`; fixed in the Lab 4 rework, not in the prototype | Emulator screenshot |

### Prompts worth remembering

- "Query both catalogues with the same filter before choosing one": it turned a guess into data.
- "Record what actually happens, not what should happen": it made the reflection honest.

### One thing AI got wrong, or could not tell me

The first proposal named USGS as the data source (with EMSC as an alternative) from general knowledge
that USGS is the standard public earthquake feed. One query showed that for Romania it lists only the
larger events: 1 event in 30 days, against 13 at EMSC. AI could not know a regional catalogue's coverage
without trying it; the data decided, not the model.

### M2: the data layer (Labs 4-7)

M2 was also built on 8 December 2026, in the same Claude Code session, as one branch and pull request per
lab. The same delegation applies: *(agent)* marks a decision the agent took, which I own.

| Date | What I was trying to do | Tool + prompt (short) | What it produced | Accepted / rejected / changed, and why | How I verified it |
|---|---|---|---|---|---|
| 2026-12-08 | Lab 4: restructure the prototype into MVVM with unidirectional data flow | Claude Code: "Lab 4 on the Tremor prototype: a ViewModel per screen with an immutable UI state, stateless screens, state that survives process death" | `QuakeListViewModel` (state from `combine` + `stateIn`), `QuakeDetailViewModel`, stateless screens, the filter in `SavedStateHandle`, a repository interface with a fake for the tests | *(agent)* Changed: the report draft became Compose state in the ViewModel, written through to `SavedStateHandle`, not a `StateFlow`: a text field driven by an asynchronous flow can drop keystrokes. Also fixed the M1 keyboard defect (`adjustResize` + `imePadding`). | 7 ViewModel tests and 4 domain tests on the JVM, with a fake repository and a test dispatcher |
| 2026-12-08 | Lab 5: fetch the real catalogue | "Retrofit + kotlinx.serialization for the EMSC FDSN query; map to the domain model; errors a user understands" | `EmscApi`, DTOs written from a real response, the mappers, `Errors.kt` | *(agent)* Changed: the call returns `Response<...>`, because FDSN services answer 204 No Content (no body) when no event matches, which a plain return type turns into an error. A malformed event is dropped on its own. | 3 tests on a real-shaped JSON response and the error messages; the live list on the emulator |
| 2026-12-08 | Lab 6: make Room the single source of truth | "Room with the quakes, the felt reports as an outbox, and the sync status; the UI reads only Room" | Entities, a DAO with `Flow` queries and `@Upsert`, `OfflineFirstQuakeRepository` | *(agent)* Accepted, with decisions I must defend (see `DECISIONS.md`): upsert by catalogue id (EMSC revises events), pruning after 60 days, a UUID per report for safe retries, no foreign key from reports to quakes, the sync status in a table so background errors reach the screen | 6 repository tests with a fake DAO and API; 4 instrumented DAO tests on an in-memory database (API 37 emulator) |
| 2026-12-08 | Write the fake catalogue for the tests | Same session | A fake whose "no events" case was `Response.success(204, null)` | Rejected as written: it did not compile ("overload resolution ambiguity": `null` fits both overloads). Fixed with an explicit type argument, `Response.success<EmscEventsDto>(204, null)`. | The compiler, then the test |
| 2026-12-08 | Lab 7: sync in the background under a real constraint | "WorkManager sync: upload the pending reports, then refresh; a constraint I can defend; the runtime permission for a notification, with a rationale" | `SyncWorker`; `SyncScheduler` (every 2 h with a network and a battery that is not low, plus a one-time upload that needs only a network); `ReportApi`; `SyncNotifier`; the permission card | *(agent)* Changed from the labs' pattern: `UPDATE` instead of `KEEP` for the periodic work, so a changed schedule reaches existing installs; retries only for transient errors. Changed after review: the first version notified after every successful sync; now only when there is news (see below). | 2 more repository tests (upload order; a dropped connection leaves the rest pending); 3 instrumented worker tests (`TestListenableWorkerBuilder`); on the emulator: refused the permission twice (rationale, then the settings button), then granted it |
| 2026-12-08 | Check the offline story end to end | "Try it the way a user would, in airplane mode, and record what is odd" | The steps in the README's "Try it offline" | Seen working: a report saved in airplane mode uploaded about 3 s after the network came back, with the notification; after `am kill`, the detail screen came back with its draft. Found: after an upload of reports only, "Last refresh failed" stays until the next refresh. Kept on purpose, since uploading a report should not fetch the catalogue, and listed as a known limit. | Emulator screens, `dumpsys notification` |

### Prompts worth remembering (M2)

- "Which errors are worth a retry?": it turned "retry on failure" into a rule (no network and 5xx yes, a bad request no).
- "Try it the way a user would, in airplane mode": it found the stale error line, which no test covered.

### One thing AI got wrong, or could not tell me (M2)

The first version of the sync posted a notification after every successful sync, "Everything is up to
date" when nothing had changed. As code it was correct; as a product it was wrong for Tremor. Up to twelve
such notifications a day would teach people to ignore the one that matters: the confirmation that a report
written offline got through. The model did not raise this while writing the worker. It came up only when
the behaviour was reviewed from the user's side, and the rule became "notify only when there is news".

### M3: DI, tests, CI and the integrated concept (Labs 8-10)

M3 was also built on 8 December 2026, in the same Claude Code session, again as one branch and pull
request per lab. *(agent)* marks a decision the agent took, which I own.

| Date | What I was trying to do | Tool + prompt (short) | What it produced | Accepted / rejected / changed, and why | How I verified it |
|---|---|---|---|---|---|
| 2026-12-08 | Lab 9: a CI gate on every pull request | Claude Code: "GitHub Actions on every PR: unit tests and lint, the instrumented tests on an emulator, a release build" | `.github/workflows/ci.yml`: three jobs, Gradle caching, the test and lint reports uploaded when a job fails | *(agent)* Changed the order: the workflow landed first, before Hilt, so every later M3 pull request had to pass it. The emulator job runs API 35 (x86_64, with KVM), a well-trodden image on GitHub's runners, not the app's API 37; that gap is a known limit. | The same Gradle tasks locally; then the checks on every M3 pull request |
| 2026-12-08 | Lab 8: dependency injection with Hilt | "Replace AppContainer with Hilt, including the WorkManager worker and the ViewModel that takes a route argument" | `di/AppModule.kt` and `BindingsModule`; `@HiltAndroidApp` with `Configuration.Provider` and the `HiltWorkerFactory`; `@HiltWorker` with `@AssistedInject`; `@HiltViewModel` and `hiltViewModel()` | *(agent)* Changed: the scheduler looks up WorkManager when it is used, not in its constructor, which Hilt runs while it is still injecting the application (`DECISIONS.md`, Lab 8). The detail ViewModel reads the earthquake id from `SavedStateHandle`, where Navigation puts the route's arguments, so it needs no assisted factory. WorkManager's default initializer is removed in the manifest, or the Hilt factory would never be used. | All JVM tests green again; the worker test now builds its worker through a `WorkerFactory`; on the emulator the app starts and its periodic sync is scheduled (`dumpsys jobscheduler`) |
| 2026-12-08 | Lab 9: UI tests for the screens | "Compose UI tests for the list and detail screens, against the stateless screens" | `QuakeListScreenTest` (5 tests) and `QuakeDetailScreenTest` (3, later 4) | Rejected the first run: every Compose test failed on the API 37 emulator with `NoSuchMethodException: android.hardware.input.InputManager.getInstance`, because the Espresso that Compose's test library brings in is too old for API 37. *(agent)* Fixed by pinning `espresso-core` 3.7.0, with a comment saying why. | The UI tests green on the API 37 emulator |
| 2026-12-08 | Lab 10: an integrated concept that is a real placement decision | "Sensors: detect shaking with the accelerometer, on the phone, behind an interface, testable without a device" | The `ShakeDetector` and `AccelerometerSource` interfaces; `StaLtaShakeDetector`; `IntensityEstimate` (Wald et al., 1999); `SensorManagerAccelerometer`, a `callbackFlow` that unregisters when collection stops; the meter screen and its ViewModel; "Measure with the phone" filling in the report | Rejected twice by its own tests: the first two detectors looked right and never reported a shake (see the closing paragraph). The third passed: a high-pass filter that is never frozen, plus "strong for at least a second" and "swings back and forth". Changed later: a steady vibration kept it "shaking" forever, found while writing `SYSTEMS.md`; after two minutes it now becomes the background. | 7 detector tests on synthetic 50 Hz signals (still, gravity on another axis, a shake, a knock, a tilt, a steady vibration, a reset), 2 intensity tests, 3 ViewModel tests, 3 meter UI tests, and the real sensor on the emulator |
| 2026-12-08 | Measure the placement instead of asserting it | "What does detecting on the phone cost, against streaming the samples?" | `ShakeDetectorCostTest` on the JVM and a timing test on the device | Accepted. JVM: 33 ns per sample, 5 ms per hour of data. Emulator: about 1.1 µs per sample, 0.2 s per hour. Streaming instead: 20 bytes per sample, 3.6 MB per hour. The emulator is not a phone, and only the bytes were measured, not the radio's energy. | The tests print the numbers; `SYSTEMS.md` uses them |
| 2026-12-08 | See the meter work without an earthquake | "Shake the emulator" | A loop of `adb emu sensor set acceleration` calls: a ±0.15 m/s² square wave for about six seconds | Accepted: the meter showed "Shaking now", then "Last shake: Weak"; "Use Weak for my report" selected Weak in the form | Emulator screenshots |
| 2026-12-08 | Meet the stack's "network images: Coil" line | "Tremor has no pictures. Is there an image that is not decoration?" | A map of the region around the epicentre: one OpenStreetMap tile, loaded by Coil through the app's OkHttp client, with a dot on the epicentre | *(agent)* Changed after reading the tile usage policy: every request now carries a Tremor User-Agent (library defaults are not allowed), the map shows the attribution, and nothing is prefetched for offline use, which the policy forbids. Tiles seen once stay in Coil's disk cache. | 4 tile tests on the JVM (the equator, Bucharest, the direction of the dot, the edges of the map); on the emulator in airplane mode, a map seen before still showed and an unseen one said it needs a connection |
| 2026-12-08 | Write the placement decision | "SYSTEMS.md: one page, in prose, the five questions, with the measured numbers" | `SYSTEMS.md`; the Lab 8-10 sections of `DECISIONS.md` | *(agent)* Changed the code, not only the text: answering "What breaks?" exposed the steady-vibration bug above, fixed before the text was final. | Every number checked against the test that measured it |
| 2026-12-08 | Keep CI from failing on a flaky download | "The release job failed on a plugin download and passed on a re-run; then it happened again on main. Make the gate robust without hiding real failures" | `.github/scripts/resolve-build.sh`: each job first configures the build with `--dry-run`, up to three times, 30 s apart, the later attempts with `--refresh-dependencies`; the three CI jobs call it | *(agent)* Rejected the simpler `./gradlew test \|\| ./gradlew test`, which would also re-run failing tests until they pass. Only configuring the build is retried: a real error in the build scripts fails all three attempts, and compile or test failures come later, in the real step, never retried. | A fake `gradlew` that fails 0, 2 or 3 times (one call; success on the third; the job fails); the script on the real build; then the pull request's own CI. A real flaky download cannot be produced on demand. |

### Prompts worth remembering (M3)

- "Test the detector before trusting it: a still phone, a knock, a tilt, a real shake." Synthetic signals
  with a known answer rejected two detectors that looked right.
- "Where does this run, and what number would make you move it?" It turned the placement into two
  measurements: nanoseconds per sample on the phone against megabytes per hour on the radio.
- "Read the tile server's policy before using it." It gave three rules the code would otherwise have
  broken: a User-Agent of our own, the attribution, no prefetching.

### Closing: one thing AI got wrong, or could not tell me, on this project

The shake detector is where AI was most confidently wrong. Its first two versions were textbook STA/LTA
code, explained fluently and plausible on review, and neither ever reported a shake. The first froze its
estimate of gravity when a trigger began and started its long-term average at zero, so an event never
ended. The second estimated gravity from the samples just before the trigger, which already held the
start of the shaking, and that small offset (about 0.026 m/s²) kept it triggered after the shaking
stopped. Reading the code caught neither; signals with a known answer caught both, in seconds. What no
tool in this project could tell me is whether the final detector is right for a real earthquake. Its tests
are synthetic, and no recording of a real one has been played through it, so its thresholds are reasoned,
not validated. That is the honest limit of what Tremor says about intensity, and why the user confirms it.
The next test would be a strong-motion record of a Vrancea earthquake.

## Mihai Brezniceanu

_Mihai writes this section himself, in his own commit: where he used AI in his area (persistence and the
Lab 7 sync) and where he had to step in._
