# 2026-12-06 몹 공격 대상 까닭(Paper TargetReason)·Bukkit 다리

Paper 1.21.1 바이트코드에서 `Mob.setTarget(LivingEntity, TargetReason, boolean)` 호출 자리(37곳)를 뽑아 맞췄다.

- 서버 `Mob.setTarget(t, reason, fireEvent)`: 같은 대상이면 false(Paper — 엔더맨 부수 효과도 건너뜀). 까닭 UNKNOWN 으로 대상을 잃으면
  이벤트 까닭은 FORGOT_TARGET(살아 있음)·TARGET_DIED. 처리기가 바꾼 대상은 같은 레벨에서 UUID 로 찾는다(없으면 처음 대상).
- 한 인자 `setTarget(t)` = UNKNOWN·이벤트. 까닭을 주는 Paper 자리는 세 인자 꼴을 바로 불러 크리퍼·여우의 한 인자 재정의를 건너뛴다(Paper 와 같은 차이:
  크리퍼가 염소에게 맞으면 염소를 노린다, 여우의 TargetGoal.stop 은 setDefending(false) 를 안 부른다).
- 까닭: TargetGoal 유지=CLOSEST_ENTITY·멈춤=FORGOT_TARGET, NearestAttackable=플레이어면 CLOSEST_PLAYER, HurtBy=TARGET_ATTACKED_ENTITY·동료
  TARGET_ATTACKED_NEARBY_ENTITY(벌·판다 alertOther 는 TARGET_ATTACKED_ENTITY), 주인 목표 둘, 마을 방어, 골렘 충돌 COLLISION, 좀비 지원군,
  약탈자 HoldGround FOLLOW_LEADER, 벡스·상인 라마, 팬텀 CLOSEST_PLAYER, 벌집 CLOSEST_PLAYER, 늑대 앉히기 FORGOT_TARGET, 중립 몹 stopBeingAngry FORGOT_TARGET.
  NeutralMob 저장값 되살리기는 이벤트 없이(Paper tickInitialPersistentAnger 는 fireEvent=false — Paper 는 다음 틱에 되살리지만 Furnace 는 읽을 때, 시점 차이 남음).
- Bukkit: Furnace EntityTargetEvent → EntityTargetLivingEntityEvent(까닭 이름 그대로, 바꾼 대상·취소 되돌림). `Mob#setTarget` 은 Paper 처럼
  이벤트 없이(`setTarget(t, null, false)`), `getTarget` 은 몹을 가진 스레드에서만. Furnace `MobAi#setTarget` 은 까닭 CUSTOM.
- 남은 것: 브레인 행동(StartAttacking·StopAttackingIfTargetInvalid TARGET_INVALID·BabyFollowAdult·GoToWantedItem·PrepareRamNearestTarget·TemptingSensor)·
  TemptGoal TEMPT·경험치 구슬·위더는 Paper 가 기억 바꾸기 전에 callEntityTargetLivingEvent 를 내지만 Furnace 는 아직 없다. Bukkit Mob 의 나머지
  (setAware·getPathfinder·lookAt·isAggressive·isLeftHanded 등)도 다음 차례.
