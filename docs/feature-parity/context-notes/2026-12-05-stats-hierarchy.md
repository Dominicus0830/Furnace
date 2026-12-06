# 통계 계층 shim (2026-12-05)

- `net.minecraft.stats.Stat` 은 패킷 빈 채움에서 명세 class 줄로 옮긴 생성 클래스라 Paper 필드(type·value·formatter)가 없었다 →
  StatType 생성자·Stats 정적 값(맞춤 통계 70여 개)·ObjectiveCriteria.getStat 등이 "shim 에 없는 필드"로 막혔다.
- 손 조각 `src/shims/java/net/minecraft/stats/Stat.java` 에 바닐라 몸통 그대로(12-05 완화): 필드·생성자(이름 = 종류.이름:값.이름 → ObjectiveCriteria(String) 가
  기준 캐시에 넣음)·접근자·format·equals/hashCode(이름)·toString. STAT_TYPE 은 손 내장 레지스트리 표에 없어 `RegistryAccess.SERVER` 로 이름으로 꺼낸다
  (NmsRegistryAccess 의 내장 레지스트리 대체 조회).
- `ref StatType`(getRegistry·iterator — Iterable 의 추상 메서드도 적어야 컴파일), `ref StatFormatter`(format).
- 결과: 복사 메서드 18,108 → 18,163, 정적 값 5,847 → 5,936. 정답기 `BlockStateOracleTest` 에 Stats 공개 정적 필드 84개(맞춤 통계 이름·값·format·같음,
  통계 종류 레지스트리) 바닐라와 같음.
- 남은 것: 점수판 `ObjectiveCriteria.byName("minecraft.custom:…")` 은 아직 이름만 같은 기준을 만든다(바닐라는 Stat) — 점수판 스레드 몫.
  플레이어 통계(ServerPlayer.stats·awardStat)는 서버 통계 연결이 필요.
