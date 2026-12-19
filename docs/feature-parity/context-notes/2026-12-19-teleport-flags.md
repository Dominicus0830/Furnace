# TeleportFlag 텔레포트 (2026-12-19)

- 기준: Paper 1.21.1 CraftEntity·CraftPlayer 의 `teleport(loc, cause, TeleportFlag...)` 바이트코드.
- API: `Entity.TP_*` 비트(RETAIN_VEHICLE·PASSENGERS·OPEN_INVENTORY, RELATIVE_X/Y/Z/YAW/PITCH)와 `teleport/teleportNow(to, cause, flags)`. 모르는 구현은 플래그를 무시한다.
- 월드 엔티티(EntityHandle.moveEntity): 승객을 데리고(RETAIN_PASSENGERS)·탈것에 탄 채로(RETAIN_VEHICLE) 다른 월드로는 false, 승객이 있는데 RETAIN_PASSENGERS 가 없으면 false, 같은 월드 이동은 승객이 따라온다(moveTo 가 positionRider).
- 플레이어(Player.pluginTeleport): RETAIN_VEHICLE 이면 내리지 않음, RETAIN_OPEN_INVENTORY 면 창을 닫지 않음, 상대 축은 이벤트를 부른 뒤 지금 값에 더해 절대 보정 텔레포트로 보낸다(Paper 는 상대 플래그가 붙은 패킷을 보내 클라이언트가 더한다 — 결과 위치는 같고 이동 중 지연 보정만 다르다). 이벤트의 to 는 요청한 값 그대로(Paper 도 같다), `getRelativeTeleportationFlags` 는 API 이벤트의 relativeFlags 에서 만든다. 상대 좌표는 다른 월드 가지에 쓰지 않는다.
- 플레이어는 탈 손님(passengers)을 갖지 않아(Player 는 Rider) RETAIN_PASSENGERS 검사는 월드 엔티티만 한다.
- 아직 월드에 없는 엔티티(DetachedEntityHandle)는 플래그를 무시한다.
