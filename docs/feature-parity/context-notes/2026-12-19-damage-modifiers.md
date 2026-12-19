# 피해 이벤트 단계 값(Bukkit DamageModifier) — Paper 1.21.1 맞춤 (2026-12-19)

> 둘째 묶음(`2026-12-19-damage-paper-flow.md`)에서 "단계를 직접 바꿀 때만 Paper 규칙" 구조를 없애고 생물 피해를 늘 Paper 흐름으로 바꿨다. 아래 "Furnace 구조"의 되돌림·바닐라 불변식 설명은 그 전 기록이다.

근거: Paper 1.21.1 빌드 133 jar(paperclip + 바닐라 server.jar 를 `paperclip-bspatch.py` 로 패치)를 javap·디컴파일로 읽음 —
`LivingEntity.hurt`·`handleEntityDamage`·`computeAmountFromEntityDamageEvent`·`actuallyHurt(source, f, event)`, `Player.actuallyHurt`, `Wolf.actuallyHurt`,
`CraftEventFactory.handleLivingEntityDamageEvent`·`handleEntityDamageEvent`, API `EntityDamageEvent`·`EntityDamageByEntityEvent`·`EntityDamageByBlockEvent`.
(디컴파일 결과는 커밋하지 않았다.)

## Paper 가 하는 일
- `hurt` 는 무적 창 검사(받은 값 ≤ lastHurt 면 끝)를 **이벤트 앞**에서 받은 값으로 한다. 그다음 `handleEntityDamage(source, amount)` — 창 안이어도 BASE 는 받은 값 전부.
- 단계 식 7개(익명 `Function<Double, Double>`, double 계산·안에서 float 변환)를 차례로 부르며 **단계마다 float 로 잘라 float 로 더해** 처음 값을 만든다:
  FREEZING(`#is_freezing` && `#freeze_hurts_extra_types` → ×5) → HARD_HAT(`#damages_helmet` && 머리 칸 → ×0.75) → BLOCKING(isDamageSourceBlocked → 0) →
  ARMOR(getDamageAfterArmorAbsorb, 내구도 안 깎음) → RESISTANCE(`f*(25-(amp+1)*5)/25`, max 없음) → MAGIC(getDamageAfterMagicAbsorb 의 저항 뒤 부분 + 마녀) → ABSORPTION.
- 맵에 담는 단계: BASE·ARMOR·RESISTANCE·MAGIC·ABSORPTION 늘, FREEZING 은 피해 종류가 `minecraft:freeze` 일 때만(태그 아님), HARD_HAT 은 `#damages_helmet`, BLOCKING 은 플레이어만.
  → 몹은 방패로 막아도 BLOCKING 이 없어 피해가 줄지 않는다(Paper 동작, 바닐라 몹은 방패를 들지 않음).
- 이벤트 뒤: lastHurt = (float)BASE + BLOCKING + FREEZING + HARD_HAT. 체력에는 `(float)getFinalDamage()`(창 안이면 - lastHurt).
  actuallyHurt: 저항 통계 → 투구 내구도(**최종 피해 f** 로) → 방어구 내구도(BASE+BLOCKING+HARD_HAT) → 방패 내구도(-BLOCKING)·밀치기(거리² ≤ 40000) →
  흡수(-ABSORPTION) → 사람이고 f ≤ 0 이면 체력 그대로 true, 아니면 허기·통계·기록·체력 - f(몹은 흡수도 - f, f 가 0 이어도).
  플레이어는 `BASE == 0 && amount == 0` 이면 hurt 가 false.
- `setDamage(double)` 은 각 단계 식의 (옛 값 - 새 값) 차이만큼 단계 값을 옮긴다(양수 단계는 0 아래로, 음수 단계는 0 위로 못 감). 식은 부를 때의 엔티티 상태를 읽는다.

## Furnace 구조
- 서버가 피해 이벤트에 `DamagePreview`(furnace-api, 호환 계층용)를 붙인다 — 이벤트 시점 바닐라 단계 식(살아 있는 식). 구독자가 없으면 만들지 않는다(`GameEvents.wantsEntityDamage`).
  몹 `LivingEntity.LivingDamagePreview`, 플레이어 `PlayerVitals.PlayerDamagePreview`. 통계·내구도를 건드리지 않는 순수 식이다(보호 인챈트 계산에 난수 없음 — `CombatRules.damageProtection`).
- 호환 계층 `DamageModifiers` 가 Paper 와 같은 double 식·float 누적으로 맵을 만들고, Bukkit `EntityDamageEvent` 는 Paper API 와 같은 코드다(생성자 4개·originals·`setDamage(double)` 조정).
- 되돌림: BASE 는 전처럼 `f.setDamage`. **BASE 아닌 단계를 처리기가 직접 다른 값으로 바꿨을 때만**(`furnaceModifierOverride`) 8칸을 `EntityDamageEvent.setModifierOverride` 로 넘기고,
  서버는 그 피해를 Paper 규칙(위 actuallyHurt)으로 끝낸다(`LivingEntity.hurtByModifiers`/`actuallyHurtModified`, `PlayerVitals.actuallyHurtModified`).
  그 밖에는 바닐라 계산 그대로 — 아무도 안 바꾸면 결과가 바닐라와 비트 단위로 같다(Furnace 불변식).
- `setDamage(double)` 만 쓴 경우는 직접 바꾼 것으로 세지 않는다 → 서버는 새 BASE 로 바닐라 float 계산. Paper 의 (float)double 합과 끝자리(≈1e-7)가 다를 수 있다.

## 함께 고친 것
- 플레이어 쿨다운 갈래: 이벤트 값이 "차이"였고 lastHurt 가 이벤트 전 값이었다 — Paper 133 바이트코드는 둘 다 아니다(BASE = 받은 값 전부, lastHurt = 이벤트 뒤 처리 값).
  바닐라 순서대로 방패·투구를 전체 값에 적용하고 `처리 뒤 값 ≤ lastHurt` 면 끝, 아니면 차이만 체력에. `PlayerDamageEventOrderTest` 기대값을 바꿨다.
- 몹: 무적 창 안이고 받은 값 ≤ lastHurt 면 이벤트를 내지 않는다(Paper). 얼음 5배 몹만 처리 뒤 값이 커질 수 있어 그때는 낸다(바닐라 결과 유지).
- Bukkit `DamageCause` 순서를 Paper 와 같게(KILL·WORLD_BORDER 가 맨 앞). `EntityDamageByBlockEvent` 클래스 추가(아직 서버가 만들지 않음).

## 함정
- `DamageModifier` ordinal = `DamagePreview` 칸 번호(시험 `modifierEnumOrderMatchesTheServerSlots`).
- 이벤트 다리는 Bukkit 이벤트 객체를 우선순위마다 다시 쓴다 — 되돌림 람다가 매번 override 를 다시 적는다. Furnace 처리기가 뒤에서 피해만 바꾸면 BASE 칸은 그 값으로 바꾼다.
- 단계를 직접 바꾼 피해에는 Furnace `EntityDamageCalculateEvent` 를 부르지 않는다(단계 값이 이미 결과).
