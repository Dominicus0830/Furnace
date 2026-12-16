# LivingEntity 쓰는 아이템·몸 방향 (2026-12-16, 코디네이터 위임 범위)

Paper 와 다르게 남은 것(플레이어만). 몹은 서버 상태를 그대로 보여 준다.

- `getBodyYaw`/`setBodyYaw`: 서버 플레이어는 몸 방향(yBodyRot)을 따로 두지 않아 UnsupportedOperationException. 안 하면: 플레이어에 쓰는 플러그인이 예외를 본다. 추천: 플레이어 몸 방향 추적을 넣을 때 같이.
- `setRiptiding`·`completeUsingActiveItem`: 플레이어는 급류·먹기 끝내기가 별도 틱 상태기계(autoSpinAttackTicks, Consuming)라 아직 안 열었다(예외).
- `getNoActionTicks`: 서버 플레이어는 값을 세지 않고 플러그인이 쓴 값만 보관한다(바닐라가 플레이어에서 어떻게 세는지 확인 못 함 — 가정).
