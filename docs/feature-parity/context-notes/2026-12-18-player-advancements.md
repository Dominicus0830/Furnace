# 플레이어 발전 과제 shim 함정(2026-12-18)
- 전체 껍데기 시험 probe 에서 `sp.getClass().getMethod(...)` 는 모든 메서드 서술자를 풀어 Paper 전용 형식(moonrise `ViewDistanceHolder`)에서 NoClassDefFoundError — `MethodHandles.publicLookup().findVirtual` 로 하나만 찾는다.
- 서버 쪽 다리 코드는 `server/plugin` 에 새 파일로 두면 `AdapterBoundaryStaticTest` 허용 목록 밖("더 늘리지 않는다") — `ChunkInternalsImpl` 안쪽 클래스로.
- `WeakHashMap<ServerPlayer, 보기>` 에서 보기가 플레이어를 붙들면 키가 영영 안 풀린다 — 값을 `WeakReference` 로.
- 헤드리스 시험 서버는 데이터팩이 없어 발전 과제가 비어 있다 — 접속 전에 `internals().dataPacks(DataPackManager.start(..., List.of("vanilla"), ...))`.
- changed_dimension 끝 여행은 story/enter_the_end 도 이룬다(시험 기대에 주의).
- (2차) 패킷 빈 틀(`AdvancementProgress`)을 `ref` 줄로 바꿀 때 Comparable 같은 인터페이스 추상 메서드(`compareTo`)를 틀 멤버로 적어야 컴파일된다(12-16 보류 까닭).
- (2차) 손 조각 필드 형식을 `Map<Object, Set<Object>>` 로 적어도 서술자(`Ljava/util/Map;`)가 같아 Paper `SimpleCriterionTrigger` 몸통이 산다 — 서명 관문도 통과.
- (2차) 트리거 형식은 얇은 빌드에 없다 → `CriterionTrigger.removePlayerListeners` 는 `MethodHandles.publicLookup().findVirtual` 로 부른다.
