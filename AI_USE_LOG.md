# AI-use log

Append-only. One section per team member; Tremor is an individual project, so there is one section.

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
