## 2026-12-05 Bukkit 보내는 쪽 = Adventure Audience (adventure-audience)

Paper 1.21.1 처럼 `CommandSender extends Audience`, `Entity extends HoverEventSource<ShowEntity>, Sound.Emitter`, `Server`·`World`·`Team extends ForwardingAudience`.

- 컴파일: 호환 모듈은 Adventure 대역(src/adventure)을 버리고 Paper 와 같은 4.17.0 진짜 jar(api·gson·legacy·plain·minimessage)를 compileOnly 로 쓴다. Audience 는 기본 메서드 60여 개라 대역으로 서술자를 맞출 수 없다. 시험은 같은 jar 를 testImplementation 으로.
- 실행: Adventure 는 Bukkit 플러그인이 있으면 서버가 늘 준비한다(compatCore). 받지 못하면 Bukkit 플러그인이 켜지지 않는다 — user-todo 2026-11-11-nlib-loader 결정대로.
- CraftPlayer(Paper 몸통): sendMessage(Identity,Component,MessageType) 는 시스템 채팅 패킷을 바로 보낸다(대화 중·채팅 끔이어도 보냄, § 글 sendMessage 는 막음). 액션바·제목·탭 목록은 Furnace API(서버 번역 GlobalRenderer 를 입힘), sendTitlePart 의 제목·부제는 패킷 + GlobalRenderer. 제목 시간 = 밀리초/50 내림, null 은 -1. 탭 머리말·꼬리말은 마지막 값을 기억해 한쪽만 바꿔도 둘 다 다시 보낸다(playerListHeader()/Footer()). 소리는 씨앗 없으면 무작위로 씨앗 있는 길(레지스트리 번호로 보냄), 내는 쪽이 self()·Bukkit 엔티티가 아니면 Paper 문구 IAE.
- 콘솔(TerminalConsoleCommandSender): 컴포넌트를 서식 그대로 콘솔에(Paper ComponentLogger). 그 밖 보내는 쪽은 Paper 기본 몸(§ 글로 바꿔 sendMessage(String)).
- 엔티티 name(): 붙인 이름 또는 `entity.<ns>.<path>` 번역 글. customName()/customName(Component)(Nameable) 은 엔티티·블록 상태 둘 다.
- 서버: broadcast(Component, 권한) 은 Paper 처럼 구독자(명령 블록 제외) + BroadcastMessageEvent(주 스레드 밖이면 비동기). broadcast(String, 권한) 도 이 길로.
- 남은 차이: Bukkit 기본 권한(bukkit.broadcast.user 등 CraftDefaultPermissions)이 없어 broadcast(Component)·broadcastMessage 는 접속자 전원 + 콘솔로 보낸다(Paper 는 bukkit.broadcast.user 구독자). 채팅 형식 메시지(ChatType.Bound — 위장 채팅 패킷)·서명 메시지 지우기·보스바(Adventure BossBar)·책 열기·자원 팩 요청·pointers() 는 아직 Adventure 기본 몸(시스템 메시지로 가거나 아무 일 없음).
- 통계 기준(같은 PR): Bukkit `Statistic`(Paper 83개 같은 순서, 키 = 상수 이름 소문자 — PLAY_ONE_MINUTE 의 키는 play_one_minute, 바닐라 이름 play_time 과 다름). `Criteria.statistic(stat)` = `UnsafeValues.getStatisticCriteriaKey` — 더 받는 것 없는 통계는 바닐라 사용자 통계 이름(23개가 Bukkit 이름과 다름, CraftMagicNumbers 의 문자열 switch), 더 받는 통계는 Paper 그대로 "minecraft.custom:minecraft.<Bukkit 키>"(모르는 기준 → dummy 로 동작). 블록·아이템·엔티티 판은 mined/broken/crafted/used/picked_up/dropped/killed/killed_by. CraftMagicNumbers 는 Paper 에 익명 클래스가 있어 열거형 switch 대신 문자열 switch(합성 $1 겹침 방지).
- 다음 후보: 플레이어 통계 API(OfflinePlayer get/set/increment/decrementStatistic), Bukkit 기본 권한 등록(bukkit.broadcast.* 등), Adventure 보스바·책·위장 채팅.
