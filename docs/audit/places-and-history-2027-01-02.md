# Audit: resume, history and other hidden limits (2 January 2027)

Read at `4056064f`. Findings only, no app code changed. Cause of the search: the posters beside the category list ended after 40 (T-734). Every fixed limit of the lists on screen was looked at for the same kind of dead end.
"Measured" means with the real stores in the laboratory `docs/testing/PlaceLab.kt.txt` (JVM, Robolectric). **Nothing here was tested on a TV.**

## Findings

| ID | Function | Severity | State | Finding |
|---|---|---|---|---|
| PH-01 | Episodes | high | code and measured | An episode chosen in the episode list always starts at 0, also when its bar shows that half of it was watched (`DetailScreen`, `EpisodeRow` -> `onPlay(..., 0L)`). Only the button "Resume" goes on, and only for the last episode. The first save after the start replaces the old place: 1,800 s became 5 s. The episode buttons of the player start at 0 as well (`PlayerScreen.playEpisode`) |
| PH-02 | Movies, series | medium to high | measured | "Continue watching" holds 30 titles (`WatchStore.save`). With the 31st the oldest one is gone, and its page shows "Play" from the start. The place itself is still stored in `EpProgress` (400 titles), but the page does not look there |
| PH-03 | History | medium to high | measured | "Recently watched" is one list of 80 entries for channels, movies and series (`History.add`), and every channel passed with CH+ / CH- is added at once (`PlayerScreen.switchTo`). After 80 channels none of 20 movies was left. The rows "Recently watched" and "Because you watched" are then empty or wrong |
| PH-04 | Live TV, page "Start" | low | code | The rows end at 24 and 40 channels without "Show all" (`LiveHome`), and CH+ / CH- in a channel opened there stays inside those 40. In French the tab opens on the numbered list of all channels (T-719), so the page is seldom seen |
| PH-05 | New episodes | low | code | For each favorite series the episodes are asked for, one series after the other, when Home is built with the full list. They are kept for the session. Only with many favorite series worth a change; the time was not measured |

## Limits that are fine

- Home, Movies, Series: 60 cards per row and 30 in "Recently watched", with "Show all" behind it; 12 category rows with a pointer to "Categories".
- Search: 60 cards per row with "Show all".
- Person pages: 120 titles, the most popular first. Phone: 5,000 episodes per series, 800 channels per category.
- Long seasons are split into sections, no episode is left out.

## Proposals (not approved)

| Task | Content | Gain | Risk |
|---|---|---|---|
| T-735 (PH-01) | An episode chosen in the list, or with the episode buttons of the player, goes on at its stored place when it was watched for at least 30 s and is not finished. Finished ones start at 0. "From the beginning" in the player stays the way back to the start | the bar means what it shows | low to medium: same way as "Resume" (a start place), nothing at the buffer or the player engine. Next episode by itself keeps starting at 0. Visible |
| T-736 (PH-02) | The page of a movie or series without an entry looks for the place in `EpProgress` and offers "Resume". The row on Home stays at 30 | places are found for 400 titles instead of 30 | low: reads only, no change of a stored format |
| T-737 (PH-03) | A channel joins the history after about 10 s, not while zapping; the last channel for "back to the channel before" stays as it is. When the list is full, channels make room first as long as more than 40 of them are in it, so movies and series keep at least 40 places | movies stay in "Recently watched" | low: same file and format, 80 entries as before; the live sync has the same limit and has to follow the same rule |
| T-738 (PH-04) | CH+ / CH- uses the whole genre, and a last card "Show all" opens it | no dead end | low |

Order: T-735, T-736 and T-737 together, they are about the same stores. T-738 later. PH-05: leave.
