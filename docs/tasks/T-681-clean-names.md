# T-681 Clean names in the search and on the detail page

**Status:** done in code, not device tested. Ordered by the repository owner on 29 Dec 2026.

**Goal:** The mark and the year of the provider must not stand in the big title (GA-10).

**Solution and causes:** `docs/audit/jumps-names-sound-2026-12-29.md`.

**Affected files:** PosterCaptionLogic.kt, DetailScreen.kt, SearchScreen.kt, HomeParts.kt and their tests.

**Risks:** Low, only the text on screen.

**Tests:** T551, B-997. 5,006 unit tests, 0 failed, 3 skipped; debug and bench builds and check scripts clean. 
