# 텔레포트·이동 이벤트에서 setTo(null) — 확정 (도미니코 결정 2026-12-20)

- 결정: **취소로 처리**한다(현재 코드 그대로). 플러그인이 `PlayerTeleportEvent`·`PlayerMoveEvent`·엔드 관문 이벤트에서 `setTo(null)` 을 불러도 오류 없이 그 이동·텔레포트가 취소된 것으로 본다.
- Paper 1.21.1 과 다른 점: Paper 는 이 경우 NullPointerException 이 난다. Furnace 는 같은 실수를 한 플러그인이 실패하지 않는다. 플레이어가 아닌 엔티티 텔레포트 이벤트도 이미 같다.
- 할 일 없음(기록용).
