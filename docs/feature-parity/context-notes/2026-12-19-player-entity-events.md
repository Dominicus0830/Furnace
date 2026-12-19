# 플레이어·엔티티 이벤트 발사 묶음 (2026-12-19, PR 1142)

근거: 러너 수요 표 `research-2026-12-19-unfired-events.tsv`(정적 분석이라 틀릴 수 있음). 이벤트마다 Paper 1.21.1 jar(paperclip 패치 → javap)로 **실제로 부르는 자리**를 확인한 뒤 만들었다. Paper 도 안 부르는 것(CommandRegisteredEvent 등 4개)은 건너뜀.

## 한 일
- 서버가 이미 부르던 Furnace 이벤트를 다리로 이음(`PlayerEntityEventMappings`): PlayerItemConsume, PlayerSwapHandItems, EntityMount·Dismount, VehicleEnter·Exit, PlayerBedLeave(setBedSpawn=true).
- 줍기(`ItemEntity.playerTouch`)를 Paper 바이트코드대로: 시도(PlayerAttemptPickupItemEvent) → 옛 PlayerPickupItemEvent → EntityPickupItemEvent. `Inventory.canHold`(빈 칸 있으면 전부), remaining=개수−canHold, 줍기 불가 플레이어는 미리 취소, 한 개도 못 넣으면 pickupDelay=-1, 줍기 연출(take)은 flyAtPlayer 일 때만. 취소는 flyAtPlayer 를 끈다(두 이벤트 공통 규칙) — 다리 push 에서 취소를 먼저 옮기고 fly 를 덮어써야 뒤따르는 취소 동기화가 못 덮는다.
- HangingBreakEvent: 틱(100틱마다 !survives → 블록이 공기면 PHYSICS 아니면 OBSTRUCTION), 피해(폭발=EXPLOSION, 때린 쪽 있으면 ENTITY, 없으면 DEFAULT), move(PHYSICS). 부순 쪽이 있으면 Bukkit HangingBreakByEntityEvent.
- VehicleDamageEvent(피해량 변경 가능, 취소=피해 없음)·VehicleDestroyEvent(취소 시 피해량 40 고정): 보트·수레.
- PlayerItemFrameChangeEvent: PLACE(interact)·ROTATE(interact)·REMOVE(hurt 의 아이템 빼기). 바꾼 아이템이 쓰인다.

## 알려진 차이(후속)
- PlayerItemConsumeEvent.setItem/replacement 는 Furnace 이벤트에 없어 반영 안 됨.
- 몹이 줍는 EntityPickupItemEvent 미구현(플레이어만).
- HangingBreak 의 부순 쪽: Paper 는 폭발·투사체에서 직접 엔티티(TNT 등)를 쓰는데 Furnace 는 hurtBy 의 attacker 만 안다.
- 액자 hurt 의 EntityDamageEvent(handleNonLivingEntityDamageEvent)는 이 묶음 밖.
- 시험 함정: EventBridgeTest 는 fire 키 클래스와 RecorderPlugin 핸들러 클래스가 정확히 같아야 한다(하위 클래스 ByEntity 를 따로 쏘면 부모 키가 2번 잡혀 실패).
- 서버 Player 는 Entity·LivingEntity 가 아님 → 플레이어 줍기 후크는 Player 인자를 따로 받는다.
