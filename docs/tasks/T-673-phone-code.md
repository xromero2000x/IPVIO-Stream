# T-673 Phone pages: 6 digits and no requests of other web pages

**Status:** done in code, not device tested.

**Goal:** Harder to guess, and not usable by a foreign web page.

**Origin:** Taken over from the original project `Emrodev/IPVIO-Stream` (GPL-3.0), its T-667 with its correction. Chosen by the repository owner from `docs/audit/upstream-1.6-2026-12-29.md` (UP-01).

**Affected files:** `PhoneImport.kt`, `PhoneEditLogic.kt`, `PhoneContentPage.kt`, `RemoteLogic.kt`

Not taken over: the QR code without the code. It would mean typing 6 digits on every phone, and was not asked for.

**Tests:** see TESTING T544 and the register entry B-990. 4,980 unit tests, 0 failed, 3 skipped (all four together); debug and bench builds and check scripts clean. Not device tested.
