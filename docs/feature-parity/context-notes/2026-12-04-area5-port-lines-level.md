# 2026-12-04 영역5: 이식 줄 kind=level 두 줄 (isRainingAt, isWaterAt)

- `Level#isRainingAt(BlockPos)`: Paper 바이트코드 = isRaining → canSeeSky → getHeightmapPos(MOTION_BLOCKING).y > pos.y 면 거짓 → 바이옴 getPrecipitationAt == RAIN. 서버 `ChunkLevel.isRainingAt` 이 같은 순서.
- `LevelReader#isWaterAt(BlockPos)`: getFluidState(pos).is(#water) = 서버 `Fluids.isWater`(물·흐르는 물).
- 같은 NMS 클래스(`Level`)에 머리줄을 둘 둘 수 있다(받는 쪽 서버 클래스가 다르면: `world.World`(any) / `block.BlockLevel`(pos)).
- 일부러 뺀 짝(몸통이 달라서 손 구현 필요):
  - `isDay`·`isNight`·`getSkyDarken`·`getMaxLocalRawBrightness`: 바닐라는 `skyDarken` 을 틱마다 `updateSkyBrightness` 로 저장한 칸이고 isDay 는 `!hasFixedTime`; 서버는 그때그때 계산하고 `hasSkyLight` 로 판정 → 연결 전에 저장 칸·판정 식 맞추기.
  - `isRaining`·`isThundering`: 바닐라 isThundering 은 `hasSkyLight && !hasCeiling && thunder*rain > 0.9`, 서버는 `LevelServices` 구현마다 다름(`World` 에 없음) → check=any 대상이 없다.
  - `levelEvent(int,BlockPos,int)`: 서버 짝 `globalLevelEvent` 는 ServerLevel.globalLevelEvent 이지 levelEvent(null,…) 이 아니다.
  - `blockEntityChanged`: 서버 몸통은 같지만(hasChunkAt → 저장 표시) 값으로 관찰할 길이 없어 시험을 못 써서 보류.
- 시험 `PortBridgeLevelReadsTest`: 같은 칸에서 스텁 값 = region 레벨 직접 호출 값(마른·젖은 날씨, 지붕 밑, 물·용암·돌).
