# Audit: the description of a title, and files that stay (2 January 2027)

Asked by the owner: a closer look at points 3 and 4 of `optimisation-functions-2027-01-02.md` (OF-04, OF-05). Findings only, no app code changed. Read at `dfb238a9`. **Nothing was measured on a TV.**

The closer look corrects the first audit: in both points the real problem is another one than written there.

## Two ways, depending on the TMDB key

No APK built here has a TMDB or OMDb key inside. So the way a title takes depends on what was entered on the device (Settings > API keys):

| | Without a key | With a TMDB key |
|---|---|---|
| Movie | one small question to the provider | search, details, perhaps one or two more for the text, then OMDb |
| Series | **the provider's whole series list** | as a movie |

Which of the two the owner's devices take is not known.

## Point 3: the description comes late

| ID | Severity | State | Finding |
|---|---|---|---|
| DF-01 | high without a key | measured with an own server | `ProviderInfo.series` loads the complete list of all series (`get_series`) to take one description out of it, once in 24 hours, and looks the series up by its name. With 13,694 series, the number in the owner's list, and invented texts of a usual length: **12.1 MB for one description**. At 10 Mbit/s that is about 10 seconds if the provider does not compress it |
| DF-02 | part of DF-01 | measured | Opening a series asks the provider for its episodes anyway (`get_series_info`, 2 KB in the test with 20 short episodes, more in reality). The same answer carries the description, genres, rating and picture of exactly this series. `XtreamApi.walkEpisodes` passes over them |
| DF-03 | part of DF-01 | code | The large request is also started by the big picture on the home screen when a series is among its candidates (`HomeScreen`, `providerMeta`), and by a series under the cursor (`rememberFullMeta`). So it can run without anybody opening a series |
| DF-04 | medium with a key | code | The page shows a result only when every step is done. But the description is already there after the **first** one: the search at TMDB delivers it and the stored file holds it. The page shows grey bars all the same, until details and OMDb have answered |
| DF-05 | medium with a key for OMDb | code | If OMDb does not answer, the description waits for its time limits: 10 s to connect and 15 s without data, per attempt. Nothing limits the sum |

Looking up further series in the stored list took 2 to 102 ms on the build computer, longer the further back a series stands. On a TV it is more; not measured.

## Point 4: files that stay

| ID | Severity | State | Finding |
|---|---|---|---|
| DF-06 | low to medium | code, rule tested | The clean-up of titles that left the playlist only runs when the whole list is in memory (`MetaRefreshLogic.wholeList`). With a list kept in the database it is never so: the app holds a window of it. This is on purpose, a part of a list must not decide what is gone, but it means that with the owner's list the clean-up **never** runs. The index, which is in memory as a whole, only grows |
| DF-07 | low | size of a file measured | `meta3` has one file for each title, 0.8 KB of text that takes 4 KB on usual storage. With a key the genre detection works on up to 6,000 titles: about 24 MB, more with every new title. Without a key only titles looked at get one: next to nothing |
| DF-08 | low | code | Files of the cast (`credits1`, valid for 14 days) and of the seasons (`tvs_`, valid for 3 days) are never deleted. After that time the app does not use them any more: they are dead |

On a TV with 4 to 5 GB free none of this is urgent. It is small, but it has no end.

## Solution proposed

**T-730, the description at once** (replaces the earlier proposal), in this order:
1. Without a key: take the description of a series from the answer that brings its episodes. No extra request.
2. Where a series is not opened (big picture, cursor): ask for this one series, not for all.
3. The whole list only remains for a series without a number of the provider (a playlist loaded through get.php), and then only when the title is opened, never from the home screen.
4. With a key: show what the search or the stored file knows at once, then the details, the ratings last. A text that is shown is not replaced by the same text, so nothing jumps.

Files: `XtreamApi.kt`, `LazySeries.kt`, `ProviderInfo.kt`, `Meta.kt`, `DetailScreen.kt`. Risk: low to medium. A provider whose `get_series_info` has no description would show none; then the list is asked as today, when the title is opened.

**T-731, tidy up** (replaces the earlier proposal):
1. Delete dead files: cast older than 14 days, seasons older than 3 days. No effect on anything shown.
2. Title files: at most 6,000, the ones fetched longest ago go first. A title without its file is asked for again when it is opened.
3. Index: for a list in the database, ask the database whether the few titles older than 180 days are still in it. Never decide from the window.

A few files at a time, never while something plays or keys are pressed. Files: `Meta.kt`, `Credits.kt`, `MetaRefreshLogic.kt`, `Store.kt`. Changes B-798 (the files stay today). Stored formats stay as they are. Risk: low.

Recommended: T-730 first, it is what a viewer notices. T-731 can go with it.

## Checks

`docs/testing/InfoLab.kt.txt`, one run, own server, invented names: first series 12,124 KB, 370 ms on the build computer without any delay of a line; its episodes 2 KB. Not checked: the real answers of the owner's provider (not asked), times of TMDB and OMDb, anything on a TV.
