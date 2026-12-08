# Tremor: M2 design decisions

Each lab's project milestone asks one systems question. Each answer below works through the course's five
questions: What binds? · What will you do? · What are you giving up? · What breaks? · What would change your
mind?

## Lab 4, architecture: the shape of the UI state

*A ViewModel with an immutable UI state and a stateless screen: what shape does the state take?*

- **What binds?** The list screen combines four sources that change independently:
  - the earthquakes (Room);
  - the filter (the user);
  - the sync status (written by the foreground refresh or by the background worker);
  - the number of reports waiting to be sent.

  The report draft must survive rotation and process death. Its text field must update on every keystroke
  without lag.
- **What will I do?**
  - Each screen gets one immutable state object. On the list screen, `QuakeListUiState` is built with
    `combine` and exposed as a `StateFlow` through `stateIn(WhileSubscribed(5 s))`, so a rotation does
    not restart the database queries.
  - The filter is read through `SavedStateHandle.getStateFlow`, so it comes back after process death
    without extra code.
  - The detail screen has two parts. The saved data (`QuakeDetailUiState`) comes from Room. The draft
    (`ReportDraft`) is Compose state held in the ViewModel and written through to `SavedStateHandle` on
    every change.
  - The screens take the state and lambdas, nothing else.
- **What am I giving up?** With one state object per screen, every change re-emits the whole state and the
  screen recomposes what reads it. At this size that is cheap. Two state holders on the detail screen are
  also less uniform than one.
- **What breaks?**
  - If a `StateFlow` drove the `TextField` through a coroutine, it could lose or reorder keystrokes and make
    the cursor jump. That is why the draft is synchronous Compose state.
  - `SavedStateHandle` is limited by the Binder transaction buffer, about 1 MB in total. So it holds only
    the filter and the draft, capped at 500 characters, never the list.
- **What would change my mind?** A screen whose parts load and fail independently, such as a map and a list
  from different sources, would get separate state flows. A draft that grew into a multi-step form would
  move into Room as a draft row.

## Lab 5, networking: when the network is down, what does the app show, and what does the user lose?

- **What binds?** The phone is often offline exactly when Tremor matters most: after a strong earthquake,
  networks are congested or down. The catalogue is a public service that can be slow or answer with an
  error. The data is small: 13 events, about 7 KB, for 30 days around Romania.
- **What will I do?**
  - One query for a 30-day window, with Retrofit and kotlinx.serialization against the EMSC FDSN service.
    The connect timeout is 15 s and the read timeout 20 s.
  - DTOs are mapped to the domain model. A malformed event is dropped on its own instead of failing the
    whole list.
  - A failure becomes a short message the user understands: "No connection", "The catalogue did not answer
    in time", or an HTTP error code.
  - Since Lab 6 the screen keeps showing the saved data, with that message under the title. Pull to refresh
    retries.
- **What am I giving up?** There is no live push: the list is as fresh as the last successful refresh, and
  the screen says how old that is. The 30-day window also downloads again events the phone already has. With
  this little data, an incremental query (FDSN `updatedafter`) is not worth the complexity yet.
- **What breaks?**
  - FDSN services answer 204 No Content, not an empty list, when no event matches. The API returns
    `Response<...>`, so that case becomes an empty list instead of a parse error.
  - If EMSC changes a field, the mapping drops the event instead of crashing.
  - On the very first start with no network, nothing is cached. The user sees an explanation instead of a
    list.
- **What would change my mind?** Two things would justify incremental or streamed updates: a data volume
  where downloading 30 days again costs real mobile data, or a need for live events. EMSC also offers a
  WebSocket feed.

## Lab 6, persistence: what is stored on the device, and what happens the first time the user opens the app offline?

- **What binds?** The app must work offline, and felt reports must never be lost. The background worker and
  the screens must agree on one copy of the data.
- **What will I do?** Room is the single source of truth, with three tables:
  - `quakes`: upserted by catalogue id, because EMSC revises magnitudes and locations. Events older than 60
    days are pruned on each refresh.
  - `felt_reports`: an outbox. Each report gets a UUID made on the phone, and a PENDING or SENT state.
  - `sync_status`: one row with the last success, the last attempt and the last error, so an error in the
    background shows on screen too.

  Reports do not reference quakes with a foreign key, because a report must outlive its quake being pruned
  from the cache. Nothing personal is stored: no account, no location.
- **What am I giving up?** A copy of the catalogue on the phone, well under a megabyte. Migrations whenever
  the schema changes; the schema is at version 1, with no migrations yet.
- **What breaks?**
  - On the first start offline, there is nothing to show. The screen says so, and says that Tremor will try
    again when online.
  - An event that the catalogue deletes stays in the cache until it ages out, because an upsert never
    deletes.
  - A schema change without a migration would wipe the data or crash the app. In M3 the schema gets exported
    and the migrations get tested.
- **What would change my mind?** If people wanted the full history of a sequence or a region, the 60 days
  would grow and the query would need paging. If reports had to be shared between devices, they would need
  an account and a server that is their source of truth.

## Lab 7, sync: how fresh does the data need to be, what does it cost the user, and what constraints express that trade-off?

- **What binds?**
  - Tremor is not an early-warning system. Seconds matter only for warnings, and those come from official
    channels such as RO-ALERT, not from a catalogue.
  - For the list, a few hours of staleness in the background is fine, because opening the app refreshes it
    in the foreground anyway.
  - A felt report is the opposite: small, valuable, and worth sending as soon as possible.
  - The costs are battery, from waking the radio, and mobile data: about 7 KB per refresh now, and about
    110 KB at the 200-event cap.
- **What will I do?**
  - A periodic `SyncWorker` runs every 2 hours, with a 30-minute flex window. It needs a network and a
    battery that is not low. Backoff is exponential, starting at 30 s.
  - Saving a report enqueues a one-time upload that needs only a network, so the report leaves as soon as
    the phone is back online.
  - The worker sends the outbox first, then refreshes. A report is marked SENT only after the server
    accepted it.
  - It retries only transient failures (no network, HTTP 5xx or 429), at most 5 attempts. Anything else
    fails, and waits for the next periodic run.
  - A quiet notification says what changed, and only if something did.
- **What am I giving up?**
  - Exact timing: WorkManager and Doze batch periodic work into maintenance windows, so "every 2 hours" is a
    minimum, and on a low battery the background refresh waits.
  - Up to 12 background refreshes a day, about 85 KB of mobile data a day at today's volume.
- **What breaks?**
  - Delivery is at least once. Suppose the server stored a report but its answer was lost: the retry sends
    the report again. Only the client UUID lets the server drop the duplicate, and the stand-in collector
    does not.
  - Some phone makers kill background work aggressively. The report then waits until the app is opened.
  - A refused notification permission removes only the notification, never the sync.
- **What would change my mind?**
  - A real-time use, such as showing a just-felt shake within a minute, would need a push channel (FCM, or
    EMSC's WebSocket feed) instead of polling.
  - Users on metered connections could get an "unmetered only" option for the periodic refresh
    (`NetworkType.UNMETERED`), but never for reports.
