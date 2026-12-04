# 2026-12-04 영역5: 이식 줄 첫 두 줄과 남은 짝이 기다리는 것

`ports-1.21.1/5-level-chunk-storage.ports` 를 처음 만들었다. 지금 틀(P1)로 되는 것은 **받는 쪽이 필요 없는 순수 정적 계산**뿐이라 두 줄이다.
- `Node.createHash(III)I` ↔ 서버 `Node.createHash`, `VibrationSystem.getRedstoneStrengthForDistance(FI)I` ↔ 서버 같은 이름. 둘 다 Paper 1.21.1 바이트코드를 읽어 서버 몸통이 같은 식임을 확인했다(`Mth.floor` 와 `(int)Math.floor` 는 이 식의 값 범위에서 같다). 시험 `PortBridgeLevelChunkStorageTest` 가 격자 값으로 견준다.

G4 짝 335줄 중 나머지가 기다리는 것(받는 쪽 객체 kind 가 틀에 없다 — 줄 형식은 README `지금(P1) 되는 것` 참고):
| 받는 쪽 | 줄 수(대략) | 필요한 것 |
|---|---|---|
| `WorldBorder` | 30 | 값 객체 kind(보더는 월드마다 하나 — `World` 에서 찾는 짝) |
| `Level`·`LevelAccessor`·`LevelReader` | 33 | 레벨 kind 가 *받는 쪽*으로도(지금은 인자로만) |
| `Path`·`Node`·`*NodeEvaluator`·`BinaryHeap`·`PathFinder`·`PathfindingContext`·`Target` | 약 90 | 엔티티 받는 쪽 kind(PR 679)와 값 객체 kind, 길찾기는 몹(영역 3) 소유 |
| `MapItemSavedData`·`BaseCommandBlock`·`DimensionType`·`EndDragonFight`·`Explosion`·`BaseSpawner`·`LootContext` 등 | 약 100 | 각자 값/블록 엔티티 kind. 서버 메서드가 서버 형식(`ChunkLevel`·`Pos`·`MapData.Banner`)을 받는 줄은 인자 kind 도 필요 |

서버 메서드가 NMS 와 인자 모양이 달라 짝이 아닌 것도 섞여 있다(예: `MapItemSavedData#toggleBanner(LevelAccessor,BlockPos)` ↔ `MapData#toggleBanner(II Banner J)`, `Level#updateSkyBrightness()` ↔ `skyDarken(FFF)`). 그런 줄은 이식 줄이 아니라 손 구현이 맞다.
