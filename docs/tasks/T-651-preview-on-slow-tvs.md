# T-651 Live preview on Home and "Device performance"

**Goal:** "Weak device" does what its text says; slow TVs with 2 GB have no preview by default. Source: `docs/audit/weak-devices-solution-2026-12-28.md`.

**Affected files:** `DevicePerfLogic.kt`, `DevicePerf.kt`, `Playback.kt`.

**Acceptance criteria and device steps:** see B-973.

**Risks:** Low, visible: on devices up to 2 GB the preview is off after the update when the switch was never used. "Weak device" removes a stored "on" (key `home_preview`, name unchanged).

**Test results:** Rules only.

**Documentation:** CHANGELOG, BEHAVIOUR-REGISTER and TESTING (B-973, T527).

**Status:** done, not device tested.
