# 생물 아닌 엔티티 피해·피해 위치·불붙음 이벤트 Paper 맞춤 (2026-12-19)

Paper 1.21.1 빌드 133 을 동작 비교용으로만 읽었다(`CraftEventFactory.callNonLivingEntityDamageEvent`, `Entity.igniteForSeconds(F,Z)` 등).

## 구조
- 서버 `GameEvents.nonLivingDamage(엔티티, 종류, 피해, 원인, 직접, startCancelled)` → 처리기 뒤 피해, 취소면 NaN. 엔티티 쪽은
  `Entity.nonLivingDamageCancelled(source, amount, attacker, cancelOnZero, startCancelled)`. 단계 배열 없이 부르므로 호환 계층이 BASE 하나(함수 ZERO)로 만든다.
- 피해 위치는 `DamageContext.Extras.at(xyz)` → API `EntityDamageEvent.damageLocation()` → `CraftDamageSource` 명시 위치(월드는 원인 엔티티 월드라 원인이 없으면 null, Paper 그대로).
- 불붙음은 `GameEvents.entityCombust(대상, 초, 불붙인 엔티티, 블록 칸, byBlock)` → 초 또는 NaN. 도우미 `entity.Combust`(`event`, `byEntity`).
  `Entity`·`Player.igniteForSeconds(초)` 는 Paper 처럼 이벤트를 부르고, 이미 부른 자리는 `igniteForSeconds(초, false)`.

## 함정
- Paper 는 cancelOnZero 가 참인 자리(아이템, 갑옷 거치대)만 "피해 0 이면 취소"로 본다. 아이템 체력은 이벤트 값이 아니라 **받은 값**으로 깎는다.
- 보이지 않는 갑옷 거치대: 바닐라는 아예 무시, Paper 는 처음부터 취소된 이벤트 — 아무도 안 풀면 같다.
- 용암: 생물이고 아직 불붙지 않았을 때만 ByBlock(칸 모르면 블록 null), 그 밖에는 이벤트 없이 15초. 불 블록·번개는 취소면 미리 더한 불 틱 +1 을 되돌린다.
- 화염 활·화염 마법 부여는 바닐라 `minecraft:ignite` 효과라 Paper `Ignite` 갈래(주인 있으면 ByEntity). 위더 스켈레톤 화살은 그냥 igniteForSeconds(플레인 이벤트).
- `AbstractHurtingProjectile.tick` 은 바닐라도 `igniteForSeconds(1)` — Furnace 가 `setRemainingFireTicks(1)` 로 잘못 옮겨 있었다.
- 다른 region 의 플레이어를 불붙일 때 이벤트는 불붙이는 쪽 스레드에서 지금 부르고(Paper 순서), 결과 시간만 주인 스레드에서 붙인다.
- 엔더 진주: Paper 는 순간이동(PlayerTeleportEvent ENDER_PEARL)을 엔더마이트보다 먼저 한다 — 취소면 진주만 사라지고, 엔더마이트는 도착한 자리에.
