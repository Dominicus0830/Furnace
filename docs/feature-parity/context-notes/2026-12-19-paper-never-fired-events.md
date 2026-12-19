# Paper 1.21.1 도 부르지 않는 이벤트 — CommandRegisteredEvent 외 3개 (2026-12-19)

표본 플러그인 11개가 `CommandRegisteredEvent` 를 듣는다는 수요 측정(research-2026-12-19-plugin-demand)이 "발사 안 됨 1위"로 꼽아 발사 다리를 설계하려 했으나, Paper 1.21.1 자신이 이 이벤트를 부르지 않는다. 부르지 않는 것이 Paper 와 같다.

## 근거 (Paper 1.21.1 빌드 133, 서버 jar sha256 020b6831… 와 paper-mojangapi API jar 바이트코드)
- `CommandRegisteredEvent` 를 만드는 곳은 `org.bukkit.craftbukkit.command.BukkitCommandWrapper.register(CommandDispatcher, String)` 하나다: 리터럴(+requires·executes)과 `args` 탐욕 문자열 인자를 만들고 이벤트(이름, 자기, Bukkit 명령, 루트, 리터럴, 기본 인자) → 취소면 null, 아니면 `getLiteral()` 을 쓰고 `isRawCommand` 면 원래 리터럴의 `clientNode` 에 플러그인 리터럴을 달아 원래 것을 루트에 넣는다.
- 그런데 `BukkitCommandWrapper` 를 참조하는 클래스가 서버 jar·실린 라이브러리 jar 어디에도 없다(자기 자신과 reobf 매핑 표뿐). Paper 1.20.6+ 는 Bukkit 명령을 `io.papermc.paper.command.brigadier.bukkit.BukkitCommandNode` 로 바로 디스패처에 넣는다. 즉 죽은 코드라 이벤트는 한 번도 불리지 않는다. API 클래스는 `@Deprecated(since="1.20.6")`·`@Warning(value=true)` 다.
- 같은 방법(발사 안 됨 목록 254개 각각을 서버·API jar 에서 참조 검색, 참조하는 클래스가 다시 참조되는지 한 단계 더)으로 셋을 더 찾았다 — 참조가 아예 없다: `IllegalPacketEvent`(@Deprecated 1.16.4 "Not used"), `AsyncPlayerChatPreviewEvent`(채팅 미리보기 제거, 자기 HandlerList 를 가져 부모 AsyncPlayerChatEvent 발사로도 안 불림), `EntityCreatePortalEvent`(PortalCreateEvent 로 대체).

## Furnace
- 네 클래스는 호환 계층에 이미 있고 처리기 등록이 된다. Furnace 이벤트와 잇지 않는다(이으면 Paper 가 안 부르는 처리기를 Furnace 만 부르게 됨 — 예: commodore 는 이 이벤트로 Bukkit 명령 리터럴을 갈아 끼운다).
- `EventBridge.paperNeverFires(Class)`·`paperNeverFiredEvents()` 에 목록을 두었다. "아직 안 알림" 경고(NOT_FIRED)에는 넣지 않는다 — Furnace 가 못 한 것이 아니다. 낡은 이벤트 경고는 Paper 처럼 따로 난다(DeprecatedEventWarningTest).
- **측정 도구(러너의 수요·발사 안 됨 집계)는 이 목록을 빼고 세야 한다.** 빼면 이벤트 수요 1위가 CommandRegisteredEvent(11)에서 다음 순위로 바뀐다.
- 시험: `PaperNeverFiredEventsTest`.
