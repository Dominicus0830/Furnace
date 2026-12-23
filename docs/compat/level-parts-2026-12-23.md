# 월드·청크의 남은 자리 (2026-12-23)

앞 묶음([청크 자리](chunk-holders-2026-12-22.md)·[이웃 갱신기와 구조물 묶음](level-updaters-structure-sets-2026-12-22.md)) 뒤에 남은 작은 자리들이다.
서버 값은 어댑터 전용 다리 `LevelInternals`(`furnace-api`)로 오간다.

## 청크마다의 예약 틱 (`LevelChunk.getBlockTicks`·`getFluidTicks`)

- 로드된 청크는 서버 큐에서 그 청크 것만 골라 보는 보기(`NmsChunkTicks`)다. 쌓기·빼기·지우기·저장 모양이 서버 큐에 바로 닿는다.
- 디스크에서만 읽은 청크는 저장 파일의 `block_ticks`·`fluid_ticks` 를 Paper 몸통(`LevelChunkTicks.load`)으로 푼다.
- 로드된 청크의 예약 묶음만 레벨에서 떼는 것(`unregisterTickContainerFromLevel`)은 서버에 없어 `UnsupportedNmsCall` 이다.

## 진동을 듣는 이 (`LevelChunk.getListenerRegistry`)

- 구역(16칸)마다의 서버 목록을 비춘다. 플러그인이 넣은 `GameEventListener` 는 서버의 스컬크 감지체와 같은 줄에서 불린다.
- 듣는 이가 예외를 던지면 로그를 남기고 그 뒤로는 부르지 않는다. 청크가 내려가면 바닐라처럼 함께 사라진다.

## 플러그인이 직접 만든 청크 (`new LevelChunk(…)`·`EmptyLevelChunk`)

- 섹션·하이트맵·블록 엔티티·예약 틱·듣는 이를 그 객체 안에만 둔다(`FurnaceLooseLevelChunk`).
- **Paper 와 다른 점:** Paper 는 이런 청크에 블록을 쓰면 놓기·치우기 반응을 월드의 같은 칸에서 돌린다. Furnace 는 돌리지 않는다.
  그 칸의 주인 스레드가 아닐 수 있고, 월드에 없는 청크의 쓰기가 월드를 바꾸게 되기 때문이다.
- 이 청크를 월드의 틱에 걸 수는 없다(`registerTickContainerInLevel` 은 `UnsupportedNmsCall`).

## 직접 만든 빛 엔진 (`new BlockLightEngine(…)`·`new SkyLightEngine(…)`)

- Paper 몸통이 그대로 돈다. 값은 엔진 객체 안에만 있고 서버의 빛 계산과 이어지지 않는다(Paper 도 서버 빛은 다른 엔진으로 계산한다).
- Paper 의 청크는 `getSkyLightSources()` 가 null 이다. 그래서 하늘빛 엔진에 Paper 식 청크를 주면 구역 전체가 열린 하늘로 계산된다. Furnace 도 같다.

## 레벨 저장 값 (`PrimaryLevelData`)

| 값 | 이어진 곳 |
|---|---|
| 예약 함수(`getScheduledEvents`) | 서버의 `/schedule` 큐. 서버가 아는 두 종류(함수, 함수 태그)만 넣을 수 있다 |
| 떠돌이 상인 지연·확률·번호 | 주 오버월드의 상인 값. 다른 월드는 읽으면 0, 쓰면 `UnsupportedNmsCall` |
| 난이도·잠금·기본 게임 모드 | 서버 값. 잠금을 저장하지 않는 월드와 주 월드가 아닌 곳의 게임 모드 쓰기는 `UnsupportedNmsCall` |
| 월드 경계 | 지금 경계의 사본 |
| 드래곤 전투 | 마지막으로 저장한 값 |
| 까닭 있는 `setRaining`·`setThundering` | 그 까닭으로 날씨 이벤트를 부르고, 취소되면 바꾸지 않는다 |

## Bukkit 쪽 빈칸 (`CraftWorld`)

`hasCollisionsIn`, `lineOfSightExists`, `getFluidData`, `getMoonPhase`, `getBlockState(int, int, int)`, `createEntity`, `addEntity`, 칸을 고르는 `generateTree` 둘을 채웠다.
걸개·그림·매듭은 붙을 벽을 월드에서 찾아야 해서 `createEntity` 로 만들 수 없다(`spawn` 은 된다).

## 함께 고친 버그

바로 답하는 Bukkit 메서드 여덟 개가 이벤트 처리기나 명령 안에서 예외를 냈다. 서버에 일을 맡기고 기다리는데, 서버 스레드는 기다릴 수 없기 때문이다.
비동기 스레드에서만 됐다.

- `sendGameEvent`, `locateNearestRaid`: 그 칸의 region 을 이 스레드가 갖게 한 뒤 그 자리에서 한다.
- `getEntityCount`, `getTileEntityCount`, `getTickableTileEntityCount`, `getChunkCount`, `getRaids`, `getRaid`: 월드의 region 을 모두 빌린 뒤 더한다(`LevelInternals.claimWorld`).
  바쁜 region 은 틱이 끝나기를 기다린다. Paper 는 주 스레드 하나가 월드를 다 갖고 있어 이런 기다림이 없다. 자주 부르는 플러그인은 비동기 스레드에서 부르는 편이 낫다.

## 남은 것

- `CraftLimitedRegion`(블록 채우기 단계의 작은 구역)의 엔티티·블록 엔티티 목록, 바이옴 쓰기, 갱신 예약.
