# 레벨 이식 줄 4차 (d판 카드 기준)

- `LevelReader#getMaxLocalRawBrightness(pos, amount)` 두 인자 꼴: 서버 `BlockLevel.getMaxLocalRawBrightness(Pos, int)` 이 바닐라(가로 ±3천만 밖 15, 안 getRawBrightness)와 같아 한 인자 꼴과 같은 `outside=15` 로 연결. 시험: amount 0·4·15 서버 값과 같음, 월드 밖 15.
- `Level#setBlockEntity` 는 이식 줄이 필요 없다: 호환 shim 의 `LevelChunk.addAndRegisterBlockEntity`/`ChunkAccess.furnaceAddBlockEntity` 가 이미 떨어진 블록 엔티티를 NBT 로 서버 블록 엔티티에 싣는다(블록 엔티티 인자 틀을 새로 만들 이유 없음).
- 못 연 것(이유): `DimensionType` 받는 쪽 11줄 — 호환 쪽 DimensionType shim 이 없다(바닐라 record). levelgen 6장 — PerlinNoise·WorldgenRandom·TreeFeature 호환 shim 클래스가 없거나 빈 껍데기(DebugLevelSource)라 줄을 걸 곳이 없다(영역 6 shim 먼저). `Node` 값 객체 `distance*`·`hashCode`·`inOpenSet`·`toString` — 영역 3 길찾기 값 객체 몫.
