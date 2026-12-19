# 플레이어 블록 부수기: 드롭 모으기·BlockBreakEvent 조절·BlockDropItemEvent (2026-12-19)

Paper `ServerPlayerGameMode.destroyBlock`(javap 로 확인)과 같은 순서로 맞춘다.

1. BlockBreakEvent 를 만들 때 크리에이티브가 아니고 `hasCorrectToolForDrops(기본 상태)` 면 `getExpDrop` 으로 경험치를 **미리** 뽑아 이벤트에 담는다(난수는 취소돼도 쓴 것).
2. 이벤트가 통과하면 `captureDrops` 를 켠다 — **playerWillDestroy·removeBlock 앞**이라 상자 쏟아짐 같은 `onRemove` 드롭도 모은다.
3. 크리에이티브가 아니면 mineBlock, 지웠고 맞는 도구면 `playerDestroy(…, isDropItems, includeExp=false)`(경험치는 따로 뽑으므로).
4. 모으기를 끈다. `isDropItems` 면 BlockDropItemEvent(크리에이티브·빈 목록이어도 부른다). 취소면 아무것도 안 넣고, 목록에 남은 것만 월드에 넣는다(그제서야 아이템 스폰 이벤트). `isDropItems` 가 거짓이면 모은 것도 버린다.
5. 지웠으면 `popExperience(이벤트의 expToDrop)`.

구현: `BlockLevel.setCaptureDrops/addCapturedDrop`(ChunkLevel 은 `addFreshEntity` 에서 빈 아이템을 거른 뒤 목록에만 넣는다 — Paper `ServerLevel.addEntity` 와 같은 자리, 스폰 이벤트 앞), `BlockBehavior.playerDestroy(…, includeDrops, includeExp)`(Ice·TurtleEgg·DoublePlant·Beehive 가 같은 모양으로 넘긴다; 벌집의 bee_nest_destroyed 는 드롭을 끄면 안 준다), `BlockBreaking.Host.controlsBreak/decideBreak/dropItems`.

**구독자가 없으면 바닐라 순서 그대로**다(BlockDestroyEvent 와 같은 방침 — 경험치 난수 차례가 Paper 와 다른 것은 구독자가 있을 때만 맞춘다).

이전에는 호환 계층 `BlockBreakEvent#setDropItems/getExpToDrop/setExpToDrop` 이 `UnsupportedFeature` 를 던져 이 메서드를 부르는 플러그인이 실패했다. 이제 값이 오가고(`Mappings` 의 push/pull) 서버가 따른다.

남긴 것: 블록 상태 스냅샷(`BlockDropItemEvent#getBlockState`)은 부수기 전 블록 종류·상태만 담고 블록 엔티티 데이터는 없다.
