# value:v2 서버 클래스 추가 — DimensionType (짝 열쇠 = 월드)

2026-12-05, 영역 5·6 스레드. 설계 4.2 V2(월드 경계)와 같은 틀에 서버 클래스 하나를 더했다.

- 손 shim `net.minecraft.world.level.dimension.DimensionType`(호환 main) 이 `PortPeer` 를 구현하고 열쇠로 자기 월드를 낸다. 서버 `PortKinds.value` 가 그 월드의 `dimensionType()` 레코드를 찾는다(`PortSpec.VALUE_SERVER` 에 `world.DimensionType` 추가).
- 서버 레코드는 불변이라 읽기는 어느 스레드에서든 안전 — 부르는 메서드는 `@PortAnyThread`(레코드 접근자는 명시 선언).
- 손 shim 멤버가 생성 스텁(`LevelChunkStoragePorts.DimensionType$…(this)`)을 부른다(월드 경계 shim 과 같은 꼴). `getTeleportationScale`(값 인자 둘)·`fixedTime`(OptionalLong 반환)·`infiniburn`(TagKey)·`monsterSettings` 같은 값 인자·반환은 다음 틀.
- 시험: `PortBridgeLevelReadsTest#dimensionTypeReadsMatchTheServerRecordFromAnyThread`.
