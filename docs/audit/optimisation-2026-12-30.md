# Audit: what can still be made faster or smaller (2026-12-30)

Question of the repository owner. Read at `92c4644b`. **Findings and proposals only, no app code changed.** Reference: weak ARM devices (Hitachi 65HAK5751, Xiaomi Mi Box S first generation), French, a list of 109,288 entries. Numbers come from the test APK and from a JVM on one core of the build computer. **Nothing was measured on a device**; an A53 core is several times slower (estimate).

## Already good, leave alone

- Start on a Fire TV stick, measured upstream (`docs/quality/fire-tv-t318-compare-2026-12-17.md`): first frame after 0.6 to 0.9 s, Home rows after about 1.2 s. The language of that device is not recorded; German needs no dictionary, so OP-01 may not show there.
- An unchanged list is neither parsed nor written to the database again. **Corrected in `small-devices-2026-12-30.md` (SD-01): not while no language choice is stored.** The refresh waits while something plays.
- Movie titles and channel names skip the translation (`raw = true`). Pictures are asked for in small sizes, few are decoded at once.
- Baseline profile: covers the whole app, 0 gaps found in the APK.

## Findings

| ID | Severity | Finding | Proven |
|---|---|---|---|
| OP-01 | high | **The texts of all 16 languages are worked through at every start.** 567 blocks, 3.0 million characters, for 3,407 rows of which French needs 0.28 million characters. JVM, cold: 0.51 s (1.3 s without compiled code). It runs beside the first screen, but the first translated text waits for it. The blocks stay in memory: 6 MB, 9.2 MB with the tables | measured on the JVM; the waiting read in `I18nCore.ensure`. The device writes its own number in Diagnostics, line "Start: stored list ... translations" |
| OP-02 | medium | **The APK carries libraries for x86.** 9.9 MB of 38.4 MB; no Fire TV stick, Xiaomi box or ARM TV uses them. Libraries are stored unpacked, so the same amount is taken on the device | sizes in the APK |
| OP-03 | medium | **After an installation by hand the app runs slower for a while.** Android compiles it with the profile later, when the device is idle. Upstream measured 1.8 s for the first start after an installation, 1.0 s compiled | upstream measurement, one device |
| OP-04 | medium | **Held arrows on the Home and Browse rows** send every repeat; the channel list and the title grid are already throttled (`TECH-DEBT.md` 25 a) | code |
| OP-05 | low | **A composed text not seen before** is compared with 257 patterns without looking at its first letters: about 0.1 ms on the JVM, 0.7 ms without compiled code | measured on the JVM |
| OP-06 | low to medium | **Home builds all rows again** when new genres are known, at most every 45 s and only without keys (T-521) | code, cost not measured |
| OP-07 | unknown | **A changed list is read and written completely** (T-522). With new titles every day that is once a day | cost on a device unknown |

## Proposals

| Task | Content | Gain | Risk | Order |
|---|---|---|---|---|
| T-709 (OP-01, OP-05) | At the first start after an installation the finished rows of the language in use are written to a small file in the cache folder, marked with the version and the language. Later starts read only that file; the blocks of the other languages are not touched. A missing or damaged file: as today. Patterns look at the first letters first | Laboratory: 297 KB, 0.08 s instead of 0.51 s; about 6 to 9 MB less memory. The first start after an installation or a language change stays as it is | low to medium: every text of the app goes through it. A test compares all rows in all languages with today's result | 1 |
| T-710 (OP-02), **declined by the owner** | Only `arm64-v8a` and `armeabi-v7a` in the APK | 9.9 MB less to download and to store | low; x86 devices and most emulators can no longer install it. Gradle change, needs approval | 2 |
| T-711 (OP-04) | The throttle of the channel list also for the Home and Browse rows | fewer pictures and rows drawn while an arrow is held | low to medium: focus paths | 3 |
| T-688 | Search button in an opened category (`search-in-movies-2026-12-29.md`) | comfort | low, visible | 4 |
| T-712 (`TECH-DEBT.md` 18) | The last picture stays until the next channel starts, instead of black | comfort, not faster | medium to high: player core, one more picture in memory | later |

Not recommended now:

- Letting R8 change the own code: the release did not start in two earlier attempts (ADR 0001, 0005).
- T-521 and T-522 before a number from the device.
- Own packages for 32 and 64 bit: 12 MB less each, but the wrong file does not install; more trouble than gain.

## What the owner can do today

1. After installing over `adb`: `adb shell cmd package compile -m speed-profile -f <package>`. It compiles at once (OP-03).
2. Send the two lines "Start: stored list ..." and "Refresh: ..." from Settings > Diagnostics of the Hitachi. The first decides how much T-709 brings, the second whether T-522 is worth it.
