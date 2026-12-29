# T-687 Titles in the search of Movies and Series

**Status:** done in code, not device tested. Ordered by the repository owner on 29 Dec 2026 ("solution 1", with merge into `main`).

**Goal:** The bar on the category page of Movies and Series finds titles, not only category names (SM-01, SM-02, SM-05 of `docs/audit/search-in-movies-2026-12-29.md`).

**Solution:** From two letters on the list starts with "Movies found" and "Series found" (the area's own kind first), then the matching categories. Best hit first: whole name, start of the name, inside the name, typing error. Both rows keep their place while the hits load, so nothing moves under the cursor. "Done" on the keyboard leads to the hits. Text, hits and cursor are there again after a title or a list; Back closes the search and returns to the category chosen before.

**For weak devices:** one look-up after a pause of 400 ms, never two at a time, ended when the typing goes on; key file on the storage (`SearchDb`), no second index, nothing asked from the provider; 120 posters at most beside the list, drawn only when visible; the list is no longer built again with every letter.

**Also changed:** a text field kept its focus ring when the cursor left the text with Up or Down (shared `Field`); found with the pictures of this task.

**Affected files:** FoundLogic.kt, TitleFind.kt, DictT687.kt (new); CategoriesScreen.kt, MainActivity.kt, Ui.kt, Lang.kt. Nothing new is stored.

**Limits:**
- At most 2,000 hits per kind are read from the database, as on the search page: a very short text on a very large list can miss titles, one more letter finds them.
- Only titles already loaded on a Stalker portal; the search page still asks the portal.
- The category pages of the Anime and Kids hubs search categories only.
- Time per search on a box: not measured.
- T-688 (search button in an opened category) is not done.

**Tests:** T554, B-1001.
5,023 unit tests, 0 failed, 3 skipped; debug and bench builds and check scripts clean; laboratory 4 of 4.
