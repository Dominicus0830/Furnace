# 장면 대조에서 남은 차이 (손 거리·난이도 패킷·몹)

- 손 거리는 속성 값이다(`Player.blockInteractionRange`/`entityInteractionRange`). 4.5·5.0·36 같은 숫자를 새로 적지 않는다. 크리에이티브 +0.5/+2.0 은 저장하지 않는 수정자(`syncAttributes`).
- 용기·블록 메뉴의 `stillValid` 는 `MenuPlayer.canReachBlock(pos, 4.0)`.
- `/difficulty` 패킷: Paper 는 `MinecraftServer.sendDifficultyUpdate` 가 아니라 `PrimaryLevelData.setDifficulty` 에서 그 월드 접속자에게 보낸다. `javap` 로 MinecraftServer 만 보면 안 보낸다고 잘못 읽는다.
- `LivingEntity.baseTick` 은 불에 안 타는 생물의 불을 매 틱 끈다(`Entity.baseTick` 의 -4 와 별개). AI 없는 생물은 `aiStep` 앞에서 속도 ×0.98.
- 생물 80종을 `NoAI` 로 소환해 견줄 때 차이가 아닌 것: 햇볕 화상(난수라 `time set midnight` 로 뺀다), 행상인 거래 목록(난수), 0 이동 패킷, `warden_spawn_tracker` 틱(접속 시점).
- 장면 대조는 첫 `check` 앞의 패킷을 견주지 않는다. 접속 패킷을 보려면 `check` 뒤에 상태를 바꾼다.
