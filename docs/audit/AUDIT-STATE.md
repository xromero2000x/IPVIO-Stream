# Audit state

Full audit of IPVIO Stream with the skill `/app-audit` (`.claude/skills/app-audit/SKILL.md`). One stage per chat, findings only; fixes come later in their own branches.

Started: 2026-12-08 (after release 1.5.7). Base: `main` at version 1.5.7.

| # | Stage | Model | Effort | Status | Findings file |
|---|-------|-------|--------|--------|---------------|
| 0 | Inventory | Sonnet 5.5 | medium | open | |
| 1 | Start and loading | Opus 5.5 | high | open | |
| 2 | Player and Live TV | Opus 5.5 | high | open | |
| 3 | Sources and EPG | Opus 5.5 | high | open | |
| 4 | Screens (performance and focus) | Opus 5.5 | high | open | |
| 5 | Settings and data safety | Opus 5.5 | high | open | |
| 6 | Network, phone remote, security | Opus 5.5 | max | open | |
| 7 | Downloads, Sport Hub, extras | Sonnet 5.5 | high | open | |
| 8 | UI and UX review | Opus 5.5 | high | open | |
| 9 | Wording | Sonnet 5.5 | medium | open | |
| 10 | Tests and tech debt | Sonnet 5.5 | high | open | |
| 11 | Summary and roadmap | Opus 5.5 | high | open | |

Next: stage 0 (inventory), new chat, command `/app-audit`.

Notes for stage 1 and 6: T-151 (update), T-152 (playlist list) and T-153 (M3U titles) changed `AppUpdate.kt`, `PlaylistStore.kt`, `MainActivity.kt` and `Models.kt` in 1.5.7.
