# 2026-12-20 접속 처리기 끊기·보내기 다리 (ServerCommonPacketListenerImpl)

- `processedDisconnect`(Paper 공개 칸, 뿌리 9)는 읽기 리다이렉트 `NmsServerFields.processedDisconnect` — 서버 연결이 닫혀 퇴장 처리가 되면
  끊긴 이유(`PlayerConnection.quitReason`)가 생긴다. Paper onDisconnect 는 칸을 쓰므로 계속 막힌다(서버가 퇴장을 처리한다 — 두 번 돌면 안 된다).
- 손 조각: `disconnect(DisconnectionDetails, 원인)`(이유 글로 kick, 처리 끝났으면 무시), `disconnectAsync` 셋(틱 스레드면 바로, 아니면 전역 스케줄러에 맡기고
  바로 돌아온다 — 내보내기 이벤트는 주 스레드), `send(패킷, PacketSendListener)`(처리 끝났으면 무시).
- `Connection.send(패킷, 알림[, flush])`: 가상 채널은 그 자리에서 내보내고 onSuccess, 못 바꾸는 패킷이면 onFailure 패킷을 대신 보내고 오류는 플러그인에.
  패킷 라이브러리가 이벤트 루프를 감쌌으면 작업의 ChannelFuture 에 바닐라 doSendPacket 처럼 알림을 건다(취소된 패킷은 알림 없음).
- ref 레코드 틀은 정규 생성자만 — `DisconnectionDetails(이유)` 대신 `(이유, Optional.empty(), Optional.empty())`(바닐라 1인자 생성자와 같다).
- keep-alive(3부): 서버 `KeepAliveState`(net) 가 Paper 와 같은 값·단위(Util.getMillis 밀리초, 도전값 = 보낸 시각)를 가진다. 판정은 Paper keepConnectionAlive 식
  (15초 지나면 보냄, 기다리는 중 `paper.playerconnection.keepalive` 초(기본 30) 넘으면 TIMEOUT 내보내기, 취소되면 다음 틱)을 식이 참이 되는 시각에 한 번 보고,
  값이 바뀌면(플러그인 쓰기·답 받음) 차례 번호를 올려 다시 잡는다. 호환은 `Internals.keepAlive(Player)`·`setLatency` 로 `keepAliveTime`·`keepAlivePending`·
  `keepAliveChallenge`·`latency` 를 `port write` 리다이렉트(서버 값이 volatile 이라 아무 스레드 — 쓰기에 owner 규칙 대신 port). handleKeepAlive 몸통이 살아난다.
- 남김: `keepConnectionAlive` 는 `checkIfClosed`(closed·closedListenerTime — 플레이→구성 재구성 때 옛 처리기를 닫는 값)에 막힌다. Furnace 는 재구성이 없어
  잇을 서버 값이 없다. Paper 생성자(NPC 가짜 연결용)도 그대로.
- 시험: `VirtualChannelTest`(보내기 알림 세 경우, 비동기 내보내기·끊김 처리 상태), `ListenerKeepAliveTest`(시각 쓰기 → 보냄·답, 지연 쓰기), 서버 `ConnectionGapsTest`(값 쓰기 → 보냄·한도 넘으면 끊음).
