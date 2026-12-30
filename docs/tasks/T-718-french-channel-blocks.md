# T-718 "All channels" after Canal+: sport first, then themes

Ordered by the repository owner on 30 Dec 2026 ("order only"). Fixed channel numbers on screen and for the digits of the remote were offered and **not** chosen.

## Change

- `TntOrderLogic.kt`: blocks after Canal+ (B-1019). The name decides first, then a category that names a theme, then hints in the name. One pass gives all versions of a channel the same place.
- `LiveBundle.kt`: for beIN only, "EVENTS ONLY" behind the name is not part of the name, so the two entries of beIN MAX 4 to 9 are one row. This also applies in the categories.
- Public Senat moved from the place of LCP to the news block, so position and national number agree from 1 to 25 when the playlist has all of them.

## Checks

Owner's list: 1,867 channels, 1,335 rows; sorting took 47 to 97 ms the first time, 9 to 18 ms again (build computer). 5,113 unit tests, 0 failed, 3 skipped. Not device tested. Device steps: B-1019.

## Limits

A French channel that neither name nor category explains comes after the round-the-clock channels. The order inside the themes is the one of the playlist, apart from a few well-known channels.
