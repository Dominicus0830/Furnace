# 서버 오류 알림과 명령 메시지 꾸밈 (server-events) — 2026-12-23

- **안 불린다고 센 다섯 중 셋은 불리고 있었다.** 분석기가 `EventBridge` 만 보고, 호환 계층이 직접 `callEvent` 하는 자리(`CraftServer.broadcast`, `SimpleServicesManager`)를 세지 않았다. 다음에 셀 때는 `callEvent(new …)` 도 본다.
- **Paper 가 부르지 않는 자리도 있다.** `onEnable`·`onDisable` 이 던진 오류, 플레이어가 직접 친 명령, 전역·region 스케줄러(Folia 꼴) 작업은 Paper 1.21.1 도 로그만 남긴다. 플러그인 관리자 안쪽 정리 실패(`ServerPluginEnableDisableException`)는 Furnace 에 그 단계가 없다.
- **명령 오류의 낱말 배열은 명령 이름까지 든다.** 자동완성은 플러그인 명령이 이미 `CommandException` 으로 싸서 던지므로 Paper 도 이벤트를 부르지 않는다. 직접 만든 `Command` 만 불린다.
- **블록 엔티티 틱에는 오류 막이가 없었다.** 하나가 던지면 `tickingBlockEntities` 표시가 켜진 채 남아 그 뒤로 놓은 블록 엔티티가 영영 틱하지 않았다. 이제 `RuntimeException`·`LinkageError`·`StackOverflowError` 를 잡아 그것만 지운다. `AssertionError` 는 스레드 소유권 위반을 시험이 봐야 해서 그대로 던진다(Paper 는 모두 잡는다).
- **꾸밈은 비동기 이벤트다.** 명령은 전역 스레드에서 돌므로 채팅 실행기로 넘긴 뒤 전역으로 돌아와 보낸다. 명령 결과는 Paper 처럼 기다리지 않는다. 서명된 명령은 그 플레이어의 채팅 사슬에 이어 순서를 지킨다. 처리기가 없으면 예전 길 그대로다.
