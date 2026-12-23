# 레드스톤 계산과 플러그인이 만든 블록 상태 (2026-12-23)

- 레드스톤 선·횃불의 Paper private 계산 4개는 손 shim 의 `shouldSignal` 표시를 서버가 읽게 만들 필요가 없었다. 서버 메서드를 public 으로 열고 `#지문(서술자)` 이식 줄로 통째로 잇는다. 서버 계산은 스레드별 표시를 이미 쓰므로 틱 비용이 늘지 않는다.
- `RedStoneWireBlock.calculateCurrentChanges` 는 Paper 의 Eigencraft 계산기 전용이라(Furnace 에 없음) 잇지 않았다. `useWithoutItem` 은 생성기가 `Player`·`BlockHitResult` 인자를 옮기지 못한다.
- `new BlockState(block, values, codec)` 는 같은 속성값의 서버 상태 번호를 가진다(`Block.furnaceStateIdOf`). 읽기는 그대로 되고, 객체는 Paper 처럼 표준 상태와 같은 객체가 아니다.
