# T-734 The posters beside the category list go to the last title

Reported and ordered by the repository owner: Movies > Categories, the posters on the right stop although the category has more titles. Chosen solution: load the rest on the way down. Register: B-1027 (new), B-408, B-787.

## Cause

`CatPreviewLogic.MAX = 40`: only the first 40 posters were built, for provider categories, genres, "Recently watched" and "My list"; 120 for the search hits. The number on the left showed the whole category. Nothing said that there was more; the full list opened with OK on the category.

## Options

| Option | Why not / why |
|---|---|
| A higher limit | The same stop, further down |
| Read the whole category at once | Every category the cursor passes would be read completely; too slow for a weak device |
| **Pages on the way down** | The opened list (`BrowsePaged`) already works like this; chosen |

## Change

- Database mode: the grid gets the paged list itself. All positions are known at once, cards are read in pages of 60 around the visible rows, at most 12 pages stay in memory. A category that is left keeps its first page and the ones around the cursor.
- List in memory: it was sorted completely before and then cut; now it is not cut.
- A page not read yet is a placeholder the cursor can stand on; the card takes the cursor over when it is there.
- Coming back from a title reads the pages around it first.
- A page that cannot be read (playlist loaded again meanwhile) opens the list again, at most three times, then the titles in memory.
- The same film listed twice is left out among the first 120 titles, as before among the first 80; further down the list is the one that opens with OK.
- Sorting ends when the cursor moves on to another category.

Files: `CategoriesScreen.kt`, `BrowseScreen.kt`, `BrowseDb.kt`, `CatPreviewLogic.kt`, `FoundLogic.kt`. No stored data, text or dependency changed.

## Laboratory

`docs/testing/PreviewLab.kt.txt`: the real page with remote keys on Robolectric, invented titles, build computer.

| Case | Result |
|---|---|
| 3,003 movies in the database, Down to the end | cursor on the last row |
| 2,002 movies in memory, Down to the end | cursor on the last row |
| Open a movie in the last row, Back | same poster, both modes |
| Database blocked while the cursor goes 250 titles down | cursor stays; after the release the right movie opens |
| Opening a category | 26 ms, the read of the version before 22 ms (middle of 7) |

## Checks

5,216 JVM tests, 0 failed, 3 skipped; debug and bench build successful; all scripts under `.claude/scripts/` clean.

## Limits

- Not device tested; the speed on a TV is not measured.
- A portal (Stalker) shows what is loaded, at most 2,000 titles from the database; the rest is fetched in the opened list, as before.
- Left from the posters and Right again starts at the first poster, as before.
