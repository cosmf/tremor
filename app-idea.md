# App idea

## The basics

- **App name:** Tremor
- **One-line pitch:** An earthquake companion for people in Romania: see the recent earthquakes around
  the Vrancea zone and the wider region, and record an "I felt it" report, even when the network is down.
- **The problem:** Vrancea is one of the most active intermediate-depth earthquake sources in Europe,
  and its quakes (70 to 170 km deep) are felt hundreds of kilometres away, Bucharest included. Right
  after shaking, people want to know how strong it was, where, how deep, and whether it is over. The
  official sources are websites that slow down or fail exactly when everybody opens them at once, and
  the mobile network is congested at the same moment. A felt report you cannot send is lost.
- **Target users:** People in Bucharest and eastern Romania in the minutes after they felt shaking, often
  on an overloaded mobile network; and curious users checking recent activity.

## The prototype scope

- **Core screen(s):** (1) the list of recent earthquakes, newest first, with a magnitude filter;
  (2) the detail of one earthquake, with a "Did you feel it?" form.
- **The main "thing" the app manages:** an earthquake event (`Quake`), and the user's `FeltReport` about it.
- **A few fields of that thing:** Quake: id, magnitude, region, latitude, longitude, depth (km), origin
  time. FeltReport: quake id, intensity (a simplified five-step Mercalli scale), comment, created at.

## The data

- **What records does the app create or collect?** Felt reports (user input), and a cache of earthquake
  events downloaded from a seismological catalogue.
- **Where does data come from?** A public earthquake catalogue REST API (the EMSC seismic portal FDSN
  event service; USGS as an alternative), user input, and later the phone's accelerometer.
- **Where does data need to go?** Earthquake events are read-only on the phone (cached). Felt reports are
  saved on the phone first and uploaded to a collector when there is a connection.

## Mobile-computing framing (required)

- **What must persist on the device** (survive a restart)? Every felt report the user wrote (losing one
  defeats the purpose), the last known list of earthquakes (so the app is useful with no signal), and
  when that list was last refreshed (so the app can say how old its data is).
- **What crosses the network** (comes from or goes to a server or API)? Downloading recent events (a
  small JSON document, tens of kilobytes) and uploading felt reports (a few hundred bytes each).
- **What must still work with no signal**, and how should it behave offline? Everything except refreshing
  and uploading: browsing the cached earthquakes, opening their details, and writing felt reports, which
  are queued with a visible "not sent yet" status and sent automatically when the connection returns.
  The app must show how old its cached data is instead of pretending it is live.
- **The placement question:** two candidates.
  1. *Shake detection from the accelerometer* (crowd sensing, in the spirit of MyShake). Detecting
     candidate shaking on the device costs no network, works offline, has no latency, and keeps raw
     sensor data private; but continuous sensing costs energy, and one phone alone cannot tell a quake
     from a dropped phone or a passing tram. The cloud can confirm an event by aggregating many phones,
     but it needs the network exactly when it is most likely to fail, and raw accelerometer streams are
     large and sensitive. Likely answer: a cheap trigger (STA/LTA) on the device, upload only small
     trigger summaries, and do the multi-phone confirmation in the cloud.
  2. *"How strongly was it felt where I am?"* An intensity estimate from magnitude, depth and distance can
     be computed on the device from a cached event, without sending the user's location anywhere. Trade:
     on-device wins on privacy, offline use, latency and energy (it is a tiny formula); the cloud wins on
     model quality, because it can calibrate against everyone's real felt reports.

## What comes next

The roadmap from this prototype to the production app is in [`reflection.md`](reflection.md).
