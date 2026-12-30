# T-709 Only the texts of the language in use are read at the start

Ordered by the repository owner on 30 Dec 2026 (OP-01 and OP-05 of `docs/audit/optimisation-2026-12-30.md`), French first, then English and Spanish. T-710 (no x86 libraries) was declined: the APK keeps them.

## What was wrong

At every start the dictionaries of all 16 languages were registered (567 blocks, 3.0 million characters) and worked through for the one language in use. The first translated text on the screen waited for it, and the blocks stayed in memory.

## Change

- `app/src/main/assets/texts/fr.txt`, `en.txt`, `es.txt`: the finished rows of one language, about 290 KB each before packing. They are a **generated copy** of the `Dict*.kt` files, which stay the only place to edit.
- `I18nCore.source`, `readReady`, `export`: a language with a file reads only that. The dictionaries are registered when another language is needed, in the same order as before (blocks registered meanwhile come after them).
- `Lang.attach`: gives access to the files. Called first in `MainActivity.onCreate` and in `General.init` (workers, receivers). Without it, or when a file is missing or cut, everything works as before, only slower.
- Patterns ("{0} of {1}") look at their fixed beginning and end before the slow comparison, for all languages, and are prepared only when they are needed.
- The other 13 languages: same way as before.

The audit had proposed a file written on the device at the first start. Files in the APK are better: the first start after an installation is fast too, and nothing is stored on the device.

## After every change of a text

```bash
WRITE_READY_TEXTS=1 ./gradlew testDebugUnitTest --tests '*ReadyTextsTest*'
```

Then commit `app/src/main/assets/texts/`. When it is forgotten, `ReadyTextsTest` fails and names the command.

## Checks

- 5,091 unit tests, 0 failed, 3 skipped; debug and bench builds and check scripts clean. `ReadyTextsTest` compares every row and more than 5,000 texts per language, with and without the file; missing, cut and damaged files fall back.
- JVM, one core, cold: French ready after 0.21 to 0.23 s instead of 0.54 s; without compiled code, as shortly after an installation, 0.16 to 0.19 s instead of 1.4 s. The memory of the blocks (6.1 MB) and tables (1.5 MB) is saved. A composed text not seen before: 0.03 ms instead of 0.08 ms.
- Robolectric (`docs/testing/HeldRowsLab.kt.txt`): French, English and Spanish out of the assets with 0 blocks registered, then Italian, Polish, German and French again.
- **Not measured on a device.** Diagnostics, line "Start: stored list ...", shows the times there.

Device steps: B-1014.
