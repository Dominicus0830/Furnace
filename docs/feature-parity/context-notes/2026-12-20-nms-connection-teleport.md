# NMS ServerGamePacketListenerImpl.teleport 가족 서버 연결 (2026-12-20)

Paper 1.21.1 빌드 133 바이트코드 기준.
- `teleport(x,y,z,yaw,pitch,Set<RelativeMovement>,cause)`: 지금 자리와 같으면(Location.equals) 이벤트 없이 internalTeleport 하고 **false**. 아니면 PlayerTeleportEvent(상대 축 그대로) 호출 → 취소거나 getTo 가 달라졌으면 그 좌표(취소면 출발 자리)로 바꾸되 **상대 축 집합은 그대로** → internalTeleport(취소여도 보냄) → `!cancelled` 반환. 다른 월드로 setTo 해도 좌표만 쓴다.
- `internalTeleport`: NaN 각도는 0(예전 shim 은 예외를 던졌다). 클라이언트엔 요청한 값+상대 깃발 그대로, 서버 위치는 상대 축을 지금 값에 더함.
- 서버: `ChunkInternals.playerCorrectNow(…, relative)`·`playerTeleportEventNow`. 이벤트 처리는 PR 1267 의 `GameEvents.playerTeleportTarget` 를 쓴다.
