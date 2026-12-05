# 엔티티 이식 9차 서버 고침

- Ocelot.removeWhenFarAway: 이름이 붙었거나 묶인 오셀롯은 먼 곳에서도 사라지지 않게 했다(바닐라·Paper 바이트코드 근거, PortBridgeEntityCoreTest.batchNineLines 가 확인).
- LivingEntity.isShiftKeyDown 가짜 override(항상 false) 제거는 8차 PR 743 에 들어갔다.
