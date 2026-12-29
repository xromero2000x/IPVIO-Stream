# T-679 No black picture while a channel is watched

**Status:** done in code, not device tested.

**Goal:** Ordered by the repository owner on 29 Dec 2026: the picture must not go black 20 seconds after a channel began (first change to 50 Hz, T-671).

**Solution:** `LiveRateMachine` asks for another display mode only when a title opens. A channel that plays is only remembered: with 25 or 50 pictures the next channel that opens gets 50 Hz, with 30 or 60 the next one gets the usual mode back. On a display without experience the channel must have been watched for 20 seconds, as before. The trial and its bad signs stay.

**Affected files:** `LiveRateLogic.kt`, `LiveRateLogicTest.kt`.

**Price:** The first channel on a new device plays at 60 Hz until another one is opened. A channel with 60 pictures after a European one stays at 50 Hz until the next change of channel.

**Risks:** Low. The TV decides how long it stays black, so the first moment of a channel can be missing. Leaving the player in the first three minutes after the very first change still gives the old mode back, with one more black picture outside the player; without this a TV that stays black would stay so.

**Tests:** T543, B-989. 5,002 unit tests, 0 failed, 3 skipped; debug and bench builds and check scripts clean. Not device tested.
