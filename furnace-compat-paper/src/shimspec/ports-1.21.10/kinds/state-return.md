# 반환 kind=BlockState — 서버는 상태 번호, 호환 쪽이 shim 상태로

2026-12-05, 영역 5·6 스레드. 인자 STATE(상태 번호)의 반대쪽.

- 서버 메서드는 **상태 번호(int)** 를 돌려준다. 생성한 호환 스텁은 `Block.stateById(번호)` 로 shim `BlockState` 를 만들어 돌려준다(바닐라 `Block.stateById` 와 같은 객체 규칙).
- 모든 검사(pure·pos·any·…)와 받는 쪽 kind 에서 쓸 수 있다(반환만 바뀐다). 서버 메서드가 상태 번호를 내지 않으면(다른 kind) 거절된다.
- 줄 예: `class …DebugLevelSource = world.gen.DebugWorldSource kind=value` / `static getBlockStateFor(II)Lnet/minecraft/world/level/block/state/BlockState; -> vanillaStateFor check=pure`.
- 시험: `PortSpecStateReturnTest`(생성물 모양), `PortBridgeLevelgenTest`(바닐라 식 기준과 같은 상태 번호).
