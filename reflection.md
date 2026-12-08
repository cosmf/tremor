# Prototype reflection: where AI stopped

Written after stress-testing the prototype on a Pixel 8 emulator (Android 17, API 37) on
8 December 2026. Every check below was actually run (with `adb`), not imagined.

## What AI did well

- Produced the two screens (list with filter chips and magnitude badges, detail with the
  "Did you feel it?" form) and type-safe list-to-detail navigation in minutes, compiling first time.
- Generated believable sample data shaped like the real Romanian picture (Vrancea events at
  90 to 140 km depth, shallow crustal events elsewhere) and a correct haversine distance helper.
- Scripted the Part 4 stress checks with `adb` (rotation, force-stop, process death, airplane mode,
  500 items with `dumpsys gfxinfo`), so the results below are measurements, not guesses.

## What broke when I stressed it

- **Rotate the device:** state did not survive. The `M3+` filter reset to `All` (6 shown became
  12 shown). A half-filled report (intensity *Moderate*, comment "windows rattled") was wiped. A saved
  report vanished too: the list said "1 felt report(s)" before rotating and "0" after. The navigation
  back stack did survive (I stayed on the detail screen), because the NavController saves itself;
  my own state lives in plain `remember`, which dies with the Activity.
- **Kill and reopen the app:** nothing was saved. After a force-stop the report count went from 1 to 0,
  and the 500 stress-test items were gone.
- **Process death** (app in the background, `am kill`, reopen): the worst case. Navigation restored the
  detail screen of a generated quake, but the data behind it was gone, so the screen said "This
  earthquake is no longer in memory". The route survived; the state did not. That is exactly what a
  user sees when Android reclaims the app while they are on another app after a quake.
- **Airplane mode:** no visible effect, because there is no network code at all. That is itself the
  problem: the app cannot say how old its data is, and a report written with no signal has no notion of
  "not sent yet".
- **500 items in a list:** `LazyColumn` with stable keys only composes the visible rows, so the
  count itself is not the issue. On this emulator (software rendering, debug build) scrolling 512 rows
  rendered 65 frames, 94% janky, median frame time 65 ms. A debug Compose build on a software-rendered
  emulator is not representative; this must be re-measured with a release build on a real phone
  (Lab 9). Two real findings: the list is filtered and sorted inside composition on every recomposition
  (it belongs in a ViewModel), and after `+500` the viewport stays anchored on the previously first row,
  so the newest quakes appear above the screen without the user noticing.
- **Two people editing the same data:** there is no sync and no identity. Reports never leave the phone,
  so there is nothing to conflict, but also nothing to aggregate: two people reporting the same quake
  can never be combined. The real catalogue also revises events (magnitude and location are updated
  after review), and the prototype has no notion of an update.
- **Also found:** when the keyboard opens on the detail screen, the whole window pans and the top bar
  slides under the status bar (edge-to-edge without IME insets handling).

## What is missing for production

| Gap in the prototype | Lab that fixes it |
|---|---|
| No separation of UI and logic; filter, form and reports reset on rotation and process death | Lab 4 (architecture: ViewModel, UDF, SavedStateHandle) |
| No data from a real server (the EMSC seismic portal FDSN event service) | Lab 5 (networking) |
| Nothing is saved on the device: not the quakes, not the felt reports | Lab 6 (persistence) |
| Does not work offline; no background refresh; reports cannot wait for the network | Lab 7 (offline-first, WorkManager) |
| Dependencies wired by hand | Lab 8 (dependency injection) |
| No tests; nothing stops a broken change | Lab 9 (testing, CI) |
| No mobile-computing concept beyond a UI | Lab 10 (integrated concept: on-device shake detection or felt-intensity estimate) |

Gaps specific to Tremor:

| Gap | Where it gets fixed |
|---|---|
| No "last updated" time: offline, stale data looks live | Lab 6 and Lab 7 (store the last successful sync, show its age) |
| Catalogue revisions: the same event comes back with a new magnitude | Lab 6 (upsert by the catalogue's event id) |
| A felt report needs an outbox: saved locally, marked "waiting", sent when online | Lab 6 and Lab 7 |
| Location is fixed to Bucharest | M3 (location permission, or a chosen city, plus the on-device intensity estimate) |
| Times must be stored in UTC and shown in local time | Lab 6 |
| The keyboard hides the form and pushes the top bar away | Lab 4 (screen rework: IME insets) |

## One sentence

> AI gave me screens that look like an earthquake app in minutes, but not the decisions that make it
> useful on the day of a real quake (what is cached and how old it may be, what happens to a report
> written with no signal, when the phone may spend battery and data to sync), and it cannot make those
> for me, because they depend on Tremor's users and constraints, not on patterns it has seen before.
