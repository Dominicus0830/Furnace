# 레드스톤 방향(Orientation)과 엔티티 줄의 제 레벨

2026-12-25, 1.21.3 compat-nms 스레드. 1.21.2 에서 서명이 바뀐 메서드용.

- `Orientation` 인자: 번호 + 1 로 건넌다(null 은 0). 서버는 `PortKinds.orientation` 이 `block.Orientation` 으로 되살린다. 반환은 아직 없다.
- `check=entity` 줄의 `ServerLevel` 인자(하나만): 호환 쪽이 그 엔티티의 레벨인지 확인하고(`Peers.ownLevel`, 다른 월드면 `UnsupportedNmsCall`) 서버로 넘기지 않는다. 서버 메서드는 레벨 칸 없이 제 레벨을 쓴다.
- 줄 예: `RedStoneWireBlock#neighborChanged`, `ZombifiedPiglin#isPreventingPlayerRest`. 시험: `PortSpecOrientationTest`.
