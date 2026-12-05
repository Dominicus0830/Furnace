# 레벨 이식 줄 4차 (d판 카드 기준)

- `LevelReader#getMaxLocalRawBrightness(pos, amount)` 두 인자 꼴: 서버 `BlockLevel.getMaxLocalRawBrightness(Pos, int)` 이 바닐라(가로 ±3천만 밖 15, 안 getRawBrightness)와 같아 한 인자 꼴과 같은 `outside=15` 로 연결. 시험: amount 0·4·15 서버 값과 같음, 월드 밖 15.
- `Level#setBlockEntity` 는 이식 줄이 필요 없다: 호환 shim 의 `LevelChunk.addAndRegisterBlockEntity`/`ChunkAccess.furnaceAddBlockEntity` 가 이미 떨어진 블록 엔티티를 NBT 로 서버 블록 엔티티에 싣는다(블록 엔티티 인자 틀을 새로 만들 이유 없음).
- 못 연 것(이유): `DimensionType` 받는 쪽 11줄 — 호환 쪽 DimensionType shim 이 없다(바닐라 record). levelgen 6장 — PerlinNoise·WorldgenRandom·TreeFeature 호환 shim 클래스가 없거나 빈 껍데기(DebugLevelSource)라 줄을 걸 곳이 없다(영역 6 shim 먼저). `Node` 값 객체 `distance*`·`hashCode`·`inOpenSet`·`toString` — 영역 3 길찾기 값 객체 몫.

## 영역 6(levelgen) 이식 줄 시작 (같은 PR)
- 전체 껍데기(T-260)에 있는 클래스는 shim 소스 없이도 이식 줄로 멤버를 이을 수 있다(PerlinNoise 껍데기·DebugLevelSource). 앞의 "shim 이 없어 못 연다"는 판단은 틀렸다 — 정정.
- `PerlinNoise.wrap(D)D`: 바닐라는 `Mth.lfloor`(long 바닥)인데 서버는 int 바닥이라 2^56(≈7.2e16) 이상 값에서 달랐다. 서버를 long 바닥으로 고쳤다(좌표 범위에서는 같은 값 — NoiseFastPathParityTest 2M 표본 + 경계·무한·NaN 추가).
- `DebugLevelSource.getBlockStateFor(II)`: 서버 `DebugWorldSource.vanillaStateFor` 새로 채움(바닐라 정적 표와 같은 식, 서버 블록 표 사용). 이를 잇느라 **반환 kind BlockState** 를 더했다(`kinds/state-return.md`).
- (정정, 아래 6차에서 모두 열었다: seedSlimeChunk·TreeFeature·DimensionType.) 못 연 것: `StructurePiece#reorient`(바닐라는 BlockGetter 로 이웃 4칸의 isSolidRender 를 읽고 상자 방향 속성을 바꾼다 — 서버는 PostCtx 위에 `reorientChest` 만 있어 BlockLevel 위로 일반화해야 한다).

## 5차(Level#isDebug)
- `Level#isDebug` 는 "서버에 대응 값이 없다"고 했던 판단이 틀렸다: 서버 `World.isDebugLevel()`(volatile, `levelKind` 로 한 월드 모든 차원에 같은 값)이 바닐라 `ServerLevel.isDebug`(levelData.isDebugWorld)와 같다. `@PortAnyThread` 표지 + `check=any` 줄. 시험은 시험·전역 스레드에서 서버 값과 같음.
- 여전히 못 연 것: `nextSubTickCount`(레벨마다 카운터를 쓰며 올리는데 서버는 region 별 ChunkLevel 카운터 — 칸 인자 없이는 어느 region 인지 정할 수 없음), `getSharedSpawnAngle`(서버에 스폰 각도 값 없음), `updateSkyBrightness`(바닐라는 필드에 저장, 서버는 요청 때 계산 — 이을 대상이 없다).
- 남은 level·levelgen 틀 기다림 카드는 플러그인 호출 수가 거의 0~1(점수 0)이라 새 틀을 더 만들 값이 작다 — 코디네이터에 우선순위 재검토 요청.

