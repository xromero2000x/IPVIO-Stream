# T-730 to T-733 Title information: the provider first, TMDB fills the gaps

Ordered by the repository owner: "code the 4" of `docs/audit/with-tmdb-key-2027-01-02.md`, then: "my playlist also sends information about movies and series, TMDB should only complement it; choose the fastest and most optimised solution". Register: B-1026 (new), B-446, B-798, B-825, B-867 (changed).

## What the audit of this wish added

- With a key, every card waited for a search at TMDB before it drew a poster, although the playlist brings one.
- TMDB's text, rating and genres replaced the provider's everywhere; the provider was asked only for titles TMDB does not know.
- The genre detection looked up thousands of titles that the provider describes itself.

## Changes

| Part | Change | Files |
|---|---|---|
| Order | Provider first, at most 3 s, then TMDB for what is missing: cast, similar titles, age rating, trailer, background. Values of the provider are not replaced (`InfoFirstLogic.merge`); only the stored poster is TMDB's, cards show the one of the playlist | `InfoFirstLogic.kt`, `Meta.kt` |
| Title page (T-730) | Text at once from the first answer; details, cast, similar titles and seasons in one TMDB request | `Meta.kt`, `Credits.kt`, `DetailScreen.kt` |
| Series (T-730) | The answer with the episodes also gives the description. A card asks for its one series. The list of all series only when a series is opened that cannot be asked for alone (playlist through get.php) and TMDB does not know it | `ProviderInfo.kt`, `XtreamApi.kt`, `LazySeries.kt` |
| Episodes | Name, text, picture of the provider first; a name that is only a number gives way to TMDB. No season request when the provider says everything | `XtreamEpisodeInfoLogic.kt`, `DetailScreen.kt` |
| Cards | Poster of the playlist at once, no search. When it does not load, TMDB is asked for one. TMDB addresses in a playlist are asked for in card size | `Components.kt`, `HomeParts.kt`, `DevicePerfLogic.kt` |
| Title found by number (T-732) | The TMDB number the provider sends, checked against the name; otherwise the search | `Meta.kt`, `ProviderLogic.kt` |
| Detection (T-733) | 500 newest titles and the viewer's own instead of up to 6,000; not with "automatic genres" switched on. On a weak device Home takes progress over every 5 minutes and at the end | `ClassifierLogic.kt`, `Store.kt`, `CalmLogic.kt`, `HomeScreen.kt` |
| Tidy up (T-731) | Cast files after 14 days, seasons after 3, title files above 6,000 (oldest first); the database says which titles of the index are gone after 180 days. Once per app start, not while something plays or keys are pressed | `Meta.kt`, `MetaRefreshLogic.kt`, `Store.kt` |

No stored name, key or format changed. No new text.

## Measured

`docs/testing/KeyLab.kt.txt`, build computer, own server, each answer 300 ms late, one run:

| Case | Before | Now |
|---|---|---|
| Movie opened: text | 612 ms | 306 ms |
| Series opened: text | 611 ms | 1 ms after its episodes |
| Requests to TMDB, movie | 3 | 2, or 1 with the provider's number |
| Series TMDB does not know | whole list (6.3 MB in the test) | its own answer, 102 KB with 200 episodes |
| Card with a poster | 1 search at TMDB | none |

## Checks

- 5,212 JVM tests, 0 failed, 3 skipped; debug and bench build successful; all scripts under `.claude/scripts/` clean.
- One existing test changed its expectation on purpose: `XtreamEpisodeInfoLogicTest`, TMDB first to provider first, as ordered.

## Limits

- The owner's provider was not asked: whether it sends texts, backgrounds and the TMDB number is unverified. What it does not send comes from TMDB.
- The real TMDB was not asked: the key was not loaded in this session.
- Genres and the "Top" lists of Home only know the titles that were looked up.
- A title whose TMDB data was complete before this update keeps its stored text.
- A text of the provider in another language is kept.
- Not device tested.
