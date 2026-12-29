# Audit: finding a title from Movies and Series, 2026-12-29

Read in the code, nothing changed in the app, nothing device tested. Request of the repository owner: the search bar in Movies must find
titles, not only categories. Assumed devices: old Xiaomi boxes, old Fire TV sticks, Android TV sets.

## Findings

| ID | Place | Severity | What happens |
|---|---|---|---|
| SM-01 | `CategoriesScreen`, `CatSearchLogic` (T-330) | high | The bar looks like a search for everything but compares only names of categories and subgroups. A movie title gives "No category found", although the movie is there |
| SM-02 | `General.vodCats` (on by default since T-643) | high | Movies and Series open straight on their categories, so the search button of the start page is not seen on the way. The only search for titles is the entry "Search" of the side menu |
| SM-03 | `BrowseScreen` | medium | An opened category has sort and filters, but no search |
| SM-04 | `MainActivity.goTab` | medium | Going to "Search" closes the categories; Back from there leads to the start page, not to Movies. The tile "Movies" has to be chosen by hand among six |
| SM-05 | `CategoriesScreen` (`searching`, `query` in `remember`) | medium | The text is lost when a category or a title is opened: Back shows all categories again. With titles in the results this would disturb at every wrong pick |

What is good: the search of titles exists and fits weak devices (`SearchDb.find`: key file on the storage, at most 2,000 hits per kind,
stops when the typing goes on). It ignores accents and small typing errors and leaves out private categories. No new index is needed.

## Solutions compared

| | A: the bar finds titles too | B: the bar opens the search page, set to Movies | C: a second button |
|---|---|---|---|
| Steps to a movie | type, right, OK | type on the other page, go down past the tiles | choose the right button first |
| Category search | stays | lost in Movies | stays |
| Back | stays in Movies | needs a new way back | same as B |
| Weak device | one look-up in the key file | also builds live channels, programmes, people, backdrop | same as B |
| Risk | medium: list page | low | low, but SM-01 stays confusing |

## Proposal (T-687 ordered and coded the same day, see its task file; T-688 not ordered)

**T-687, solution A.** From two letters on, after a short pause in typing, the page shows first an entry "Movies found (37)" with its
posters, then "Series found (4)" when there are any (the other way round in Series), then the matching categories as today. Best hit first.
The entry opens like a category with sort and filters. Text and place stay on the way back from a title; Back with the text open closes the
search. The bar says that it finds titles and categories. While it looks: "Searching", never "nothing found" too early.
Uses `SearchDb.find`; without a playlist database the index in memory of the search page. No people, programmes or requests to the
provider. Stalker portals: only titles already loaded; the search page keeps the look-up on the portal.

**T-688.** A search button in the filter row of an opened category leads to the same search over all movies or series.

Tests: order and counts of the entries, pause, text kept (JVM); page with a large list in the Robolectric laboratory (list and tile view);
device: keyboard of the box over the page, speed of typing, Back.
Not measured on a device: time per search. On a computer the look-up took 41 to 65 ms (T-290 notes).