## 6차(새 틀 3종)
- **RandomSource 반환 kind**: 서버 옛 LCG 난수를 48비트 상태로 넘기고 호환이 shim LegacyRandomSource 로 되살린다(`kinds/random-return.md`). 서버 `LegacyRandomSource.seedSlimeChunk` 새로 채움(바닐라 `RandomSource.create(식 ^ salt)`) → `WorldgenRandom.seedSlimeChunk`.
- **레벨 인자 kind**: 이미 있었다 — `LEVEL_TYPES` 에 `LevelSimulatedReader`·`BlockGetter` 포함. 못 열던 이유는 틀이 아니라 서버 몸통이 없던 것: `block.TreeRules.isAirOrLeaves/validTreePos` 새로 채움(Paper 1.21.1 소스 줄 대조: 공기 || #leaves / #replaceable_by_trees). 월드 자신의 ServerLevel 만 받는다(플러그인 레벨은 정직하게 거절).
- **DimensionType**: value:v2(월드 열쇠)로 11개 읽기(`kinds/value-v2-dimension-type.md`). 서버 레코드에 `hasFixedTime`·`timeOfDay` 와 `@PortAnyThread` 접근자를 더했다.
- 간헐 실패 후보: `PortBridgeEntityCoreTest#raiderAdultChickenMinecartLines`("MinecartHopper: the entity is gone") — 전체 실행에서 한 번 실패, 단독 재실행 통과.

## 7차(StructurePiece.reorient·WorldBorder.clampToBounds, 반환 kind pos)
- `StructurePiece.reorient(BlockGetter, BlockPos, BlockState)`: 서버 `block.StructureRules.reorient`(BlockLevel 위 — 기존 `world.gen.structure.StructurePiece.reorientChest` 는 생성기 PostCtx 판이라 따로 둠). Paper 1.21.1 소스 줄 대조(이웃 4칸 상자면 그대로·꽉 찬 가림 블록이 하나면 반대쪽·아니면 반대→시계→반대). `isSolidRender` 는 `B.isFullOcclusion`(가림 + 꽉 찬 모양). facing 없는 상태는 바닐라처럼 IllegalArgumentException. 시험: 이웃 조합 7가지(상자·돌 하나/둘/없음 포함).
- `WorldBorder.clampToBounds(DDD)`·`(BlockPos)`: 서버 `WorldBorder.clampToBounds`(containing = floor, 상한은 max-1, @PortAnyThread). 이를 잇느라 **반환 kind pos**(asLong)와 any 줄의 자리 인자를 더함(`kinds/pos-return.md`).
- 못 연 것: `Level#getBlockRandomPos`(레벨마다 `randValue` 상태를 올리는데 서버에 그 값이 없다 — 칸 인자도 없어 region 을 못 정함), `Level#tickBlockEntities`·`prepareWeather`·`setSpawnSettings`(서버 월드가 틱 루프 안에서 스스로 함).

## 8차(LevelReader.hasChunksAt 세 꼴)
- `hasChunksAt(IIII)`·`(IIIIII)`·`(BlockPos, BlockPos)`: 바닐라(Paper 1.21.1 소스와 같음)는 블록 범위 → 청크 좌표(>>4)의 모든 칸이 `hasChunk`(= `ServerChunkCache.getChunkNow != null`, 로드된 FULL 청크)여야 참, 여섯 인자·BlockPos 꼴은 먼저 높이가 월드 높이와 겹치는지 본다. 앞서 "다중 region 이라 못 연다"고 했으나 서버 `World.isChunkLoaded` 가 월드 전체 로드 표를 어느 스레드에서든 읽으므로(최근 값) 지역 소유와 무관하게 `check=any` 로 열린다 — 정정. 서버 `World.hasChunksAt`·`hasChunksAtPos`(@PortAnyThread). BlockPos 꼴은 인자 모양이 여섯 인자 꼴과 같아 다리 이름이 겹쳐 서버 이름만 다르게 했다.
- 여전히 못 연 것: `shouldTickBlocksAt`(청크 틱 범위 — 서버 수명 규칙), `getChunkForCollisions`(청크 객체 반환 kind 없음), `LightEngine#getState`·`getDebugData`(빛 엔진 내부).
