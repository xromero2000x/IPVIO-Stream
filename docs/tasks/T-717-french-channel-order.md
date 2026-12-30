# T-717 "All channels" in the order of French television

Ordered by the repository owner on 30 Dec 2026.

## Change

- `TntOrderLogic.kt`: the place of a channel from its name (`LiveBundleLogic.baseName`, so every quality counts), stable sort, the kept result.
- Used for "All channels" in `LiveTab.kt`, `PlayerLive.kt`, `PlayerGuide.kt` and for the guide opened from the menu (`MainActivity.kt`). `HomeScreen.kt` prepares the sorted list in the background. The channel list itself, the categories and stored data are unchanged.

## Numbers

Numbers 1 to 17 were confirmed by a web search on 30 Dec 2026; the pages could not be opened. 18 to 25 (T18, NOVO19, TF1 Series Films, L'Equipe, 6ter, RMC Story, RMC Decouverte, RMC Life) are from the knowledge of the assistant: **to be confirmed by the owner**. The order inside Canal+ was chosen by the assistant.

## Checks

Owner's list, 1,867 channels: 54 ms the first time, then 3 ms (build computer). Rows with quality versions bundled: 26 rows for numbers 1 to 25 (Public Senat and LCP share number 8), then Canal+. Not device tested. Device steps: B-1019.
