# Paper 이벤트 발사 다리 5부 (2026-12-20)

근거: 러너 수요 표 `research-2026-12-20-demand-*-v4.tsv`(event-unfired). Paper 1.21.1 빌드 133 javap 로 부르는 자리를 확인.

## EntityTameEvent · EntityBreedEvent (서버가 이미 부르던 Furnace 이벤트를 다리로 이음)
- 둘 다 Furnace 이벤트는 있었으나 Bukkit 으로 이어지지 않아 `EntityTameEvent`·`EntityBreedEvent` 처리기가 안 불렸다.
- Paper `Animal.spawnChildFromBreeding`: 경험치(1~7)를 **이벤트 앞에** 뽑아 `EntityBreedEvent(child, mother, father, breeder, breedItem, 경험치)` 에 싣고, 취소면 새끼도 쿨다운도 없고 사랑 상태 유지, 아니면 처리기가 바꾼 경험치로 구슬. Furnace 는 처리기가 있을 때만 앞당겨 뽑는다(없으면 finalizeBreeding 안에서 같은 순서로 뽑으므로 난수열 동일). `bredWith` = `Animal.breedItem`(먹여서 사랑 모드로 만든 먹이).

## ItemDespawnEvent · ItemMergeEvent (새 Furnace 이벤트 + 서버 후크)
- Paper `ItemEntity.tick/inactiveTick`: 나이가 despawnRate 이상이면 `ItemDespawnEvent`, 취소면 `age = 0` 으로 돌리고 끝(사라지지 않음).
- Paper `ItemEntity.merge(dest, destStack, src, srcStack)` 맨 앞에서 `ItemMergeEvent(없어질 쪽 src, 늘어나는 쪽 dest)`, 취소면 아무것도 안 합친다. Bukkit `getEntity()`=src, `getTarget()`=dest.
