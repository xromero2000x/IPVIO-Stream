# T-724 No learned pause when a connection ends by itself

Ordered by the repository owner on 30 Dec 2026, after the last part of `docs/audit/movie-stops-2026-12-30.md`.

## Goal

A movie does not wait for a connection the provider would have given at once.

## Change

- `ConnectionGateLogic.kt`, `GateDataSource.kt`: the learned pause (T-648) stays before a connection for another place after a jump. When the server or the line ended the last one, the next is asked for at once; only a refusal is waited out (3, 5, 8, 12, 30 s).

## Risks

A provider that counts its own ended connection for a while refuses once more than before, then the pauses after a refusal apply.

## Checks

`ConnectionGateLogicTest`; laboratory `docs/testing/GateLab.kt.txt`. Not device tested.
