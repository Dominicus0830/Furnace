# Paper 이벤트 발사 다리 1차 — PaperServerListPingEvent (2026-12-18)

- Furnace `ServerListPingEvent` 에 접속 주소(hostname/hostPort)·클라이언트 프로토콜·version name/protocol·sample·취소를 추가했다.
  서버는 sample 을 먼저 만들고(난수 순서 그대로) 이벤트가 고칠 수 있게 한다. 취소하면 응답 없이 연결을 닫는다(Paper 와 같음).
- 호환 다리는 Bukkit `ServerListPingEvent` 처리기를 `PaperServerListPingEvent` 로 부른다(같은 HandlerList).
- 아직 안 한 것: 서버 아이콘(favicon) 바꾸기 — `getServerIcon/setServerIcon` 은 받지만 응답에 반영하지 않는다. 클라이언트 포트(StatusClient 주소 포트는 0).
- PlayerHandshakeEvent 는 서버가 이미 부른다(ConnectionHandler). 호환 다리(Paper `PlayerHandshakeEvent`)와 PlayerSpawnLocationEvent 는 다음 PR.
