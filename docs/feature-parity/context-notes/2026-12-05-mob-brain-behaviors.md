# 몹 뇌 2차: 플러그인이 넣은 행동을 서버 뇌가 돌린다 (2026-12-05)

- 바닐라 `Brain#addActivity*` 로 플러그인이 넣은 행동(`BehaviorControl` 직접 구현이든 바닐라 `Behavior` 하위 클래스든)은 서버 뇌의
  같은 우선순위 자리에 `ForeignBehaviorAdapter`(서버 `ChunkInternalsImpl` 중첩 클래스)로 들어가 바닐라 순서대로 매 틱 돈다. Paper 와 같다.
- 행동이 예외를 던지면 콘솔에 `plugin.nms-brain-behavior-threw` 를 남기고 그 행동만 뇌에서 뺀다(서버 틱은 계속).
- 일정(`getSchedule`/`setSchedule`): 바닐라 상수 4개는 서버 상수로, 손 일정은 0~23999 틱을 훑어 바뀌는 자리만 옮긴다.
- 함정: Paper `Behavior`·`Sensor` 생성자는 `MinecraftTimings`·`ObfHelper` 를 부른다 → 손 클래스(타이밍 끔 = Paper 기본, 매핑 없음 = MappingEnvironment)로 채워야 몸통이 복사된다.
- 함정: 손 클래스 하나가 다른 정적 조각을 풀면 기본값 레지스트리(`sensor_type`)의 구멍이 드러난다. 구멍 번호는 `byId` 가 기본값을 돌려 `RegistryOracleTest` 가 DIFFERS 로 잡는다
  (이번엔 #10 armadillo_scare_detected ← `Armadillo#isScaredBy` ← `LivingEntity#getLastHurtByMob` → 손 메서드 + 서버 엔티티 참조 필드 읽기(UUID)로 풀었다).
- 남은 틈: 서버 내부 값 기억(PATH = 서버 길, HURT_BY = 서버 피해, RAM_TARGET)은 아직 바닐라 값으로 못 바꿔 `getMemories`·`copyWithoutBehaviors` 가 그 기억이 있을 때 UnsupportedNmsCall.
  PATH 는 몹 길찾기(navigation) 잇기에서, HURT_BY 는 DamageSource 잇기에서 푼다.
