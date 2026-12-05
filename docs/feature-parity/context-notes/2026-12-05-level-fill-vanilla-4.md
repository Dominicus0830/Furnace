# 레벨 이식 줄 4차 (d판 카드 기준)

- `LevelReader#getMaxLocalRawBrightness(pos, amount)` 두 인자 꼴: 서버 `BlockLevel.getMaxLocalRawBrightness(Pos, int)` 이 바닐라(가로 ±3천만 밖 15, 안 getRawBrightness)와 같아 한 인자 꼴과 같은 `outside=15` 로 연결. 시험: amount 0·4·15 서버 값과 같음, 월드 밖 15.
- `Level#setBlockEntity` 는 이식 줄이 필요 없다: 호환 shim 의 `LevelChunk.addAndRegisterBlockEntity`/`ChunkAccess.furnaceAddBlockEntity` 가 이미 떨어진 블록 엔티티를 NBT 로 서버 블록 엔티티에 싣는다(블록 엔티티 인자 틀을 새로 만들 이유 없음).
- 못 연 것(이유): `DimensionType` 받는 쪽 11줄 — 호환 쪽 DimensionType shim 이 없다(바닐라 record). levelgen 6장 — PerlinNoise·WorldgenRandom·TreeFeature 호환 shim 클래스가 없거나 빈 껍데기(DebugLevelSource)라 줄을 걸 곳이 없다(영역 6 shim 먼저). `Node` 값 객체 `distance*`·`hashCode`·`inOpenSet`·`toString` — 영역 3 길찾기 값 객체 몫.

## 영역 6(levelgen) 이식 줄 시작 (같은 PR)
- 전체 껍데기(T-260)에 있는 클래스는 shim 소스 없이도 이식 줄로 멤버를 이을 수 있다(PerlinNoise 껍데기·DebugLevelSource). 앞의 "shim 이 없어 못 연다"는 판단은 틀렸다 — 정정.
- `PerlinNoise.wrap(D)D`: 바닐라는 `Mth.lfloor`(long 바닥)인데 서버는 int 바닥이라 2^56(≈7.2e16) 이상 값에서 달랐다. 서버를 long 바닥으로 고쳤다(좌표 범위에서는 같은 값 — NoiseFastPathParityTest 2M 표본 + 경계·무한·NaN 추가).
- `DebugLevelSource.getBlockStateFor(II)`: 서버 `DebugWorldSource.vanillaStateFor` 새로 채움(바닐라 정적 표와 같은 식, 서버 블록 표 사용). 이를 잇느라 **반환 kind BlockState** 를 더했다(`kinds/state-return.md`).
- 못 연 것: `WorldgenRandom#seedSlimeChunk`(RandomSource 반환 kind 없음), `TreeFeature#isAirOrLeaves/validTreePos`·`StructurePiece#reorient`(LevelSimulatedReader·BlockGetter 인자 — 레벨 인자 kind 가 ServerLevel 만), `DimensionType` 받는 쪽(껍데기 record 는 서버 객체 짝 열쇠가 없다 — 성분 복사 값 kind 필요).
