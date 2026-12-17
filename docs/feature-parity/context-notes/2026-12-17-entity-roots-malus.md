# 2026-12-17 엔티티·몹 shim 뿌리 — Mob 길 종류 비용

- `Mob.pathfindingMalus` 는 Paper 에서 private 맵이고 읽고 쓰는 곳이 `getPathfindingMalus`·`setPathfindingMalus` 둘뿐이다(javap 확인). 그래서 필드 리다이렉트 대신 호환 `Mob` 손 조각의 두 접근자를 서버 몹의 표(`EntityEdit.OnMalus`)에 잇는다. 바닐라와 Paper 몸통이 같고, 탈것이 비용을 물려주는 경우(스트라이더)는 서버 `Mob.getPathfindingMalus` 가 이미 처리한다.
- 월드 밖 몹은 길찾기·제어와 같이 `UnsupportedNmsCall`(서버 표가 월드에서만 돈다).
- 시험: 전체 껍데기 시험 `MobControlShimTest`(PathType 상수는 껍데기에만 있다).
