# T-638 – Mixed series (finding PL-06)

**Status:** option 4 approved by the repository owner and implemented on 2026-12-26 (B-959, B-960, TESTING T513, T514). Not device tested.

## Goal

One card is one show, and an episode always starts the show and the language that the card names. Favourites and progress stay.

## Analysis

`M3uParser.parseLines` (`Models.kt`) builds the ID of a series ("s_" + key) from its cleaned name. Three things mix series:

| | Cause | Where | M3U file or `get.php` list | Xtream API |
|---|---|---|---|---|
| A | The name is cut at its last comma (`substringAfterLast(',')`). Movies and channels use the whole title since T-175, series do not | `entries` | affected | not affected (`XtreamLogic.name` replaces the comma) |
| B | `clean()` drops year and country in brackets, so a remake and its original share one key | `parseLines`, `SeriesKeyLogic.differs` | affected | affected within one category, when only one of the two names carries the year |
| C | `[VF]` and `[VOSTFR]` are dropped too, or stand only in the category. Both versions become sources of one episode | same | affected | separate when the categories differ |

An affected episode has several sources. `pickVariant` takes one by quality, not by show or language.

## Measured (JVM, the owner's two lists, nothing of them is stored here)

| | List 1 (3,866 series) | List 2 (13,638 series) |
|---|---|---|
| A: cards that hold different shows because of the comma | 2 | 6 |
| A: series whose ID changes with the whole name | 101 | 229 |
| B: cards that mix entries with and without a year or country | 10 | 12 |
| C: cards that hold VF and VOSTFR | 14 | 14 |
| API form of the same list: provider series merged into another | 10 | 19 |

- A: "la série" is four shows, "sort !" two, "M.D" four, "Kitty" two, "Explained" three, "La Serie" two.
- The other shows with a comma are not mixed, but have a cut name, so their metadata lookup gets the wrong title.
- B in list 1: Charmed, MacGyver, Doctor Who, Dark Matter, Cowboy Bebop, Blindspot, Sirens, One Piece, Dollface, La Petite Maison dans la
  prairie. The two sides share episode numbers in all ten. Some may be the same show listed twice; the names do not tell.
- C in list 1: 1,385 episodes exist in VF and VOSTFR. Without a choice by the user, the app takes VOSTFR for all of them.
- With the whole name, no card holds different shows because of a comma, and no other series of the lists changes.
- With the whole name, all 3,870 IDs of list 1 are also IDs of its API form (3,765 today), provided the comma is written the same way.
  Today a playlist that changes between API and list loses favourites and progress of the shows with a comma.
- 225 (330) cards hold an episode twice under the same name and category. The list does not say whether these are copies. Not part of this plan.

## Stores that hold series IDs

`ipvio_lib` (favs, watch), `ipvio_hist`, `ipvio_watch`, `ipvio_eprog`, `ipvio_variants` (also the episode picture switch), `ipvio_newep`,
per profile; downloads (`vod:` + ID); live sync and backups of other devices. A few more preference files were not checked one by one:
do that first in the implementation.

## Options

| | Result | Risk for user data |
|---|---|---|
| 1. Do nothing, use the Xtream login | solves A, most of C, not B | none |
| 2. Whole name, no move of data | solves A | favourites and progress of about 100 shows are lost |
| 3. Whole name, the first show keeps the cut ID | solves A | none now, but when the provider changes the order another show takes over the favourite |
| **4. Whole name with a one-time copy, plus separate cards for B and C (recommended)** | solves A, B and C, same IDs on both ways | small, see below |

## Plan (option 4)

1. **A:** series use `Entry.title()` for name, season and key, with the comma written as `XtreamLogic.name` does. `OldM3uParser` (test) follows.
2. **Move:** the parser reports old ID to new ID. When an old ID belonged to exactly one show, its entries are copied to the new ID once,
   in every profile. The old entries stay, so an older app version and old backups still work. For a cut name of several shows the resume
   point is moved by its stored episode address; favourites and watched marks cannot be assigned and are not copied.
3. **B:** an entry with a year or country is its own series when the list also has the name without it, or with another one, and both
   have the same episode numbers. "Show (2019) S03E01" next to "Show (2020) S04E01" stays one series (T-067). The API way gets the same
   rule for one category.
4. **C:** VF and VOSTFR of one show become two cards, marked in the title. A tag in the category counts like one in the name.
5. For B and C the entry without a tag keeps the old ID; for VF and VOSTFR without such an entry it is VOSTFR, because that is what played.
   A series that exists only once keeps its ID, tag or not.
6. `[4K]`, `[Multi-Sub]` and the same show in several categories stay one card with several sources.

Files: `Models.kt`, `SeriesKeyLogic.kt`, a new pure logic file for the move, `PlaylistStore.kt`, `Store.kt`, tests, register, CHANGELOG.
No renamed preference file or key, no new cache format.

## Acceptance criteria

1. The four shows "…, la série" are four cards with their own episodes and full names.
2. Charmed and Charmed (2018) are two cards, as a list and as an Xtream login.
3. An anime in VF and VOSTFR has two cards, and each plays its language.
4. Favourite, resume point and watched marks of a show with a comma are still there after the update.
5. All series without a comma, year, country or language tag keep ID, title and episodes (compared on a large list).

## Risks

- About 30 more cards in list 1, estimated from the numbers above. A show that the provider lists twice, once with a year, appears twice.
- A device with an older version keeps using the old ID in the live sync until it is updated.
- Remakes and VF cards that are split off start without progress; the card with the old ID keeps it.

## Result

`SeriesKeyLogic.split` decides at the end of the parse, `SeriesMoveLogic` / `SeriesMove` copy the stored data after a list is shown.
Different from the plan:

- The old id is worked out from the new one (the text after the last comma), so the parser reports nothing.
- An unmarked series that shares episodes with a VOSTFR or VF one is a card of its own too. The list has such cases: "One Piece" is the film
  series in 4K and the anime in VF, "Cowboy Bebop" the film series and the anime in VOSTFR.
- `LangTagLogic.RULES` is 3, so an unchanged list is read again once.
- The new-episode counter is not copied: it starts again with the current number, without a notice.
- Downloads keep the id they were made with.

Measured on the owner's list with all languages (376,171 entries, JVM, nothing of it is stored here):

| | Before | Now |
|---|---|---|
| Series cards | 12,994 | 13,048 |
| Episode addresses in them | 327,103 | 327,103 |
| Movies and channels | | the same |
| Ids that are gone | | 217: 196 lead to one series, the rest to several |
| Parse time, six runs | 915 to 1,260 ms | 917 to 1,874 ms, no clear difference |

One id of the list ("Explained") belonged to a real series and to two others: it stays with the real one.

A playlist added as a file is only read again when it is added again.

## Checks

JVM tests `SeriesMixTest`, `SeriesMoveLogicTest`, `SeriesSplitTest`, `ParserSameOutputTest`; a temporary test on the owner's list (removed).
Not checked: the copy in the stores and the database query on a device. The query ran in SQLite outside Android and uses the index.
