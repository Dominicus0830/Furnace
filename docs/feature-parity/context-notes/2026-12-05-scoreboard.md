# 점수판: NMS MinecraftServer#getScoreboard 를 서버 주 점수판에 잇기 (2026-12-05)

- 다리 `api.internal.ScoreboardInternals`(서버 `ScoreboardInternalsImpl`): 서버 주 점수판(바닐라 ServerScoreboard 이식)을 이름 값으로 감싼다.
  서버 점수판은 잠금으로 지켜져 어느 스레드에서도 부를 수 있다. 같은 서버 목표·팀에는 늘 같은 손잡이.
- 호환 `NmsLinkedScoreboard`(ServerScoreboard 하위): `MinecraftServer#getScoreboard`·`ServerLevel#getScoreboard` 가 돌려준다. 목표·점수·팀·표시 칸 메서드는
  전부 서버로, 변경 알림(on…Changed 등)은 서버가 바뀔 때마다 스스로 패킷을 보내므로 빈 몸통. 목표(`LinkedObjective`)·팀(`LinkedTeam`)도 서버 객체에 잇는 하위 클래스.
- `ObjectiveCriteria` 손 shim 을 바닐라 그대로(이름 있는 기준·캐시·팀 색 기준 32개). `DisplaySlot` 은 명세 상수(번호·이름 바닐라).
- 남은 차이(그대로 둠):
  - 통계 기준(`minecraft.custom:minecraft.jump` 등)은 서버 기준 표로 이름을 확인해 이름만 같은 `ObjectiveCriteria` — 바닐라는 `Stat` 하위 객체(통계 계층 shim 이 아직 없다).
  - `Scoreboard#forAllObjectives` 는 바닐라 final 이라 덮을 수 없어 빈 결과(서버가 기준 갱신을 스스로 하므로 플러그인 경로에서만 차이).
  - `PlayerTeam#getPlayers` 는 바닐라의 살아 있는 집합 대신 사진(넣고 빼기는 점수판 메서드로).
  - 플러그인이 `new Scoreboard()` 로 만든 따로 된 점수판은 바닐라 몸통(서버와 무관, 바닐라와 같음).
- Bukkit 점수판 API(뒤이은 PR): `org.bukkit.scoreboard.*` 손 형식 + `craftbukkit.scoreboard.Craft*` 가 같은 다리를 쓴다. Paper CraftScoreboard* 바이트코드의
  검사·메시지·순서를 따랐다(이름 길이, "Unregistered scoreboard component", setDisplaySlot 은 걸린 칸을 모두 비운 뒤 새 칸, 읽기 전용 기준 쓰기는 IllegalStateException,
  removeEntries 는 하나라도 없으면 false, getNewScoreboard 는 주 스레드 전용 "Asynchronous scoreboard creation!").
  - 서버 `PlayerScoreboards`(Paper CraftScoreboardManager): 주 점수판 + 플러그인 점수판(약한 참조) + 플레이어별 점수판. 점수판 패킷은 그 점수판을 보는 플레이어에게만
    (주 점수판도 다른 점수판을 단 플레이어에게는 안 간다 — Paper broadcastAll(packet, board)). setScoreboard 는 Paper 순서: 예전 점수판의 칸 0~2 목표 지우기 →
    예전 팀 전부 지우기 → 새 점수판 전부 보내기. 퇴장하면 풀린다. 플레이어 점수판은 화면 전용(팀 밀기·같은 팀 공격·명령은 주 점수판).
  - 통계·기준 점수(체력·죽음 수·팀 처치 등)는 모든 점수판에 오른다. Paper 는 dummy 가 아닌 목표를 처음 만든 점수판만 모음에 넣지만, 기준이 맞는 목표가 없으면
    아무 일도 없으므로 결과가 같다(NMS getHandle 로 바로 목표를 더한 점수판만 다를 수 있다).
  - 서버 `ServerScoreboard.addPlayersToTeam`·`removePlayersFromTeam`(Paper 묶음판, 패킷 하나). NMS 연결 점수판도 이걸 쓴다.
  - 숫자 모양(뒤이은 PR): Paper `io.papermc.paper.scoreboard.numbers` 6개를 Paper API 몸통 그대로 손 클래스로, `Objective/Score#numberFormat` 은
    Paper PaperScoreboardFormat 꼴(모양은 빈 글에 입혀 JSON 으로 옮김, 모르는 종류는 "Unknown format type …"). Adventure 대역에 Style·StyleBuilderApplicable·
    ComponentLike·TextComponent·Component.style 추가(서술자는 진짜 4.17 과 같아야 한다).
  - 남은 차이: 팀의 Adventure `ForwardingAudience`(Bukkit 플레이어가 아직 Adventure Audience 가 아니라 — 그 층이 먼저), `DisplaySlot.NAMES`, 통계 기준 `Criteria.statistic(…)` 도 같은 이유로 없다
    (상위 형식·정적 초기화가 Adventure·Statistic 을 바로 부르면 그 형식이 없는 서버에서 클래스 자체가 깨진다). 엔티티 점수 주인의 표시 이름은 비워 둔다
    (자동 갱신 목표의 표시 이름이 이름만 보인다). Adventure 색 대역 `TextColor`·`NamedTextColor` 는 컴파일 전용.
  - 시험: 호환 `BukkitScoreboardTest`(값·예외·패킷이 보는 사람에게만·퇴장 뒤 주 점수판), 서버 `PlayerScoreboardsTest`.
- 시험: `ScoreboardShimTest`(전체 껍데기 탐침 `ShimScoreboardProbe`). 함정: 탐침에서 `Class#getMethod` 는 Paper 전용 형식까지 풀어 NoClassDefFoundError —
  `MethodHandles.publicLookup().findVirtual` 을 쓴다. ref 줄은 레코드(`PlayerScoreEntry`)를 못 받는다 → `class` 줄. 필드와 이름이 같은 메서드는 서술자를 적는다.
