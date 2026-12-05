# 2026-12-05 영역5 이식 줄: 날씨·블록 이벤트 3줄, block 인자 검사 정정

- `Level#isRaining`·`isThundering`(check=any), `Level#blockEvent(BlockPos,Block,II)`(check=pos) 를 `5-level-chunk-storage.ports` 에 더했다.
  - 날씨: 서버 `World.isRaining/isThundering` 은 월드 서비스(`ServerCore`)가 하늘빛·천장 조건을 걸고 날씨 시계(`WorldClock`, 스스로 잠금)의 lerp(1.0) 값을 0.2·0.9 와 견주는 식. 바닐라 1.21.1 `Level.isRaining/isThundering` 식을 소스 기억으로 견줬고 **javap 대조는 이 컨테이너에 Paper jar 가 없어 못 했다(가정 — 러너 대조 대상)**.
  - 블록 이벤트: 바닐라 `ServerLevel.blockEvent` 는 레코드를 순서 있는 집합에 넣고 서버 `ChunkLevel.blockEvent` 도 `LinkedHashSet` — 같은 이벤트 중복 없음(시험이 패킷 1개로 확인).
- 정정: `PortKinds.block` 의 assert 가 "기본 상태" 로 견줬는데 껍데기 `Block.furnaceBaseStateId` 는 **첫 상태** 라서 상태가 여럿이고 기본 상태가 첫 상태가 아닌 블록(음표 블록 등)이 AssertionError. 첫 상태(`Blocks.firstState`)로 견주게 고침(단언만 바뀜).
- 못 이은 것(받는 쪽·인자 kind 없음): `Level#getEntities`·`explode`·`playSound`·`setBlockEntity`, `LevelAccessor#scheduleTick(Fluid…)`, 길찾기 계열, BaseSpawner, 청크 저장(RegionFile 등)은 서버가 서식이 다른 형식을 받거나 다른 kind 가 필요하다.
