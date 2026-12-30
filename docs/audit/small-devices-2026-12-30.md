# Audit: small devices, part 2: what happens after the start (2026-12-30)

Question of the repository owner; continues `optimisation-2026-12-30.md`. Read at `81683126`. **Findings and proposals only, no app code changed.** Measured with the real `PlaylistStore`, SQLite and the owner's list (81 MB, 1,867 channels, 47,201 movies, 13,048 series) in Robolectric on one core of the build computer (`docs/testing/PerfLab.kt.txt`). **Not measured on a device**; an A53 core with slow storage is several times slower (estimate).

## Correction

Part 1 said that an unchanged list is neither parsed nor written again. That holds only for viewers who once used the language filter, see SD-01.

## Findings

| ID | Severity | Finding | Proven |
|---|---|---|---|
| SD-01 | high | **The same list is read and written again at every start.** The short cut for an unchanged list (T-303, B-312) is switched off while "a language question is due": nothing hidden and "all languages" never chosen (`PlaylistStore.sameListAsStored`). Since the database is used for every playlist (T-272) that question is no longer asked by itself (`CatalogModeLogic.askFirst`), so it stays "due" for good. The question about categories does not end it either. This fork refreshes at every start, so each start with the same list parses 81 MB, writes a 26 MB database and a 7 MB copy | measured: 3.5 s, database rewritten; with a language choice stored 0.2 s, not rewritten. The change below in a copy of the app: 0.2 s, not rewritten |
| SD-02 | medium | **After a new installation every title stays in memory.** The number of titles is not known at the first load, so the whole list is kept and stored: a 45 MB file and about 30 MB more memory. The start after it works with 5,000 titles (9 MB file). Devices with a heap up to 256 MB always use the small way | measured: Home data 0.26 to 0.35 s against 0.02 to 0.07 s |
| SD-03 | medium | **The owner's list is just above the limit.** Above 60,000 movies and series the small way is used; the list has 60,249. When the provider removes 250 titles, every start on a TV with a larger heap goes back to the 45 MB file and all titles in memory. The slow processor (T-705) is not looked at here | code; sizes measured. The heap of the Hitachi is unknown |
| SD-04 | unknown | **A changed list is still read completely** (T-522). With new titles every day that is once a day after SD-01 | cost on a device unknown |

## In order, leave alone

- Search over all 60,249 titles: 5 to 16 ms for a word, about 0.1 s for one or two letters. Largest category (3,217 titles): 5 ms, its preview 5 to 15 ms. Recently added: 5 ms after the first time. Card counts: about 0.1 s in the background.
- All look-ups of the database have a fitting index.
- The list has no pictures for movies and series; TMDB pictures are asked for in small sizes.
- Clocks and loops on the screen run once a minute or stop when nobody looks; no search for work every frame was found.

## Proposals

| Task | Content | Gain | Risk |
|---|---|---|---|
| T-713 (SD-01) | The question counts as due only where it would be asked: `question \|\| CatalogModeLogic.askFirst(dbKey != null, false, unchosen)`. One line, a test, register entry B-312 | about 95 % less work at a start with the same list, no database rewrite | low. Playlist core, so it needs approval. A list that changed is still read completely |
| T-714 (SD-02, SD-03) | Devices with slow cores (T-705) always use the small way, like devices with a small heap do today | 36 MB less storage and about 30 MB less memory in the cases above; Home data about five times faster | low to medium. The way exists and is used on weak devices. To check: automatic genres of lists below 60,000 titles then know only the titles in memory |

T-522 only after the lines "Refresh:" of a real device.

## What the owner can check today

Settings > Playlists > Content languages: hide the languages nobody watches and choose "Apply". That stores a choice, which ends SD-01, and fewer titles are loaded. "Apply" only appears after a change, so leaving everything on does not help. Diagnostics then shows "list unchanged since the last load" when the provider changed nothing (not checked on a device).
