# 플레이어의 게임 모드·블록 캐기 상태·자체 값 (2026-12-22)

⑦ 묶음. 앞 묶음은 `entity-level-values-2026-12-22.md`. 막힌 몸통이 로컬 측정으로 2,602 → 2,553 이 됐다(전체 껍데기, T-263 기준).

## 게임 모드
- `ServerPlayer.setGameMode(모드, 까닭, 문구)` 와 `ServerPlayerGameMode.changeGameModeForPlayer(…)` 는 서버의 한 길(`PlayerVitals.changeGameMode`)로 간다. 서버 이벤트가 Bukkit 이벤트로 옮겨질 때 플러그인이 준 문구를 싣고, 처리기들이 본 그 이벤트 객체를 돌려준다(`NmsGameModes`). 아무 스레드에서 부를 수 있다.
- `changeGameModeForPlayer` 는 모드·능력·탭 목록까지다. 게임 이벤트 패킷·탈것·카메라는 `setGameMode` 의 몫이다(Paper 와 같다).
- `setGameModeForPlayer` 는 값만 바꾼다(이벤트·패킷 없음).
- 서버 이벤트에 까닭(`Cause`)이 생겼다: 플러그인, `/gamemode`, `/defaultgamemode`, 하드코어 죽음, 알 수 없음.

## 서버 값에 이은 필드
값은 모두 서버의 `PlayerNamedFields` 표에 있다. 플레이어를 가진 region 스레드에서 읽고 쓴다(게임 모드 둘의 읽기는 아무 스레드).

| 바닐라 | 서버 |
|---|---|
| `ServerPlayerGameMode` 의 캐기 상태 8개 | `BlockBreaking` 의 같은 이름 |
| `lastSentHealth/Food/Exp`, `newExp/newLevel/newTotalExp`, `keepLevel` | `PlayerVitals` |
| `levitationStartPos/Time`, `startingToFallPosition`, `enteredLavaOnVehiclePosition` | `PlayerAdvancements` |
| `containerCounter`, `timeOffset`, `relativeTime`, `pluginRainPosition(Previous)`, `lastKnownClientMovement` | `Player` |
| `currentImpulseImpactPos`, `currentExplosionCause`, `flyingFallDamage`, `wasUnderwater`, `reducedDebugInfo` | `PlayerVitals`(뒤의 둘은 새 칸) |
| `wardenSpawnTracker` | 필드 셋이 서버 값에 묶인 보기(`NmsLinkedWardenTracker`), 계산은 Paper 몸통 |
| `chunkTrackingView` | Paper 도 늘 `EMPTY` 다(청크 보내기는 moonrise). 쓴 값만 든다 |

## 통계와 점수판
- `CraftScoreboardManager.forAllObjectives` 가 주 점수판과 플러그인 점수판 전부를 돈다. NMS 점수판의 `forAllObjectives` 는 늘 빈 결과였는데 서버 목표를 기준별로 묶어 준다.
- NMS `ServerStatsCounter.setValue` 는 이제 통계만 바꾼다. 전에는 점수판 목표도 같은 값으로 맞춰서 `awardStat` 이 두 번 더했을 것이다.

## 막아 둔 것
- `ServerPlayerGameMode.tick`: Paper 는 `gameTicks` 를 벽시계 틱(`getLagCompensationTick`)으로 놓는다. Furnace 는 바닐라처럼 1씩 센다. Paper 몸통을 그대로 돌리면 캐는 중인 블록이 바로 깨진다.
- `ServerPlayerGameMode.useItemOn`: `firedInteract` 등 지난 상호작용의 결과를 서버가 들고 있지 않다.
- `ServerPlayer.doTick`·`moveCloak`·`lastSectionPos`·`containerSynchronizer`: 서버가 스스로 하는 일이거나 같은 값이 없다.
