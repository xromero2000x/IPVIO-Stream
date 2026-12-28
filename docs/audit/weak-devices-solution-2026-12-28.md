# Audit for a solution: refresh during a movie, test APK, slow TVs (2026-12-28)

**Done as T-649 (A), T-650 (D) and T-651 (E).**

The repository owner chose points A, D and E of `weak-devices-2026-12-28.md` and asked for a solution before any code. Read at `8cb057b5`. **No app code was
changed.** Numbers are from one JVM run on the audit machine with the real list; they compare steps with each other and are no times for a TV.

## A. The refresh and the movie (WD-01)

### What the code does

| Step of the refresh | Share of the work (audit machine) | Stops for keys today | Stops for a movie today |
|---|---|---|---|
| Download | depends on the line, 23 MB | yes, 10 s at most, connection stays open | no |
| Comparison with the stored list | 30 ms | - | no |
| Read and write into the database | about 730 to 1,000 ms, 54 points where it can stop | yes, 10 s at most | no |
| Orders, search tables, swap of the file | about 220 to 390 ms, no point to stop | no | no |

Found on the way:
1. **Two refreshes, only one is careful.** The one at the start runs at low priority and pauses for keys. The one after coming back to the app (30 minutes or more)
   waits for the end of a movie before it starts, but then runs at normal priority and never pauses (`scheduled`, not `silent`).
2. **A long pause would block other actions.** The refresh holds the load lock as `LOAD`; a playlist added from the phone or a language change gives up then.
3. **A paused download is no good idea.** A server closes a connection that nobody reads (often after about a minute, not measured with this provider), and the open
   connection stays beside the one of the movie.
4. **A paused read is cheap:** it held 11 MB at most.

### Ways compared

| Way | For | Against |
|---|---|---|
| 1. Pause everywhere | small change | download connection stays open beside the movie; blocks other actions |
| 2. Stop everything, start again after the movie | simple, no memory held | work is lost at every movie; someone who opens many titles never gets the new list |
| 3. **By step (recommended)** | no connection beside the movie, no finished work lost | more places to change |
| 4. Refresh only once a day | nothing to build | not what the owner wants ("at every start") |

### Recommended: way 3

- **Download:** opening the player ends it. After the player closes it starts again, or goes on where it was if the server allows that. A list that arrived whole is kept (12 hours, as today), except when the checks right after it were cut off.
- **Read and write:** sleeps at the 54 points until the player closes, without the 10 s and 180 s limits, which stay for keys.
- **Orders and search tables:** one more point before each step. A step that has begun ends first.
- **Both refreshes** get this, and the one after coming back also gets the low priority and the pause for keys.
- **While it sleeps** the lock counts as `BACKGROUND`: an action of the viewer stops the refresh instead of being refused.
- **App in the background** (Home key with a movie open): the refresh goes on, otherwise it might never end.
- A refresh the viewer starts by hand is not changed.
- Weak and strong devices get the same.

Costs: new titles come after the movie. A channel that runs all day holds the refresh back all day. If the system ends the app during a sleep, the stored list stays and the next start does
the work again. Not covered: the download of the TV guide, a job of its own at low priority. Look at it only if stutter remains.

## D. The test APK (WD-04)

| Measurement | Cost | Needed by |
|---|---|---|
| Stack sample every 50 ms during a load | 651 of 2,432 s on the weak emulator | profile of a load |
| Text for every message of the main thread | as long as the app runs | `t340-main-thread-stalls` |
| Watch of the start flags every 20 ms, 40 s | small | `t339-start-perf` |
| Frame callback, 30 s | small | `t340-main-thread-stalls` |

The database read tests run in the debug build only, not in this APK.

- **Recommended:** all four only when `log.tag.StartPerf` is set to `D` on the device. The guide of the measurements already has that command (some Fire TVs need it), so nothing new has to be learned.
  A test APK that is just installed then behaves like the build for users. The counters of a load stay: they cost next to nothing. Scripts that do not set the property yet get the line.
- Not recommended: removing the measurements (they are needed for the next question about speed), or a release build with the test key (that would give up the separate test app).

## E. Slow TVs with 2 GB (WD-05)

**Correction of the first audit:** it proposed the small loading way for "Weak device" chosen by hand. Measured with this list it brings nothing: writing only the
shown languages took about as long (780 to 1,005 ms against 950 to 1,010 ms; the list has 2 languages), and the smaller window saves about 7 MB. **Dropped.**

What really is wrong:
1. **"Weak device" by hand does not switch the preview on Home off at once.** `DevicePerf.set` does not touch `PlaybackPrefs.homePreview`, which is read once per app start. A value stored
   earlier (also by "Reset" of the player page) keeps it on for good. The help text says "without preview".
2. **"Automatic" knows the memory only.** A fast and a slow stick with 2 GB look the same to it.

| Way for "Automatic" | For | Against |
|---|---|---|
| 1. 2 GB counts as weak | simple | fast sticks with 2 GB lose animations and pictures without need |
| 2. **2 GB: only the preview off (recommended now)** | takes away the second connection and the second decoder; nothing else looks different | a slow TV still has the animations until "Weak device" is chosen |
| 3. Judge by the processor | - | names and clock rates say little; a list would go stale |
| 4. Judge by the frames | the app already counts slow frames (`FrameStats`), measures the real thing | the limit is unknown without numbers from real TVs; the look would change by itself |

### Recommended
- "Weak device" by hand: preview off at once, also over an older stored value. The viewer can switch it on again afterwards.
- "Automatic" up to 2 GB: preview off, as long as the viewer never set the switch. "Strong device" is unchanged.
- Way 4 later, with "Frames:" lines from the diagnostics of a slow and a fast TV.

## Tests and risk

| Part | Risk | Tests |
|---|---|---|
| A | medium: playlist core. The stored list is replaced only at the very end, as today | rules without Android; a run with a local server: movie during download, during reading, before the tables; action from the phone during the sleep; app in the background |
| D | low: test APK only | rule for the property; build of the test APK |
| E | low | rules for both cases; stored value; "Strong device" |

On the device: start, open a movie after 15 s, watch 10 minutes, close it; "Refresh:" in the diagnostics must show the sleep and the end. Add a playlist from the phone during a movie. Choose "Weak device" and look at a channel on Home.
