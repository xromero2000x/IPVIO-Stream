# T-678 Slow line: a smaller version by itself

**Status:** done in code, not device tested.

**Goal:** Ordered by the repository owner on 29 Dec 2026 after `docs/audit/slow-line-2026-12-29.md`: one way to notice a slow line in the automatic mode, and the setting "Internet connection" (Automatic, Slow, Fast) as a fallback, Automatic by default.

**Solution:** `ReserveWatch` looks once a second at the time loaded ahead. When it runs out because less arrives than is played, `lineTooSlow` takes the next smaller version. `LineLogic.Memory` keeps the size that is left as a limit for other titles and tries a larger one later. Rules: B-995.

**Affected files:** `LineLogic.kt`, `DictT678.kt` (new), `Playback.kt`, `PlayerScreen.kt`, `SettingsExtra.kt`, `SettingsReset.kt`, `LiveTab.kt`, `HomeScreen.kt`, `DetailScreen.kt`, `Components.kt`, `HomeParts.kt`, `Lang.kt`.

**Different from the audit:**

- The limit for other titles needs a second title on the same or the next day: a single channel may have a slow server of its own. When a larger size was only tried that day, one title is enough.
- Soon after the start a stop counts with 20 seconds of history instead of 30. Without this the laboratory let the first stop pass.
- When the limit changes while the player is open, Up and Down also open the versions that fit.
- Live TV changes the version by itself on a slow line although "Live TV: other quality on stutter" is off. That switch stays for everything else.

**New stored keys** in `ipvio_playback` (not part of a backup, like the other keys there): `line`, `line_cap`, `line_until`, `line_pause`, `line_tried`, `line_seen_day`, `line_seen_rank`, `line_seen_key`. No existing key changes.

**Model** (`docs/testing/line-signals.py`, assumed numbers, every title has three versions, 40 random lines): 38.2 interruptions an hour without it, 2.2 with it; 12 % of the time below what the line carries. Not a measurement.

**Risks:** Medium, player core. A false alarm costs picture quality until the next day at most when two titles are hit. A channel that arrives in lumps (HLS) is noticed only when it really lacks data. A slow provider looks like a slow line. "Slow" and "Fast" are the way out.

**Laboratory** (real player page, local server, sound off): 

| Case | Result |
|---|---|
| Channel at 0.84 of the needed speed, smaller version exists | Changed at the first stop, after about 23 s of playing |
| The same with "Rewind live TV" on | Changed at the first stop, after about 26 s |
| The same, one version only | One wait, then the message once; no change |
| Channel at normal speed, 64 s | Nothing |
| Movie of 4 Mbit/s on a line of 0.6 Mbit/s, HD exists | Changed to HD at the same place before any stop |

Not tried there: the third time within ten minutes, the limit after the second title, the way back (unit tests only); HLS channels.

**Tests:** T549, B-995. 5,001 unit tests, 0 failed, 3 skipped; debug and bench builds and check scripts clean. Not device tested.
