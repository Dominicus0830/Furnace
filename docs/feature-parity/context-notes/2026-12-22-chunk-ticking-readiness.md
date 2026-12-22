# 2026-12-22 청크 틱 준비 조건·불러오기 범위를 바닐라에 맞춤

## 바닐라 기준(1.21.1, Paper moonrise 도 같은 결과)
- 티켓 수준 L 에서 청크 수준 = L + 체비셰프 거리. 33 이하 FULL(올라옴), 32 이하 BLOCK_TICKING, 31 이하 ENTITY_TICKING.
- 수준만으로 승격하지 않는다: BLOCK_TICKING 은 둘레 1칸 청크가 모두 FULL(`ChunkMap.prepareTickingChunk` → `getChunkRangeFuture(holder, 1, FULL)`),
  ENTITY_TICKING 은 둘레 2칸이 모두 FULL 이어야 된다. 그래서 가장자리 청크는 수준이 맞아도 이웃이 덜 올라오면 틱하지 않는다.
- 플레이어 티켓(수준 31)은 서버 시야 정사각형에 걸려 시야 + 2 칸까지 FULL 로 올린다. `/forceload`·플러그인 틱 티켓(31)도 둘레 2칸을 올린다.
- 무작위 틱·자연 스폰·inhabitedTime 은 `isNaturalSpawningAllowed`(실제 ENTITY_TICKING) 청크에서만.

## Furnace 에서 바꾼 것
- `Region.readyLevel(cx, cz)`: 0 안 올라옴, 1 둘레 1칸 빠짐, 2 둘레 2칸 빠짐, 3 둘레 2칸 다 올라옴. 블록 틱·블록 이벤트는 2 이상,
  무작위 틱·자연 스폰·엔티티 구역 틱은 3. `fullChunkStatus` 도 티켓 수준과 이것 중 낮은 쪽.
- 성능: 청크마다 25칸을 매 틱 보지 않도록 `ReadyMemo`(청크 키 → 수준, 열린 주소 해시)에 기억하고, 월드의 청크 집합 판(`World.chunkSetVersion`,
  올림·내림 때 +1)이 바뀔 때만 비운다. 결과는 바닐라 조건 그대로.
- 불러오기 범위: 플레이어 모서리 불러오기를 `max(시야, 서버 시야) + 2` 정사각형으로, 내리기 보류도 같은 범위. 강제·플러그인 틱 티켓은
  `World.loadLevel31Ring` 으로 둘레 2칸을 올리고 내리기 보류(`ticking31Within(…, 2)`).

## 함정
- 시험이 장치 청크 하나만 올리면 이제 블록 틱이 안 돈다(바닐라도 같음). `BlockTickRangeTest`·`EntityTickRangeTest`·`NaturalSpawnChunkCountTest`
  는 둘레 청크까지 올리도록 고쳤다 — 시험의 기대값(바닐라 결과)은 그대로.
- 엔티티가 있는 청크라도 둘레 2칸이 덜 올라오면 그 구역 엔티티는 멈춘다(바닐라 ENTITY_TICKING 과 같음).
