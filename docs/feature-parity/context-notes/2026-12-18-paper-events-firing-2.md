# Paper 이벤트 발사 다리 2~3차 (2026-12-18)

- PlayerHandshakeEvent·PlayerSpawnLocationEvent 다리(PR 1097). 핸드셰이크 포워딩 맡기기는 user-todo 항목.
- ServerTickStart/End: `ServerCore.scheduledTick` 에서 구독자가 있을 때만(전역 스레드). tick 번호 = 전역 틱 기록 수 + 1, 남은 시간 = 50ms − 걸린 시간.
- ServerResourcesReloadedEvent: `ServerReload.dataPacks(core, cause)` 가 끝난 뒤 전역 스레드에서. /reload datapacks = COMMAND, Bukkit `reloadData()` 와 `Server.reload()`(all) = PLUGIN. **가정**: Paper 의 Server.reload() 가 쓰는 cause 는 확인 못 함(Paper jar 없음) — 러너에서 javap 로 확인 필요.
