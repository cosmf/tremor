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
