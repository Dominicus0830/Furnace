# 레벨을 떠날 때 보이던 엔티티 지우기 — 2026-12-22

- 바닐라 `ServerPlayer.changeDimension` 은 Respawn → 난이도 → 권한 → `removePlayerImmediately` 순서라, 보이던 엔티티마다 `RemoveEntities` 가
  하나씩 나간다. `PlayerList.respawn`(플러그인 텔레포트·죽은 뒤 리스폰)은 떼는 일이 먼저라 Respawn **앞**이다(Paper 1.21.1 바이트코드).
- Furnace 는 추적만 지우고 알리지 않았다. 다른 차원으로 가면 클라이언트가 월드를 새로 만들어 화면에는 표가 안 나지만(패킷을 세는 플러그인·봇에만 남음),
  **같은 월드의 엔드 관문**은 Respawn 이 없어 떠난 자리의 엔티티가 진짜 클라이언트에도 남을 수 있었다.
- 고침: 떼는 region 이 id 를 `Player#leaveBehind` 에 모으고, 연결(차원 이동·리스폰)이나 도착 region(`adopt`)이 `takeLeftBehind` 로 보낸다.
  보이던 것은 두 곳에 있다 — 플레이어는 `Player.tracked()`, 그 밖의 엔티티는 `EntityTracker.seenBy`. 하나만 모으면 빠진다.
- 시험 `DimensionChangeTest`(순서·한 번만, 엔드 관문): 고치기 전 코드에서는 둘 다 실패. `viaversion-old-client` 비교에서 남던 아르마딜로가 없어졌다.
- 남은 차이: 명령의 월드 이동(`/execute in … run tp`)은 Paper 가 `PlayerList.respawn` 길이라 제거가 Respawn 앞이고, Furnace 는 `changeDimension` 길이라 뒤다. 화면 결과는 같다.
- 비교 도구 함정: Paper 는 게임 규칙이 월드마다라 `gamerule randomTickSpeed 0` 이 네더에 안 걸려, 덮인 나일리움이 Paper 에서만 네더랙이 되는 헛 차이가 났다.
  Furnace 는 바닐라처럼 네더·엔드가 오버월드를 따른다(정한 것: `docs/user-todo/entries/2026-12-22-per-world-state.md`). 도구가 세 차원에 모두 걸게 했다.
