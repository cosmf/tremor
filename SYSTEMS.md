# Tremor: where things run

Tremor matters most right after a strong earthquake, which is when the network is least likely to work.
This note explains where its data and its computation live, and why, with the course's five questions.
The numbers come from the tests named in parentheses, run on a MacBook (JVM) and an API 37 emulator.

**What binds?** Connectivity fails exactly when Tremor is needed, so everything the user does must work
offline. Raw motion data is personal: an accelerometer trace shows when someone walks, sleeps or types.
Energy is scarce: the radio costs far more than a sensor and some arithmetic, and after a quake the phone
may be someone's only light. And locating an earthquake takes a network of seismometers:
that is EMSC's job, in the cloud, not a phone's.

**What will I do?** Detect shaking on the phone. While its screen is open, the shake meter samples the
accelerometer at 50 Hz and runs the seismologists' STA/LTA trigger, with a high-pass filter and a check
that the motion swings back and forth. The peak acceleration becomes a suggested intensity (Wald et al.,
1999). This costs about 33 ns per sample on the JVM and 1.1 µs on the emulator, about 0.2 s of CPU per
hour of listening (`ShakeDetectorCostTest`, `AccelerometerSourceTest`). Streaming the samples instead
would send 20 bytes each, 3.6 MB an hour, and would fail offline. Only the result leaves the phone: one
intensity, inside a felt report the user chose to save, a few dozen bytes. The catalogue goes the other
way: EMSC computes it in the cloud, and Tremor caches it in Room, the single source of truth for every
screen. A refresh costs about 7 KB, at most 12 times a day, on a network and a battery that is not low.
Felt reports go to Room first, as an outbox, for WorkManager to send when there is a network. Map tiles
from OpenStreetMap stay in Coil's disk cache once seen.

**What am I giving up?** Crowd-scale detection: a server watching many phones could detect a quake within
seconds and tell a real one, many phones shaking together, from one phone being knocked. UC Berkeley's
MyShake works this way; one phone cannot. Calibration: a phone on a table is not a seismometer, and Wald's
relations were fitted to Californian stations, so the intensity is a suggestion the user confirms.
Background sensing: the meter listens only while its screen is open, because listening all the time would
cost energy and privacy. And maps of places not yet viewed: the tile servers forbid prefetching for
offline use, so a map never seen does not show offline.

**What breaks?** Handling the phone. The detector rejects a knock, which is strong for an instant, and a
tilt, which does not swing back and forth; but walking with the phone in hand does swing back and forth,
and would read as shaking. That is why the screen asks for the phone to lie flat. A steady vibration, such
as a washing machine next to the phone, shows as shaking for two minutes, is never reported, and then
becomes the detector's new background. And when EMSC cannot be reached, the list is as old as the
last refresh, and the screen says so.

**What would change my mind?** Real users, and a server of my own. Detection would stay on the phone, and
phones would send small trigger summaries (time, peak, rough location) to a server that groups them:
detection on the device, association in the cloud. If Tremor tried to warn people rather than record what
they felt, latency would bind, and that server would have to sit near the phones, at the edge. A heavier
detector, such as a neural network that tells walking from shaking, would need measuring on a real phone:
if it cost more energy per hour than the radio spends streaming 3.6 MB, offloading would win. With
today's numbers it is not close. And detection in the background would need a foreground service with a
visible notification, and a new look at battery and privacy.
