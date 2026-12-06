# 2026-12-06 Bukkit 플레이어 보이기·제목·탭 머리말·접속 기록

러너 표본 보고서(compat-h4-extra-report-74cee3440) 4절 순위 위쪽 멤버를 Paper 1.21.1 바이트코드대로 채움.

- 보이기·숨기기: Paper `hideEntity0`·`showEntity0` → 서버 `EntityViews`. 낡은 `hidePlayer(Player)` 는 플러그인 없는 주인(서버
  `EntityViewsImpl.NO_PLUGIN`)으로 걸려 같은 꼴 `showPlayer(Player)` 로만 풀리고 플러그인이 꺼져도 남는다(Paper 의 null 플러그인과 같다).
  hideEntity 만 켜진 플러그인을 요구한다(showEntity 는 아니다). 접속이 없거나 자기 자신이면 아무 일도 없다.
- 제목: `com.destroystokyo.paper.Title` 손 클래스(기본 20·200·20). sendTitle(Title) 은 부제가 없으면 빈 부제를 보내고 updateTitle 은 안 보낸다.
  BungeeCord 판은 JSON → 바닐라 글(번역은 클라이언트) — Adventure 판처럼 접속자 언어로 미리 렌더하지 않는다(Paper 와 같다).
- 탭 머리말: 문자열은 Adventure legacySection, BungeeCord 는 Gson 으로 읽어 Adventure 머리말 칸에 담는다.
- 접속 기록: 서버 Player 의 firstPlayed(만든 때)·lastPlayed·hasPlayedBefore·loginTime·lastSaveTime. 저장 NBT "bukkit"·"Paper" 묶음은
  파일의 묶음에 덧쓴다(PlayerData.MERGED_KEYS — Paper 에서 옮긴 월드의 다른 키를 지우지 않는다).
- **남은 차이:** Paper 는 "bukkit" 에 newExp·newTotalExp·newLevel·expToDrop·keepLevel(죽은 뒤 되살아나기 전 경험치 상태)도 쓰고 읽는다.
  Furnace 는 그 상태를 죽음 처리(ServerCore PlayerVitals.DeathOutcome) 안에서만 들고 있어 아직 저장하지 않는다 — 죽은 채 나갔다 들어오면 Paper 와 다를 수 있다.
