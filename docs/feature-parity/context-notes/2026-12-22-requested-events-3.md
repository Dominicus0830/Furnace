# 2026-12-22 요청 이벤트 뒷정리

- "승객이 타면 텔레포트 이벤트가 안 옴"(Paper #10519): Paper 는 승객이 있으면 조용히 거절한다. Furnace 도 개체는 같았다. Furnace API 전용 EntityTeleportBlockedEvent 를 더했다(승객을 내리거나 setRetainPassengers). Bukkit 쪽 동작은 그대로.
- 원래 글의 상황(플레이어에게 태운 승객)은 Furnace 에서 생기지 않는다: 플레이어는 탈것이 될 수 없다(Player 에 승객 목록이 없다). Paper 는 플러그인이 플레이어에게 태울 수 있으므로 남은 틈이다.
- 2차 이벤트 중 Paper 1.21.1 에 같은 뜻의 클래스는 EntityPlaceEvent(이번에 연결)와 CauldronLevelChangeEvent(씻기 사유, PR 1287 몫)뿐이다. SpawnReason.BUCKET 은 Paper 1.21.1 에 없다(javadoc 확인).
