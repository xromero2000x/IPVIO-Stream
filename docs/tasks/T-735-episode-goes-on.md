# T-735: an episode picked from the list goes on at its place

**Status:** approved by the owner and coded on 2 January 2027; not device tested. Cause and measurement: PH-01 in `docs/audit/places-and-history-2027-01-02.md`.

## Cause

The page of a series, the episode list of the player and its episode buttons started every episode at 0, although the place is stored and shown as a bar. The first save after the start then replaced the stored place.

## Change

- `ResumeLogic.startAt`: the stored place, or 0 when the episode is finished, was watched for less than 30 seconds, or is new. Read through `EpProgress.startAt`.
- Used where the viewer picks an episode: the list and the card "Up next" on the page (`DetailScreen.kt`), the episode list, the episode buttons and the next/previous keys in the player (`PlayerScreen.playEpisode`, `picked`), Simple Mode (`Boomer.kt`), the phone (`MainActivity.kt`).
- The change at the end of an episode (automatic, the card for the next episode, skipped credits) starts at 0 as before. So does "Play" for the first episode.
- The bars on the page are read again after the player.

No stored format changed. The reserve, the loading and the decoder are not touched; the start uses the way "Resume" has used since before.

## Limits

- A file that cannot jump starts at 0 and says so, as with "Resume". Its place is kept until it is passed.
- Back to the beginning of a half-watched episode: rewind, or long OK on the episode (marks it as watched) and then OK.
- Not done, by decision of the owner: T-736, T-737, T-738.
