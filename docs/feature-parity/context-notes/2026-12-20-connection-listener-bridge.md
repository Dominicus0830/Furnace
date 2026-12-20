# 2026-12-20 접속 처리기 끊기·보내기 다리 (ServerCommonPacketListenerImpl)

- `processedDisconnect`(Paper 공개 칸, 뿌리 9)는 읽기 리다이렉트 `NmsServerFields.processedDisconnect` — 서버 연결이 닫혀 퇴장 처리가 되면
  끊긴 이유(`PlayerConnection.quitReason`)가 생긴다. Paper onDisconnect 는 칸을 쓰므로 계속 막힌다(서버가 퇴장을 처리한다 — 두 번 돌면 안 된다).
- 손 조각: `disconnect(DisconnectionDetails, 원인)`(이유 글로 kick, 처리 끝났으면 무시), `disconnectAsync` 셋(틱 스레드면 바로, 아니면 전역 스케줄러에 맡기고
  바로 돌아온다 — 내보내기 이벤트는 주 스레드), `send(패킷, PacketSendListener)`(처리 끝났으면 무시).
- `Connection.send(패킷, 알림[, flush])`: 가상 채널은 그 자리에서 내보내고 onSuccess, 못 바꾸는 패킷이면 onFailure 패킷을 대신 보내고 오류는 플러그인에.
  패킷 라이브러리가 이벤트 루프를 감쌌으면 작업의 ChannelFuture 에 바닐라 doSendPacket 처럼 알림을 건다(취소된 패킷은 알림 없음).
- ref 레코드 틀은 정규 생성자만 — `DisconnectionDetails(이유)` 대신 `(이유, Optional.empty(), Optional.empty())`(바닐라 1인자 생성자와 같다).
- 남김: `keepAliveTime`(long)·`keepAliveChallenge`(long)은 리다이렉트가 long 칸을 아직 못 다루고, Furnace keep-alive 는 ConnectionHandler 이벤트 루프가
  가진다. 막힌 것은 Paper 자신의 틱 처리(keepConnectionAlive)와 Paper 생성자(NPC 가짜 연결용) — 플러그인이 직접 부르는 면이 아니다.
- 시험: `VirtualChannelTest`(보내기 알림 세 경우, 비동기 내보내기·끊김 처리 상태).
