# 2026-12-22 요청 이벤트 뒷정리

- "승객이 타면 텔레포트 이벤트가 안 옴"(Paper #10519): Paper 는 승객이 있으면 조용히 거절한다. Furnace 도 개체는 같았다. Furnace API 전용 EntityTeleportBlockedEvent 를 더했다(승객을 내리거나 setRetainPassengers). Bukkit 쪽 동작은 그대로.
- 원래 글의 상황(플레이어에게 태운 승객)도 된다: 플레이어 위에 태울 수 있고(PR 1393) 플레이어 텔레포트가 거절될 때도 같은 이벤트가 불린다.
- 2차 이벤트 중 Paper 1.21.1 에 같은 뜻의 클래스는 EntityPlaceEvent(이번에 연결)와 CauldronLevelChangeEvent(씻기 사유, PR 1287 몫)뿐이다. SpawnReason.BUCKET 은 Paper 1.21.1 에 없다(javadoc 확인).
