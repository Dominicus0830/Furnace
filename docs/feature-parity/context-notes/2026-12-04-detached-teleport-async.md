# 월드 밖 NMS 엔티티의 teleportAsync · 다른 월드로 teleport (2026-12-04)

근거: Paper 1.21.1 패치 소스 `CraftEntity#teleport`·`teleportAsync`, `Entity#changeDimension`.

## 다른 월드로 teleport
`CraftEntity#teleport` 는 `EntityTeleportEvent`(취소·`getTo()==null` 이면 거짓) → 탈것에서 내리기 → **다른 월드면 `changeDimension` 에 맡기고 그 결과를 보지 않고 `true`**. `changeDimension` 은 맨 앞에서 `!isAlive() || !valid` 이면 `"Illegal Entity Teleport"` 경고만 남기고 `null` 을 돌려준다. 월드에 들어 있지 않은(valid 가 아닌) 엔티티는 이 경로라, **아무것도 옮겨지지 않고 teleport 는 참**이다. 호환 계층도 같게 한다(경고 기록, 위치·월드 그대로, 이벤트·내리기는 한다). 지워진 엔티티는 이 앞에서 거짓.

## teleportAsync
Paper 는 목적지 월드에서 몸(`getBoundingBoxAt`)이 닿을 칸들을 `loadChunksForMoveAsync`(생성 포함)로 읽고, 끝나면 메인 스레드에서 `teleport` 를 불러 그 결과로 future 를 끝낸다(던지면 예외로). 월드 밖 엔티티도 같은 길이라 호환 계층은 목적지 칸들을 `getChunkAtAsync(생성)` 로 읽은 뒤 `teleportDetached` 결과로 끝낸다. 위치는 부를 때 복제해 두고, 월드가 없으면 NPE·위치가 없으면 IllegalArgumentException(Paper 와 같다). 칸 읽기 실패는 예외로 끝난다.

## 남은 차이
- 우선순위(플레이어 HIGHER)·`POST_TELEPORT` 티켓(칸을 잠시 붙잡는 장치)은 하지 않는다: 월드 밖 엔티티는 월드 상태를 바꾸지 않으므로 보이는 차이가 없다.
- Paper 는 칸이 읽힌 뒤 메인 스레드에서 teleport 한다 — 호환 계층은 전역 스레드로 넘겨 주 스레드 구간(`PrimaryThread`)에서 teleport(이벤트 포함)를 부른다.
