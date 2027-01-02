# T-740 to T-743: black and red, a real Top 10, a picture while loading, the logo at the start

**Status:** chosen by the owner from a list of proposals (points 1, 2, 5 and 6) and coded on 2 January 2027; not device tested. Not wanted: title logos, pictures of profiles.

## T-740 Black and red

- New colour theme "Cinema red" (`#D81F26`), stored as number 13, behind the custom colour, whose number 12 stays. Its second colour is worked out from the background, because no single red is readable as text on black and on the light grey backgrounds.
- New background "Cinema black" (`#080808`), appended as number 15. Both are the default of a new installation and of the style "IPVIO".
- `look_ver` 7, once per profile: who still has the earlier default (green on "Deep blue" or "IPVIO Navy", style "IPVIO") gets red on black. Another colour, background or style stays. Somebody who chose exactly the old default by hand cannot be told apart and moves too.
- New colour designs "Cinema evening" (red on black) and "IPVIO classic" (green on "Deep blue") to go back with one press.
- The star of a rating is gold (`DS.Gold`) instead of the accent: red next to a rating reads as a warning.
- The logo keeps its colours.

## T-741 Top 10

Cause: the row "Top 10 today" was no ranking. The app stored TMDB's trending titles of the week as an unordered set, in German, and showed them in the order of the playlist. Names such as "FR ★ Title 2026" or "FR ★ Title - 2026" never matched.

- `Trending` keeps the order, movies and series apart, in the language of the app and with the original name and year, from TMDB's list of the day. File `trending_v1.txt`, first line `trending-v2`; a list of the older version is fetched again. Used for 48 hours.
- `TopLogic` builds every way a provider may write a trending title (the marks found in this playlist, no year, the year of release and one year around it) and compares it with the title key. So the database index `lib` can be used as it is, and no name of a large playlist is taken apart.
- Home shows "Top 10 today · Movies" and "Top 10 today · Series" under the same block, each with at least 3 titles, with the place as a large number beside the poster.

Measured on the owner's playlist (47,015 movie names; 60 titles each of TMDB's lists of the day, in French): 31 movies and 38 series are found, before 0 movies and 0 series with a mark. The best placed ones stand at places 4, 7 and 8 (movies) and 1, 3 and 7 (series); the others are mostly not out yet or not in the list.

Limits: the ranking is TMDB's, worldwide, not a French one. A title the playlist does not have is left out, so number 1 is the best placed title of the playlist.

## T-742 Picture while a movie loads

Until the first picture of a movie or an episode its wide picture stands behind the loading sign, darkened. Only from the stored pictures, without a request: the line belongs to the movie. No picture stored: black, as before. Not for channels, not after a jump or during a refill. The reserve, the engine and the sign are not touched.

## T-743 Logo at the start

The window background shows the logo on black from the first moment (before: an empty dark window). `StartLogo` takes over at the same place: the mark comes closer, its play sign beats once (550 ms), then it fades (200 ms). The page is built underneath meanwhile. Any key or touch ends it. Once per process; not for a reminder or a card of the TV home screen, not in Simple Mode, not with animations off. It also runs on a weak device: the movement is drawn by the system's own thread.

## Checks

JVM: `TopLogicTest`, `TrendingLogicTest`, `HomeDbLogicTest`, `LookDefaultsLogicTest` and the colour tests. Pictures of Home, the row, the loading picture and the start window were drawn with `docs/redesign/tools/shots.sh`. The movement of the logo was not seen. The playlist was compared on this computer with the same rules, outside the app.
