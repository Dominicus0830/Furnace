# 플레이어 텔레포트 Paper 맞춤 (2026-12-20)

근거: Paper 1.21.1 빌드 133 `CraftPlayer#teleport(Location, TeleportCause, TeleportFlag...)` 와 `ServerGamePacketListenerImpl#internalTeleport(x,y,z,yaw,pitch,Set<RelativeMovement>)` 바이트코드.

- 이벤트 통과 뒤 `event.getTo()` 로 간다(처리기가 `setTo` 로 바꾼 자리). 도착 월드가 바뀌면 같은 월드 ↔ 다른 월드 가지도 따라 바뀐다. `setTo(null)` 은 EntityTeleportEvent 와 같이 취소로 친다(Paper 는 NPE).
- 상대 축 집합은 요청한 그대로(이벤트가 바꾸지 않음). 수락 위치 = 상대 축은 (깬·내린 뒤) 지금 값 + 변위, 클라이언트 패킷 = 요청한 값 그대로 + 그 축의 상대 깃발(X=1 Y=2 Z=4 Y_ROT=8 X_ROT=16).
- 호환 계층: `PlayerTeleportEvent#setTo` 만 열었다(PlayerMoveEvent#setTo 는 여전히 UnsupportedFeature, 엔드 관문 이벤트도).
- 서버: `GameEvents.playerTeleportTarget`, `Player.relativeCorrectTo`, 연결 쪽 11칸 텔레포트 요청.
