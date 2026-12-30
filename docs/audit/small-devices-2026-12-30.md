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

## Follow-up: French first, and loading the other languages later (SD-05)

T-713, T-714 and T-715 are coded (`docs/tasks/T-713-T-715-start-and-languages.md`). Measured with the owner's list, same method:

| | before | after |
|---|---|---|
| Same list again, no language chosen | 3.5 s, database rewritten | 0.3 s, not rewritten |
| Stored titles after the first load on slow cores | 45 MB | 8 MB |
| Movies in memory (3,000) | 561 French, 746 English, 1,693 Spanish | 2,250 French, 101 English, 649 Spanish |
| Series in memory (2,000) | 715 French, 853 English, 432 Spanish | 1,500 French, 284 English, 216 Spanish |
| Row "Recently added" on Home, movies / series (40 each) | 3 / 20 French | 40 / 40 French |

**Reading French first and the other languages in a second step was not built.** The provider sends one file with everything, and it has to be read to the end to know which title is in which language: French only 3.7 s, everything 3.5 s, and the others afterwards another 3.7 s. The wait stays the same and the work doubles. The deferral is made in memory instead: the other languages are in the database and are read when somebody opens them.

## Follow-up: new releases first (approved later the same day, coded as T-716)

Question of the owner: the titles in memory and on screen, French or English, should start with the new releases; the list has a category for them.

The list has `FR NOUVEAUTES 2026` (584 movies, one series) and `FR SERIES NOUVEAUTES 2026` (300 series). There is no such category in English; the closest are `EN MULTI-SUB [2025/2026]` (3,217) and `EN 4K [2024/2025]` (764). Spanish has `ES NUEVO [2026]` (500).

| ID | Finding | Proven |
|---|---|---|
| NR-01 | "Recently added" is not "newly released". The provider also adds old movies: of the 40 French movies in the row 9 come from the category for new releases and 12 from the one for classics; series 7 of 40. The banner takes its titles from the same rows | measured, with T-715 |
| NR-02 | New releases in memory: movies 124 of 584 before, 581 with T-715; series 252 of 301 before, all with T-715 | measured |
| NR-03 | With French and English as equals the memory gets worse: 736 French movies and 198 new releases, because English titles are added more often. The order has to be: French new releases, other French titles, English, the rest | measured |
| NR-04 | The quarter for other languages goes by date only: 101 English and 649 Spanish movies | measured |
| NR-05 | The list has no release year for movies and series, and the title does not hold one either. The name of the category is the only sign of a new release | measured |
| NR-06 | "Movies by genre" and "Series by genre" on Home show the first three categories of the list. For movies the new releases are one of them, far down the page. For series the first three hold one title each (movies filed as series), so the new series are not on Home | code and category order |
| NR-07 | The category page itself is complete and sorted by the latest addition: it reads the database, not the memory | code (B-955), T-634 |

Proposal **T-716**, approved on 30 Dec 2026 and coded (`docs/tasks/T-716-new-releases-first.md`): recognise categories for new releases by their name (`nouveau`, `nouveaute`, `new`, `nuevo`, `estreno`, `latest`; not by the year, so it still fits in 2027; whole words, so `news` channels do not count).

1. Memory: new releases of the viewer's languages first, then their other titles, then English, then the rest.
2. Home: rows "New releases" for movies and series above "Recently added", latest addition first. A row appears only when the list has such a category. French first; English ones fill the row only when there are fewer than 40.
3. Banner: from these rows.

Alternative: no new row, "Recently added" itself starts with the new releases. Smaller, but the name is then no longer true.
Risk: low to medium. A provider that names its category differently keeps the behaviour of T-715. New texts in 16 languages for the row.

Measured after T-716, same method: 584 of 584 movies and 301 of 301 series of these categories in memory; movies 2,250 French and 750 English, series 1,500 and 500; Spanish titles only from the database. The rows hold 40 of 40 French new releases each and take 5 and 2 ms to read.
