# 접속·퇴장 이벤트를 주 스레드에서 처리 (기록, 2026-12-22)

코디네이터 확정(도미니코 위임). 할 일 없음(기록용).

- 바뀐 것: 플러그인의 접속·퇴장 이벤트(`PlayerLoginEvent`(Bukkit)·`PlayerSpawnLocationEvent`·`PlayerJoinEvent`·`PlayerQuitEvent`, 끊겨서 닫히는 창)가 네트워크 스레드 대신
  전역("주") 스레드에서 돈다. Paper 와 같다.
- 예: CrazyCrates 를 깔고 접속했다 나가면 퇴장 처리기가 블록을 읽다 `ThreadOwnershipException` 으로 죽던 것이 된다.
- 퇴장 순서도 Paper 와 같게 했다: 창 닫기 → 퇴장 이벤트 → 저장 → 접속자 목록에서 빼기 → 퇴장 메시지. 퇴장 이벤트에서 바꾼 인벤토리·위치가 저장된다(전에는 이벤트보다 먼저 저장했다).
- 안 하면? 접속·퇴장 때 월드를 만지는 Paper 플러그인(상자·로비·전투 로그 플러그인 등)이 오류를 낸다.
- 달라지는 점: 접속 처리기가 느리면 Paper 처럼 다른 접속·주 스레드 작업이 밀린다. 대신 이미 들어온 사람의 네트워크 응답과 월드 틱은 멈추지 않는다.
- 리스폰·플러그인 채널 이벤트와 퇴장 중 다른 월드 이동: `2026-12-22-play-events-tick-thread.md`.
- 기록: `docs/feature-parity/context-notes/2026-12-22-join-quit-main-thread.md`.
