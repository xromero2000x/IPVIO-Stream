# Audit: title information when the app has a TMDB key (2 January 2027)

Asked by the owner: the audit of `details-and-files-2027-01-02.md` again, on the assumption that the APK carries a TMDB key (`TMDB_KEY` at build time). No OMDb key. Findings only, no app code changed. Read at `dfb238a9`.

"Measured" = `docs/testing/KeyLab.kt.txt`, one run on the build computer, own server, every answer 300 ms late, invented names. The real TMDB could not be asked: the key was not loaded in this session yet and the stored access token was refused (HTTP 401). **Nothing was measured on a TV.**

**Done since:** T-730 to T-733, with the provider first (`docs/tasks/T-730-provider-first.md`).

## What the key changes

- Posters, texts, genres, cast and trailers come from TMDB; the provider is asked only for what TMDB does not know.
- After the first start the app looks up the newest titles in the background (genre detection).
- Without an OMDb key DF-05 (waiting for the ratings) does not apply.

## Findings

| ID | Severity | State | Finding |
|---|---|---|---|
| TK-01 | medium | measured | **The text is known after the first answer and shown after the second.** 306 ms against 612 ms. Without a text in French the code asks up to two more times before it shows anything (code, not measured): four answers |
| TK-02 | medium | code, one case measured | **The large series list is still loaded**, now for a series TMDB does not know: `extended` falls back to `providerMeta`, which loads the whole list (12.1 MB with the owner's 13,694 series, see DF-01). The same when TMDB refuses the key. With one key for all installations, a blocked key would send every device down this way |
| TK-03 | medium | code | **The provider's TMDB number is not used to find a title.** The app reads and stores it (`Item.tmdb`) and uses it to merge versions, but `MetaRepo` always searches by name. That costs a request more and can find the wrong title or none. The M3U lists of the owner carry no number; whether the provider's API sends it is unknown |
| TK-04 | low to medium | measured | Opening a title asks TMDB for the same title twice (details, then cast), a series three times (seasons). TMDB allows one question for details and cast |
| TK-05 | medium, first hour only | requests measured, time calculated | The genre detection takes 2 requests for a movie and 1 for a series. For a list in the database it works on the titles in memory, up to about 5,000: about 8,000 requests. On a weak device 4 titles at a time with a pause: **about 13 to 18 minutes**, calculated with answers of 150 to 300 ms, longer with films and keys in between. It rests while something plays. Once; later only new titles |
| TK-06 | medium, first hour only | code | While the detection runs, Home takes the new data over and builds all its rows again, at most every 45 s and only without a key for 8 s: up to some 20 times in that quarter of an hour. Known as T-521 |
| TK-07 | low to medium | measured | One file for each title looked up (103 files for about 100 titles). With about 5,000 titles some 20 MB, and the clean-up never runs for a list in the database (DF-06). With a key this grows on every device |

## In order

- Pictures are asked for in a size that fits: small cards on weak devices get the small one.
- The detection rests while something plays and while keys are pressed; it goes on where it stopped.
- A refused key stops the detection at once.
- A key typed in on the TV goes before the one in the APK, so a blocked key can be replaced without a new APK.

## Proposals

| Order | Task | What | Gain | Risk |
|---|---|---|---|---|
| 1 | T-730 | The title page: show the text after the first answer; a series unknown to TMDB takes its text from the answer with the episodes; the whole series list never from Home; details and cast in one question | text after 1 answer instead of 2 to 4; no 12 MB for one series; 1 question less per title | low to medium |
| 2 | T-732 | Find a title by the provider's TMDB number. The name must fit, else search as today | fewer wrong or missing posters and texts; about 3,000 of 8,000 requests less. **Only if the provider sends the number** | low |
| 3 | T-731 | Tidy up as proposed in `details-and-files-2027-01-02.md` | no endless growth | low |
| 4 | T-733 | On a weak device Home takes the progress of the detection over every 5 minutes and at its end, not every 45 s | fewer pauses on Home in the first quarter of an hour | low; genre rows fill more slowly the first time |

T-728 (fewer writes while a movie plays) does not depend on the key and is still open.

## About the key in the APK

- It can be read out of the APK. It must never be committed; `secrets.properties` is ignored by Git and the build also reads the variable `TMDB_KEY`.
- TMDB's terms for use with customers could not be read from here: **unverified**.

## Not checked

Real times of TMDB, real answers of the provider (not asked), anything on a TV, how often TMDB does not know a title of the owner's list.
