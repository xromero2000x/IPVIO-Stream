# Audit: a real Xtream list saved as M3U, and "the latest titles first" (2026-12-26)

Scope: one user's playlist read by the parser of this branch, and the code behind the findings. Not a repeat of the full audit of
2026-12-24. The playlist itself, its address and its login are not in this repository. Numbers come from JVM runs, nothing was tested on a
device, and no request was sent to the provider or to TMDB.

## The list
109,288 entries: 1,877 channels, 13,082 movies, 94,329 episodes (3,866 series). Well formed: every entry has an address and a category, no broken
characters. Missing: added dates (none), a programme guide address in the header, pictures (no movie and no series has one). 1,692 addresses are
there twice, because a title is in two categories. All addresses use plain HTTP.

## Findings

| ID | File | Category | Severity | Finding | Proposal | Risk of the fix | Limit? |
|---|---|---|---|---|---|---|---|
| PL-01 | `RecentSortLogic.kt`, `HomeScreen.kt` | Order | high | The category rows showed the first 60 titles of the file, often the oldest | **Done, T-634** | low | no |
| PL-02 | `Models.kt` | Order | high | Without dates the end of the file counted as newest. 18 of 35 movie categories are not in that order, and a series with a new season stayed far back | **Done, T-635**: the stream number stands in for the date | low | no |
| PL-03 | `PlaylistStore.kt` (`download`) | Data | high | A playlist added as a file is read again from the same file at every refresh, so it never gets new titles. The app does not say so | Use the login or the address. Possible later: a hint when a file holds Xtream addresses | low | visible text |
| PL-04 | `MatchLogic.searchTitle` | Metadata | high | A name such as "FR ★ Title - 2025 [HD]" is searched at TMDB with "FR ★" in front: 16,654 of 16,948 movies and series. The name comparison fails too (`sameTitle` is false, true with "FR: "). As the list has no pictures either, most cards probably stay without a poster (**unverified**, no request sent) | Remove a language code followed by a symbol from the search text only. Stored ids and the shown title stay | low; titles stored as "not found" need a higher `MATCH_V` | visible effect |
| PL-05 | `Models.kt` (`YEAR`, `clean`) | Metadata | medium | The year is only read in brackets. "- 2025" at the end is missed: 13,061 of 13,082 movies have no year, so sorting by year does nothing and the prefix and the year stay in the title. In A-Z nearly everything stands under F | Read a year behind a dash; hide prefix and year when shown | **medium**: `Item.mk` is made of title and year and is the key of stored metadata, so it needs a plan | plan |
| PL-06 | `Models.kt` (`entries`, series name) | Data | high | The name of a series is cut at its last comma (movies are right since B-165). 3,537 episodes of 108 shows are affected. Shows with the same rest become one: four shows are one card with 14 episodes, two others one card with 39, and an episode can start the wrong show | Use the whole title for series, with a move of the old ids | **medium**: the id of a series is made from this name, so favourites and progress of these shows need a migration | plan |

## Checked and fine
- The default refresh is once a day (due from 04:00) and is caught up at the first start after that. "At every start" can be chosen.
- A title in two categories is one card on Home and in "All movies".
- Channels, languages and qualities are recognised.

## Recommended order
PL-04 (small, large effect), then PL-06, then PL-05. All three wait for a decision.
