# Paper 이벤트 발사 7 (2026-12-20): 아이템 내구도

## PlayerItemDamageEvent · PlayerItemBreakEvent (Paper 1.21.1 빌드 133 javap, ItemStack.hurtAndBreak)
- 순서: 무한 재료(크리에이티브)면 건너뜀 → 원래 피해(amount>0 일 때만) → 내구성(unbreaking)으로 줄임(난수) → 플레이어면 `PlayerItemDamageEvent(player, item, 줄인 뒤, 줄이기 전)` → 피해량이 바뀌었거나 취소면 인벤토리 다시 보냄(updateInventory) → 취소면 끝 → 피해 0 이하면 끝 → 발전 과제 item_durability_changed → 내구 증가 → 최대 이상이면 `count == 1` 이고 플레이어일 때 `PlayerItemBreakEvent`(내구가 최대인 모습) → shrink. 줄인 뒤 0 이어도 이벤트는 불리고 처리기가 올리면 깎인다.
- 비플레이어 생물은 Paper 가 `EntityDamageItemEvent` 를 부른다(이번엔 안 함, 서버 hurtAndBreak 가 몹 쪽도 같은 경로라 다음에 이어 붙이면 됨). 발사기(entity null)는 이벤트 없음.
- Furnace 는 hurtAndBreak 복사본이 네 곳이라 모두 맞춤: `BlockBreaking.hurtAndBreak`(도구·무기·가위 등 BlockActor), `Shields.hurtAndBreak`(방패·겉날개), `EnchantEffects.hurtStack`(가시 등 갑옷). 공통 자리는 `entity/ItemDamage`(fire/broken). `DispenseBehaviors.hurtAndBreak` 은 주인이 없어 안 부름(Paper 와 같다).
- 시험: `ItemDamageEventTest`(바꾸기·취소·0, 마지막 한 개만 부서짐), 호환 EventBridgeTest·RecorderPlugin, CancelContractTest 표.
