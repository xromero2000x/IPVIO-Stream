# T-719 Live TV like a set-top box: numbered channels

Ordered by the repository owner on 30 Dec 2026 (proposal A of three pictures, "code the list"). It replaces the decision "order only" of T-718. Opening the last channel in full screen (proposal B) was not chosen.

## Change

- `ChannelNumberLogic.kt` (new, pure): numbers from the order of T-718, tidy names, first row. `ChannelNumbers.kt` (new): the numbers on screen, search by number, the text elements.
- `TntOrderLogic.kt`: `TntOrder` keeps the sorted list together with its numbers; the list follows the numbers.
- `GroupIndexLogic.kt`, `LiveTab.kt`: start on "All channels", cursor, order of the column, digits.
- `LiveNow.kt`, `PlayerLive.kt`, `PlayerGuide.kt`, `PlayerScreen.kt`: number and name. In the player only the digits, the number shown and the list "All channels" (one row per channel) changed; playback did not.

Nothing is stored, no text was added, no preference changed. Behaviour: B-1020.

## Limits

- Numbers from 100 on, and those that fill a block, can move when the provider changes its channels.
- "Ligue 1+ 1" beside "Ligue 1+" has 71. A channel and its backup ("{BK}") share one number.
- Many remotes of sticks and boxes have no digits.

## Checks

See the entry in `WORK_STATE.md`. Not device tested.
