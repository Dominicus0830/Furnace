# NMS 로 다는 명령 — Paper 와 다른 점 (2026-12-19)

이제 플러그인이 `getServer().getCommands().getDispatcher().register(…)` 로 단 명령이 실제로 실행되고 탭 완성된다(Paper 처럼).
데이터 팩 함수를 부르는 NMS 코드(함수 관리자의 디스패처 등)도 같이 풀렸다. 자세한 기록: `docs/feature-parity/context-notes/2026-12-19-nms-command-dispatcher.md`.

## Paper 와 다른 점 (알고만 있으면 됨, 결정 필요 없음)
1. **플러그인을 끄면 그 플러그인이 NMS 로 단 명령도 내려간다.** Paper 는 남겨 둔다. 예: PlugMan 으로 플러그인을 다시 켜면 Furnace 는 새 명령만 남고, Paper 는 옛 명령과 새 명령이 섞일 수 있다.
   안 하면? 꺼진 플러그인 명령이 목록에 남아 치면 "명령 실패"만 나온다.
2. **서버 명령의 안쪽 가지는 NMS 로 보이지 않는다.** `getChild("give")` 는 되지만 그 아래 자식 목록은 비어 있다(Paper 는 보인다). 서버 명령 자체나 루트로의 연결(리다이렉트)은 된다.
3. **NMS 인자를 NMS 도우미로 꺼내기 — 거의 됨(2026-12-19 3편).** 엔티티 선택자(`EntityArgument.getPlayers` 등), 좌표·색·점수판 칸·리소스 이름·범위·게임 모드·
   높이 지도·UUID·점수 기준, 그리고 프로필(`GameProfileArgument.getGameProfiles`)·차원(`DimensionArgument.getDimension`)·메시지(`MessageArgument.getMessage`)·
   채팅 글(`ComponentArgument`)·글자 모양(`StyleArgument`)·블록 상태(`BlockStateArgument`)·시선 기준·시간 인자는 Paper 처럼 NMS 값으로 꺼내진다.
   아이템(`ItemArgument`)·블록 조건·아이템 조건·자원 키 계열은 아직이다(그 노드의 값은 지금처럼 Furnace 값). 다음 묶음으로 진행.

**추천:** 1·2번은 그대로 둠. 3번은 남은 인자를 다음 묶음으로 진행.
