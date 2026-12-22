# 플레이어 자체 값 (2026-12-22)

- Paper `ServerPlayer.setGameMode(GameType)` 의 돌려줌은 `event == null ? false : event.isCancelled()` 라서 **성공해도 거짓**이다(취소되면 이벤트가 null 이라 역시 거짓). 바닐라는 바꿨으면 참. Furnace 는 바닐라 쪽을 유지한다. `ServerPlayerGameMode.changeGameModeForPlayer(GameType)` 는 Paper 몸통을 그대로 쓰므로 취소됐을 때 참이다.
- Paper 는 블록 캐기 진행을 벽시계로 센다(`ServerLevel.getLagCompensationTick` = 서버 시작 뒤 지난 밀리초 / 50). 서버가 느려도 클라이언트와 같은 때에 깨진다. Furnace 의 `BlockBreaking.gameTicks` 는 바닐라처럼 틱마다 1. 틱이 밀리는 서버에서만 다르다.
- NMS `ServerStatsCounter.setValue` 는 점수판을 건드리지 않는다. Bukkit `setStatistic` 만 `forAllObjectives` 로 맞춘다. 둘을 같은 서버 호출에 이어 두면 `awardStat` 의 Paper 몸통이 두 번 더한다.
- `CraftEventFactory` 에서 열거형 `switch` 를 쓰면 합성 클래스 `CraftEventFactory$1` 이 생겨 Paper 의 것과 이름이 겹친다. 서명 관문이 잡는다.
- `=> client = 식` 은 객체를 만들 때 돈다. 껍데기 없는 얇은 세계(`:test`)에서 던지면 `ServerPlayer` 를 만드는 시험이 모두 깨진다.
- 클래스의 정적 초기화가 서버 레지스트리를 읽으면 `FullShellsLoadTest.entityDataSlotFieldsMatchTheIdTable` 이 깨진다(앵무새 소리 표). 처음 쓸 때 채운다.
- 시험 서버(`FurnaceTestServer`)는 데이터 팩을 읽지 않아 `Player.advancements()` 가 null 이다.
