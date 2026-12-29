# T-670 French channel names and "Original version"

**Goal:** Ordered by the repository owner on 29 Dec 2026 (LT-08, LT-10 of `docs/audit/live-tv-2026-12-29.md`).

## Audit

- 22 pairs of French names were one channel in two rows ("BEIN SPORT 1", "BEIN SPORTS 1"; "C NEWS", "CNEWS"; "LIGUE 1+ 2", "LIGUE1 + 2"), so the lighter version was not offered. "+1" (one hour later) was read as channel 1.
- French channels name the original sound "qaa" and the audio description "qad"; the menu showed "Qaa" and "Qad".

## Solutions compared

| Solution | Judgement |
|---|---|
| Table of French channels | Ages with every new channel, helps only what is listed |
| Similar names (one letter apart) | Would join "FRANCE 2" and "FRANCE 3" |
| **Same letters and digits, only spaces and Latin accents ignored** | No table; a space between two digits stays, so "LIGUE 1 10" is not "LIGUE 11 0". Only beIN needs a rule of its own for "SPORT" and "SPORTS". Chosen |

**Affected files:** `LiveBundle.kt` (`baseName`), `PlayerLogic.kt` (`trackKind`, `langLabel`), `DictT666.kt`.

**Not changed:** other scripts; the names on screen; stored data (the compared form is never stored); the matching with the TV guide. Guide identifiers from another version (LT-12) were left out: it would concern 12 channels and needs a change of the guide core.

**Risks:** Low. All 26 new joins in the owner's 1,867 names were read one by one: each is one channel (21 French, 5 Spanish).

**Acceptance criteria and device steps:** B-985, T539.

**Test results:** `FrenchChannelNamesTest`, `LiveBundleCountryTest`.

**Status:** done, not device tested.
