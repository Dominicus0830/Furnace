# 피해 원인·블록 피해 이벤트·공격 쿨다운 Paper 맞춤 (2026-12-19)

Paper 1.21.1 빌드 133 `CraftEventFactory.handleEntityDamageEvent` 갈래를 그대로 옮겼다(동작 비교용으로만 읽음).

## 구조
- 서버 `entity/damage/DamageContext`: 부르는 자리가 `DamageContext.run(Extras, () -> hurt(...))` 로 감싸면, 피해 이벤트를 만들 때
  `take()` 로 블록 위치·블록 상태 스냅샷·customEventDamager·직접 엔티티·표시(휩쓸기·치명타·독·녹음)를 붙인다.
  이벤트 처리기 안에서 생긴 피해는 `run(null, …)` 로 넘겨 물려받지 않는다. 석순 낙하는 탄 엔티티에도 같은 원본이 가므로 `sharedBlock`(take 해도 남음).
- API `EntityDamageEvent.withSource(...)` 와 표시 상수, 호환 `Mappings.damageEvent` 가 Paper 갈래 그대로 ByBlock/ByEntity/기본 이벤트와 DamageCause 를 고른다.

## 함정
- 갈래 순서: `on_fire` 가 녹음 표시보다 먼저라 눈골렘 녹음은 Paper 에서도 **FIRE_TICK**(MELTING 아님).
- directBlock 이 있는데 모르는 피해 종류면 Paper 는 IllegalStateException — Furnace 는 블록을 붙이는 자리를 Paper 와 같은 곳으로만 한정했다.
- 모닥불의 몹 피해 종류는 `campfire`(in_fire 아님). 전달체는 피해가 들어간 뒤에만, 피해 다음에 소리를 낸다.
- 용암 칸은 `lastLavaContact`(유체 훑기에서 top >= minY 인 마지막 용암 칸), 용암 밖이면 baseTick 에서 null.
- 공격 쿨다운: Paper Player.attack 은 초기화하지 않는다. `actuallyHurt` 에서 원인이 플레이어면 PlayerAttackEntityCooldownResetEvent(취소 가능)로, 그리고 팔 휘두르기 패킷(ServerPlayer.swing)에서 초기화. 그래서 나약함으로 피해가 0 이하라 빗나간 공격은 휘두르기 패킷이 쿨다운을 되돌린다.
- 휩쓸기: Paper 는 hurt 먼저, 들어갔을 때만 넉백·공격 뒤 효과.
- 무적 창 회복(Paper 버그)은 설정 `damage.invulnerable-window-heal`(기본 false, 0 으로 자름).

## 남은 차이
user-todo `2026-12-19-damage-modifiers.md` 의 "아직 Paper 와 다른 것" 절.
