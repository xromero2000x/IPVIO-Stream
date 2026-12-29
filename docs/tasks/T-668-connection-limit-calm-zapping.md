# T-668 Connection limit and calm zapping

**Goal:** Ordered by the repository owner on 29 Dec 2026 (LT-04 and LT-05 of `docs/audit/live-tv-2026-12-29.md`).

## Audit

- 429, 458 and 509 were treated as a short network break: asked again after 0.25 s and 1 s, up to 50 times, "Server error (458)". 429 and 509 were also repeated up to 6 times inside Media3 before that.
- Every key press opened a stream while the provider still counted the one before. Laboratory, one connection, 8 presses at two per second: 18 connections, 15 refused.

| Solution looked at | Result |
|---|---|
| Fixed rest of 0.3 s (first proposal) | Rejected: people press about twice a second, so each press would still open a stream |
| Fixed rest of 0.7 s | Rejected: every single change would be slower |
| **0.25 s, in a series 0.7 s, old connection closed at once** | Taken: only the first and the last channel open; the provider has a moment to free the old connection |
| Read the allowed connections from the account | Not needed for this, and many panels name a wrong number |

## Solution

1. `LiveRecoverLogic.connectionLimit`: 3, 5, 8, 12, 30 s as for movies (T-648), counted apart from other faults. Text from the second refusal on; after about a minute the final text with the buttons. 401 and 403 keep their 4 tries.
2. `ZapCalm`: see the table. Another version of the channel and "Try again" open without a rest.

**Affected files:** `LiveWaitLogic.kt` (new), `LiveRecoverLogic.kt`, `PlayerNet.kt`, `PlayerBuild.kt`, `PlayerScreen.kt`, `DictT669.kt` (new), `Lang.kt`.

**Risks:** Low to medium. A single change starts 0.25 s later. After the last pause nothing asks any more until "Try again" (before: up to 50 tries).

**Test results:** `LiveWaitLogicTest`, `LiveRecoverLogicTest`. Laboratory, same 8 presses: 3 connections, 1 refused. Limit that ends after 10 s: the channel plays by itself at the fourth request.

**Acceptance criteria and device steps:** B-987, T541. **Status:** done, not device tested.
