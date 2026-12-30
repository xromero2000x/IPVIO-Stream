# T-723 A channel builds a small reserve

Ordered by the repository owner on 30 Dec 2026 ("code both"), after `docs/audit/live-no-interruption-2026-12-30.md`, second part.

## Goal

Some seconds ahead in Live TV without a slower start.

## Change

- `QuietReserve.kt` (new, no Android): 97 % of the speed until 6 s are ahead (8 s after a fault of the channel), then the usual speed; again only below 3 s. Ends after 5 minutes, or when the player may hold no more (little memory, 4K).
- `PlayerScreen.kt` (`quietSpeed`): only for a channel with a picture and decoded sound at the speed 1x. Not with the rewind buffer, two pictures, HLS, catch-up, tunneling or undecoded sound for a receiver.
- `PlayerSync.kt`, `FrameRateProbe.kt`: the picture is timed as at the usual speed; the TV is not asked for another rate, so it does not go black.
- `LiveSound.kt` (new): 5 ms fade out and in where the speed changes; tells whether the sound is decoded.
- `Playback.kt`, `SettingsHub.kt`, `SettingsReset.kt`: switch "Small reserve for Live TV" (new key `live_reserve` in `ipvio_playback`, on by default). `DictT723.kt`: 2 texts in 16 languages.
- `PlayerTech.kt`: the technical info shows a movie's reserve on the storage behind the memory ("1.0 s + 245 s"), asked for by a photo of the owner on which only the memory could be read.

## Limits

- The picture is 3 to 5 s later than without it.
- At 50 Hz about 90 pictures a minute stand a fiftieth of a second longer while the reserve is built. Music may sound slightly different. Whether anybody notices is **unverified**.

## Checks

`QuietReserveTest`; laboratory `docs/testing/AirLab.kt.txt`. Not device tested.
