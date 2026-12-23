# 부르지 않던 이벤트 일곱째 묶음 — 정한 기본값 (server-events) — 2026-12-23

서버 쪽 다섯 개를 확인했다. 방송(`BroadcastMessageEvent`)과 서비스 등록·해제(`ServiceRegisterEvent`·`ServiceUnregisterEvent`)는 이미 불리고 있었고, 나머지 둘을 채웠다.

- **오류 알림(`ServerExceptionEvent`):** 이벤트 처리기, `Bukkit.dispatchCommand` 로 돌린 명령, 자동완성, 예약 작업, 엔티티·블록 엔티티 틱, 끝내 실패한 저장이 던진 오류를 플러그인이 받는다. 오류 추적 플러그인이 쓴다.
- **명령 메시지 꾸밈(`AsyncChatCommandDecorateEvent`):** `/say`, `/me`, `/msg`, `/teammsg` 의 글을 플러그인이 바꿀 수 있다.
- **고친 것:** 블록 엔티티 하나가 틱에서 오류를 내면 그 region 의 틱이 매번 멈췄다. Paper 처럼 그 블록 엔티티만 지우고 계속한다.
- **알아 둘 차이:** 오류 문구의 월드 이름이 Paper 는 `world`, Furnace 는 `minecraft:overworld` 꼴이다.
- **코디네이터 확정(도미니코 위임):** 서버 쪽 다섯 개도 이 스레드가 맡는다.
