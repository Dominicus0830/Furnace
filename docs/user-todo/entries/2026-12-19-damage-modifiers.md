# 피해 이벤트 단계 값(DamageModifier) — Paper 와 다른 점 (2026-12-19)

이제 Bukkit 플러그인이 피해 이벤트에서 `getFinalDamage()`·`getDamage(ARMOR)` 같은 단계별 값을 Paper 와 같은 값으로 읽고,
`setDamage(ARMOR, 0)`(방어력 무시) 같은 변경이 실제 피해에 들어간다. 자세한 기록: `docs/feature-parity/context-notes/2026-12-19-damage-modifiers.md`.

## Paper 와 다른 점 → 없앰 (2026-12-19 둘째 묶음, 코디네이터 확정(도미니코 위임): "알려진 차이는 남기지 않는다")
처음 묶음에 적었던 5가지는 둘째 묶음에서 모두 Paper 와 같게 바꿨다 — 이제 플러그인이 없어도 생물 피해가 Paper 1.21.1 흐름 그대로다.
자세한 기록: `docs/feature-parity/context-notes/2026-12-19-damage-paper-flow.md`.

### 그 때문에 바닐라와 달라진 것 (Paper 와 같음, 결정 필요 없음 — 알고만 있으면 됨)
- 방어구가 이번 피해로 깨지는 한 방은 깨지기 전 방어력으로 줄여 준다. 투구는 최종 피해로 닳는다.
- 늑대 갑옷이 피해를 받으면 늑대는 밀려나지 않고 소리도 안 난다.
- 플러그인이 몹에게 방패를 들게 하면, 막아도 피해가 다 들어간다(Paper 동작, 바닐라 몹은 방패를 쓰지 않음).

### 도미니코 결정 (2026-12-19): 무적 시간 중 몹 체력 회복 버그는 설정으로, 기본 꺼짐
- **무엇**: Paper 1.21.1 은 맞은 직후 0.5초 안에 더 센 공격을 또 맞으면 (방어 뒤 최종 피해 - 앞 피해)를 빼는데, 방어가 센 몹은 이 값이 음수라 체력이 오히려 찬다.
  예: 방어 20 좀비가 5 를 맞고 곧바로 7 을 맞으면, 방어 뒤 7 은 약 2.7 이라 2.7 - 5 = -2.3 → 체력 +2.3.
- **결정**: 설정 `damage.invulnerable-window-heal` 로 켜고 끌 수 있게, **기본 false(꺼짐) = 0 으로 잘라 체력이 늘지 않음**(바닐라처럼). true 면 Paper 버그 그대로이고 시작 때 경고에 나온다.

### 셋째 묶음에서 맞춘 것 (Paper 와 같음)
- 블록 피해는 Bukkit `EntityDamageByBlockEvent` 로 나간다(선인장·달콤한 열매 덤불·마그마·모닥불·석순 낙하·전달체·용암 칸; 침대·리스폰 정박기 폭발은 터지기 전 블록 상태). 공허·용암·블록 폭발은 블록이 없어도 ByBlock.
- 피해 원인(DamageCause)을 Paper 갈래 그대로: 독 POISON, 휩쓸기 SWEEP_ATTACK, 치명타 isCritical, 번개·주인 없는 위더 해골·소환사 송곳니·엔더 진주 낙하의 피해 준 엔티티, 발사체의 직접 엔티티.
- 공격 쿨다운: 공격하면 초기화되던 것을 Paper 처럼 "플레이어가 원인인 피해가 들어갈 때(PlayerAttackEntityCooldownResetEvent, 취소 가능)"와 "팔 휘두르기 패킷"에서 초기화.

### 넷째 묶음에서 맞춘 것 (Paper·바닐라와 같음)
- 생물이 아닌 엔티티 피해에도 EntityDamageEvent(단계는 BASE 하나): 떨어진 아이템·끝 수정·셜커 탄환·액자(아이템 빼기)·갑옷 거치대·상호작용 엔티티·튕겨 낸 투사체.
  보이지 않는 갑옷 거치대는 Paper 처럼 "처음부터 취소된" 이벤트라 플러그인이 취소를 풀면 부서진다.
- Bukkit DamageSource.getDamageLocation: 침대·리스폰 정박기 폭발 중심, `/damage … at <위치>`.
- 불붙음 이벤트 EntityCombustEvent·ByBlockEvent·ByEntityEvent(불 블록·용암·번개·좀비·불붙은 화살·작은 불덩이·화염 마법 부여·화염 활·햇빛 등).
  Paper 처럼 날아가는 화염구는 매 틱 EntityCombustEvent 가 나간다.
- 바닐라와 달랐던 것: 엔더 진주는 플레이어가 아닌 주인에게 피해·엔더마이트를 주지 않는다(순간이동·소리만), 자고 있으면 순간이동하지 않는다,
  소환사 송곳니·몹 피해의 넉백 방향은 송곳니 위치, 화염구 불 시간 1초(20틱), 창조 모드 플레이어가 쏜 화살은 갑옷 거치대를 아이템 없이 부순다.

### 아직 Paper 와 다른 것 (다른 이벤트 묶음 — 피해 계산과는 별개)
- 탈것 피해·파괴(VehicleDamageEvent·VehicleDestroyEvent), 걸린 엔티티 부수기(HangingBreakByEntityEvent), 액자 아이템 빼기(PlayerItemFrameChangeEvent),
  블록 안 엔티티(EntityInsideBlockEvent), 공격 직전(PrePlayerAttackEntityEvent), 갑옷 거치대가 부서질 때 EntityDeathEvent 는 Furnace 에 아직 없다.
- 엔더 진주로 다른 차원의 주인을 데려오는 것(isAllowedToTeleportOwner 의 다른 차원 갈래)은 아직 없다.
