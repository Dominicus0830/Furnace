# 연결의 끊김 기록·이동 실패 이벤트 (2026-12-23, 설계 ③의 fireFailMove 와 ④)

- `disconnect0` 는 `Connection#disconnect` 를 타면 안 된다(내보내기 이벤트가 난다). 까닭을 남기고 끊김 패킷을 보낸 뒤 퇴장 처리(`lifecycle().leave`)를 한다.
- 시험 서버의 연결은 끊긴 뒤에도 가상 채널이 열려 있을 수 있어 `getDisconnectionDetails` 는 `closed` 표시도 본다.
- `fireFailMove` 의 출발 자리는 서버의 `PlayerMoveEvent` 기준 자리(`Internals#moveEventBase`)다. `lastGoodX` 류와 섞지 않는다.
