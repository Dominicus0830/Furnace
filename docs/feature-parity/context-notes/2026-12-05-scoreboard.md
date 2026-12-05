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
  - Paper `addPlayersToTeam` 은 패킷 하나, 서버는 이름마다 — 클라이언트 결과는 같다.
  - 플러그인이 `new Scoreboard()` 로 만든 따로 된 점수판은 바닐라 몸통(서버와 무관, 바닐라와 같음).
- Bukkit 점수판 API(`Bukkit.getScoreboardManager`, `Player#setScoreboard`)는 호환 계층에 아직 없다 — 같은 다리로 이을 수 있다.
- 시험: `ScoreboardShimTest`(전체 껍데기 탐침 `ShimScoreboardProbe`). 함정: 탐침에서 `Class#getMethod` 는 Paper 전용 형식까지 풀어 NoClassDefFoundError —
  `MethodHandles.publicLookup().findVirtual` 을 쓴다. ref 줄은 레코드(`PlayerScoreEntry`)를 못 받는다 → `class` 줄. 필드와 이름이 같은 메서드는 서술자를 적는다.
