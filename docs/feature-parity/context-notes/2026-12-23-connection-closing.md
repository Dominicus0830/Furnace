# 2026-12-23 접속 처리기: 닫는 중 상태·요청 제한·목록 틱 (설계 connection-handler-state ①②⑦)

- `closed`·`closedListenerTime` 은 서버 `KeepAliveState` 에 있다. 닫는 중에는 keep-alive 를 보내지 않고 15초 뒤 시간 초과로 끊는다. `delayToNextCheck` 가 0 을 되풀이하지 않는지 `KeepAliveClosingTest` 가 본다.
- `checkLimit` 은 서버의 사용 요청 제한(PR 1510)과 같은 창을 쓴다.
- `PlayerList#tick` 의 `sendAllPlayerInfoIn` 은 shim 이 세는 수다. 서버는 지연 갱신을 스스로 보낸다.
