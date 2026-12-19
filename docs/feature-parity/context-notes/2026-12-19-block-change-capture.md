# 블록 변경 모으기(Paper captureTreeGeneration) 설계 — 뼛가루의 StructureGrowEvent·BlockFertilizeEvent

Paper 1.21.1 바이트코드(ItemStack.useOn, Level.setBlock, DispenseItemBehavior$9, SaplingBlock.advanceTree)로 확인한 동작이다.

## Paper 가 하는 일
- **뼛가루를 쓰는 동안(플레이어 `ItemStack.useOn`, 발사기 뼛가루)** `Level.captureTreeGeneration=true`. 이때 `setBlock` 은 월드에 쓰지 않는다.
  부술 수 있는 칸(`isDestroyable`)이면 "새 상태·플래그" 를 칸마다 한 번 기록(같은 칸을 다시 쓰면 마지막 상태·플래그)하고 true 를 돌려주고, 못 부수면 false. 읽기는 계속 옛 월드를 본다.
- 끝나고 동작이 성공(`consumesAction`)했고 기록이 있으면:
  1. 나무가 자랐으면(`SaplingBlock.treeType != null`) `StructureGrowEvent(클릭 칸, treeType, bonemeal=플레이어 사용 true/발사기 false, 플레이어/null, blocks)`.
  2. 언제나 `BlockFertilizeEvent(클릭 칸 블록, 플레이어/null, blocks)`. blocks 는 1번과 **같은 목록**이고, 1번이 취소됐으면 이 이벤트는 취소된 채 불린다.
  3. **BlockFertilizeEvent 가 취소되지 않았으면** 기록을 칸 순서대로 적용(`CapturedBlockState.update`, 기록한 플래그). 취소면 아무것도 안 놓인다. 뼛가루는 어느 쪽이든 이미 줄어 있고 되돌리지 않는다(생존 모드).
- 묘목이 이미 기록 중이면 `advanceTree` 는 자기 이벤트를 부르지 않고 기록만 한다(자연 성장일 때만 직접 StructureGrowEvent, 이미 구현됨 — PR 1148).

## Furnace 설계
- `BlockCapture`(블록 패키지, 새): region 스레드 하나에서만 쓰는 기록 상자. `writes: LinkedHashMap<칸, {x,y,z,상태,플래그}>`, `treeType`.
- `BlockLevel.blockCapture()` 기본 null, `ChunkLevel` 이 필드로 들고 `setBlock` 맨 앞에서 `capture != null` 이면 기록만 한다(`isDestroyable` 10종 거르기는 LiveFeatures 와 같은 표).
- 나무: `LiveFeatures` 는 사본 격자에서 만들고 적용 전 gate 에 목록을 준다. 기록 중이면 gate 는 목록을 상자에 넣고 `LiveFeatures.TAKEN` 표지를 돌려주어 "놓은 것으로 치되 월드에는 안 쓴다". `TreeGrower` 가 treeType 을 상자에 적는다.
- `BoneMealCapture.run(...)`: 플레이어 뼛가루(`ItemUse.boneMeal`)·발사기 뼛가루가 감싼다. 이벤트 구독자가 없으면 상자를 쓰지 않는다(바닐라 그대로, 성능·parity 보존).
- `GameEvents.bonemealGrow(...)` 가 위 1·2번 이벤트를 한 목록으로 부르고 적용할 목록(또는 취소 null)을 돌려준다. 새 Furnace 이벤트 `BlockFertilizeEvent` + Bukkit 다리.

## 판단 사항(플러그인 성패에 영향)
- 구독자가 있을 때만 "기록 후 적용" 으로 바뀐다. 구독자가 없을 때와 있을 때 한 틱 안의 읽기 순서가 달라질 수 있는데, 구독자가 있으면 Paper 와 똑같고 없으면 바닐라와 똑같다(둘 다 겉으로 보이는 결과는 같다).
- 취소해도 뼛가루는 줄어든다(Paper 와 같음). 취소 시 ITEM_USED 통계는 Paper 가 올리지 않는데 Furnace 쪽은 이번에 건드리지 않는다.
