# 생물 피해를 늘 Paper 1.21.1 흐름으로 (2026-12-19)

앞 묶음(`2026-12-19-damage-modifiers.md`, PR 1154)은 플러그인이 단계 값을 직접 바꿀 때만 Paper 규칙으로 끝냈다. 이 묶음은 **플러그인이 없어도** 생물 피해를
Paper 빌드 133 의 `LivingEntity.hurt`/`actuallyHurt(source, f, event)` 와 같은 흐름으로 끝낸다(호환 면 = Paper 원칙, 코디네이터 지시 "알려진 차이는 남기지 않는다").

## 흐름 (몹 `LivingEntity.hurtByInner`, 플레이어 `PlayerVitals.hurt`)
1. 방패 여부(`flag`)는 이벤트 앞 받은 값으로. 무적 창 검사(`받은 값 ≤ lastHurt` 면 끝)도 이벤트 앞.
2. 단계 값 8칸을 `DamagePreview.initial`(Paper 누적: 단계마다 float 로 잘라 float 로 더함)로 정한다. 구독자가 있으면 이벤트에 그 배열을 그대로 붙인다
   (`GameEvents.entityDamage(…, preview, m)` — 처리기가 바꾼 값이 같은 배열에 남는다). Furnace `EntityDamageEvent.setDamage` 는 Paper `setDamage(double)` 처럼 단계를 옮긴다(`DamagePreview.rebase`).
3. Furnace `EntityDamageCalculateEvent`: base = 방어력 앞 값. 규칙(`ServerDamagePreview.rules`)의 기본값은 지금 단계 값 — 처리기가 아무것도 안 바꾸면 단계 값 그대로, 바꾸면 단계마다 줄인 양을 단계 값으로.
4. 체력에서는 `(float) 합`(창 안이면 `합 - lastHurt`), lastHurt = BASE+BLOCKING+FREEZING+HARD_HAT. actuallyHurt 가 false(늑대 갑옷)면 hurt 도 false.

## 바닐라와 달라진 것 (전부 Paper 동작)
- 방어구가 이번 피해로 깨져도 경감은 깨지기 전 방어로. 투구 내구도는 최종 피해로, 방어구 내구도는 BASE+BLOCKING+HARD_HAT 로(`A11MediumLowTest`·`TotemAndProtectionTest` 기대값 바꿈).
- 무적 창 안에서 `합 - lastHurt` 가 음수면 몹은 체력이 찬다(방어가 센 몹이 더 센 공격을 연달아 맞을 때). 플레이어는 0 이하면 체력 그대로.
- 몹이 방패로 막으면(플러그인이 들게 할 때만) BLOCKING 단계가 없어 피해가 BASE 그대로 들어가고, 방패 내구도·밀치기(0.5)가 없다. 반환은 false(막음).
- 몹 흡수 체력: 피해 0 이어도 전투 기록·`ENTITY_DAMAGE`, 흡수 체력은 `setAbsorptionAmount`(최대 흡수까지).
- 늑대 갑옷: 갑옷이 최종 피해 올림만큼 닳고 hurt 는 false(밀림·소리·무적 시간 없음). 낙타는 피해가 들어간 **뒤** 일어선다, 아르마딜로도 뒤.
- 플레이어: 피해 0 도 이벤트까지 간다(평화로움 난이도 배율 피해만 앞에서 끝). 어깨 앵무새는 맞았을 때(true)만 내려놓는다. 자는 플레이어는 창 검사 앞에서 깬다.
- 발전 과제 `entity_hurt_player`·`player_hurt_entity` 는 (lastHurt 값, lastHurt 값, 막음). 방패로 다 막은 플레이어는 actuallyHurt 안에서 (BASE, f, true) 로 한 번 더. 막은 통계는 BASE×10.
- 효과 `onMobHurt`·마지막 피해 기록은 막지 않았을 때만(바닐라는 "막지 않았거나 피해 > 0").
- 마녀: 자기가 일으킨 피해(제 물약, `source.getEntity() == this`)는 0(바닐라에도 있는 규칙 — Furnace 에 빠져 있었다).

## 함정
- `DamagePreview` 기본 메서드 `stage`/`included`/`initial`/`rebase` 가 서버·호환 계층의 유일한 식이다(호환 `DamageModifiers` 는 `stage` 를 Guava Function 으로 감쌀 뿐).
- 몹이 막으면 BLOCKING 식은 계산해 다음 단계로 넘기지만(뒤 단계가 0 에서 계산) 맵·배열에는 0 — `initial` 이 그렇게 한다.
- 계산 이벤트가 `setApplied(ARMOR, true)` 로 우회 피해에 방어를 강제하면 우회 태그를 보지 않는 식(`armorFormula`·`enchantmentFormula`)을 쓴다.
- Bukkit `getDamage(ARMOR)` 같은 0 값은 `-0.0` 일 수 있다(Paper 식 `-(0 - 0)`) — 시험은 delta 를 준다.

## 남은 Paper 차이 (다음 묶음)
- `EntityDamageByBlockEvent` 발사(선인장·열매 덤불·마그마·모닥불·종유석·전달체·용암 칸·침대/정박기 폭발, 공허·용암·블록 폭발은 블록 없이도 이 하위 이벤트).
- Bukkit `DamageCause` 를 Paper `handleEntityDamageEvent` 갈래 그대로(독 → POISON, 눈사람 녹음 → MELTING, 휩쓸기 → ENTITY_SWEEP_ATTACK, 치명타 `isCritical`).
- 공격 쿨다운 초기화: Paper 는 `Player.attack` 이 아니라 `actuallyHurt`(원인이 플레이어인 모든 피해, `PlayerAttackEntityCooldownResetEvent`)에서 한다.
