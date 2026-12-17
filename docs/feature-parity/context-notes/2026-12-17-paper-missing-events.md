# 빠진 이벤트 클래스 채우기 (2026-12-17, Paper·Craft 도우미 2차)

- Paper API 소스 jar(paper-api-1.21.1-R0.1-20250328.161643-128-sources.jar)에서 복사: `org.bukkit.event.hanging.{HangingEvent,HangingBreakEvent,HangingBreakByEntityEvent,HangingPlaceEvent}`, `io.papermc.paper.entity.TeleportFlag`, `PlayerPortalEvent`.
- `PlayerTeleportEvent` 를 Paper 것으로 교체(흐름 방향을 모르는 손 사본에는 `willDismountPlayer`·`getRelativeTeleportationFlags`·플래그 생성자가 없었다). 원인 열거형 값과 기존 생성자는 같아 Furnace 쪽 호출은 그대로다.
- 아직 못 넣은 것: `ServerExceptionEvent`(io.papermc.paper.exception.* 선행 형식 필요).
