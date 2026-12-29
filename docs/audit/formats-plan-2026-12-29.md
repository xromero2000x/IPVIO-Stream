# Plan for T-655, T-663 and T-664

Ordered by the repository owner on 29 Dec 2026: a plan, **no app code**. **Nothing here is approved.** Findings: `formats-remaining-2026-12-29.md`. Every device is taken for a weak one.

## T-655 Sound rescue (FR-04, FR-12)

**Done on 29 Dec 2026**, see `docs/tasks/T-655-sound-rescue.md`.

Today: the sound goes compressed to the TV or receiver, else to the decoder of the device, else to the decoder inside the app. When the first way fails, the same way is tried three times and the title ends.

| Step | What | Files |
|---|---|---|
| 1 | Laboratory first: does Media3 choose the way anew when the same player prepares again and the first two ways are closed? If not: build the player anew at the same place | test only |
| 2 | A switch per sound format: "not compressed, not by the device". `NoPassthroughSink` and the choice of the decoder ask it | `SoftAudio.kt`, new `SoundRescueLogic.kt` |
| 3 | On a sound error (decoder, or output errors 5001 and 5002): switch on for this format, once more at the same place, a short notice. Fails again: another sound track as today, then the message as today. Once per title and format, so no loop | `PlayerScreen.kt`, `PlayerRecoveryLogic.kt` |
| 4 | Remembered until the app is closed, so the next episode does not fail first | `SoundRescueLogic.kt` |
| 5 | Audio menu: one line for "no sound at all" that leads to "Always decode in the app". Silence without an error cannot be noticed by the app | `Dict*.kt`, audio menu |

Weak device: 0.2 s of processor time for 60 s of AC-3 5.1 on the test server; a stick is slower, but it stays light (**not measured there**). Effect: a receiver gets decoded sound instead of Dolby for this format. Risk: medium. Size: medium.

## T-663 Help when the picture is too heavy (FR-05, FR-06, FR-07)

**Done on 29 Dec 2026**, see `docs/tasks/T-663-heavy-picture.md` (step 2 waits 15 s instead of 10 s).

| Step | What | Files |
|---|---|---|
| 1 | (c) Data are there, but no picture for 10 s: another version, else the message of T-654. Today the same file is connected again and again | `NoPictureLogic.kt`, `PlayerScreen.kt` |
| 2 | (a) Decoder too slow for 10 s: with "Switch automatically on problems" on, a **smaller** version at the same place; else the notice of today. Never a larger one, once per title | the same |
| 3 | The app remembers format and size until it is closed; the next episode takes the smaller version at once | `PictureMemory` |
| 4 | (b) 10 bit that the decoder does not name: another version first; without one it is played as today, with a notice | `NoPictureLogic.kt` |

Weak device: made for it; nothing to compute. Risk: medium. A wrong alarm would change the version without need, therefore not in the first seconds, not after a jump, not while loading, not when the network is the cause. It only helps when the list has a second version. Size: medium.

## T-664 Clear words (FR-08, FR-10, FR-11)

**Done on 29 Dec 2026**, see `docs/tasks/T-664-clear-words.md`.

| Step | What | Files |
|---|---|---|
| 1 | A film without a readable sound track: told once, with the button "Other source" when there is one | `AudioCheckLogic.kt`, `PlayerScreen.kt` |
| 2 | "title" instead of "channel" for films; "AAC" instead of "AAC (LATM)". New texts, existing ones stay | `Dict*.kt`, `AudioCheckLogic.kt` |
| 3 | "External player" also when a film does not open because of its format (old MPG and FLV) | `PlayerRecoveryLogic.kt` |
| 4 | DTS in TS for films only, never for channels: there the same number marks advertising | `PlayerBuild.kt` |

Weak device: nothing to compute. Risk: low. Size: small.

## Order

1. **T-664**: small, low risk, and its messages say on the device which of the other two is needed.
2. **T-655**: repairs a title that ends.
3. **T-663**: last, because it changes the version by itself; it should come after T-660 was seen on a device. Jerky AVI films could be the reason for "too slow" until now.

Each task: own commit, tests, laboratory on the real player engine, device steps.
