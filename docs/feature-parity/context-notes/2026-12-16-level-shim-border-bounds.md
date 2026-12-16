# 레벨 영역 shim 채우기 — WorldBorder 범위 판정 둘 (2026-12-16)

- `WorldBorder#isBlockInBounds(II)Z`·`isChunkInBounds(II)Z` 를 이식 줄(`5-level-chunk-storage.ports`, kind=value:v2 check=any)로 이었다. Paper 1.21.1 바이트코드:
  - `isBlockInBounds(x, z)` = `isWithinBounds(BlockPos(x, 64, z))` = `isWithinBounds((double) x, (double) z)`.
  - `isChunkInBounds(cx, cz)` = 청크 **최대 모서리** 블록 `((cx<<4)+15, (cz<<4)+15)` 하나만 본다. 서버 `isWithinBounds(ChunkPos)` 는 두 모서리를 보므로 같은 메서드가 아니다 → 서버에 `isChunkInBounds` 를 따로 두었다(`@PortAnyThread`).
- 클라우드에서 측정 재현(Paper jar 는 paperclip 패치로): 던짐 9,107 → 9,105(살아 있음 45,795 → 45,797, T-263 기준).
- 레벨 영역 꼬리 판단: 남은 레벨 던짐은 거의 전부 새 kind 가 필요하다(리스너·열거형·OptionalLong·TagKey 반환, ServerLevel 받는 쪽, Paper 와 서버의 동기·비동기 차이). 예: `ServerLevel#setChunkForced` 는 Paper 가 같은 스레드에서 `getChunk` 로 즉시 불러오지만 서버 `World.setChunkForced` 는 주인 region 에 올려 두므로 관측이 달라 잇지 않았다.
