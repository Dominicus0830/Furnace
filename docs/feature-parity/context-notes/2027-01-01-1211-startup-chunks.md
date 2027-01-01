# 1.21.1 플러그인을 켤 때의 스폰 청크 (2027-01-01)

1.20.1 의 PR 1735(`2026-12-27-1201-startup-chunks.md`, ver/1.20.1)를 옮겼다. 스폰 티켓·`/forceload` 청크를 엔티티까지 올린 뒤 플러그인을 켜고, 그때까지 게임 틱을 붙잡는다.

- 1.21.1 의 스폰 티켓은 게임 규칙 spawnChunkRadius(기본 2 → 7x7 = 49청크)라 1.20.1(23x23)보다 기다릴 것이 적다.
- 켜지는 시간과 놓치던 청크 수는 1.21.1 에서 다시 재지 않았다(시험 `StartupChunkScanTest`, `SpawnChunkTicketTest` 만).
- 남은 차이(1.20.1 과 같음): 플러그인이 `createWorld` 로 만든 월드와 `worlds.autoload` 월드의 `/forceload` 청크는 기다리지 않는다.
