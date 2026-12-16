# 영역 3 tick 카드 8장 대조 (2026-12-05)

바닐라·Paper 1.21.1 바이트코드와 서버 몸통을 한 줄씩 견줬다.
- **고친 것**: 라디안→도 상수. 바닐라는 `atan2(..) * 57.2957763671875`(float 상수) 인데 서버는 `* 180.0F / (float) Math.PI`(double 나눗셈)라 float 로 줄일 때 드물게 한 비트 다를 수 있었다. LookControl(getXRotD·getYRotD)·MoveControl·FlyingMoveControl·SmoothSwimmingMoveControl·DrownedMoveControl·ShulkerLookControl 의 같은 식을 바닐라 상수로 맞춤. VexMoveControl 은 바닐라도 float `57.295776F` 곱이라 그대로.
- `Mob.navigationIsInProgress()` 가 자기 `navigation` 필드를 봐서, 몹 탈것을 조종 중이면 바닐라(`getNavigation().isDone()`, 탈것의 내비게이션)와 달랐다 → `getNavigation().isInProgress()`.
- SmoothSwimmingMoveControl 물속 중력: 바닐라 `getDeltaMovement().add(0, 0.005, 0)` 라 x·z 에 +0.0 이 더해진다(-0.0 → +0.0) → 같게 `+ 0.0`.
- **같음 확인(고칠 것 없음)**: LookControl.tick/clampHeadRotationToBody(필드 접근은 setYHeadRot 이름 차이), SmoothSwimmingLookControl.tick, SmoothSwimmingMoveControl.tick 나머지·getTurningSpeedFactor, PathNavigation.tick/FlyingPathNavigation.tick(차이는 클라이언트용 DebugPackets 뿐 — 서버에 그 패킷 없음, 바닐라도 디버그 관전자용).
- 2026-12-16: PR 744 에서 이 고침만 옮겨 넣음(묶인 껍데기 부분은 PR 922 의 보기로 대체). Paper javap 로 상수 6곳 다시 확인, 금 파일 9개 bless.
