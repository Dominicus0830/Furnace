# Paper 이벤트 발사 다리 2~3차 (2026-12-18)

- PlayerHandshakeEvent·PlayerSpawnLocationEvent 다리(PR 1097). 핸드셰이크 포워딩 맡기기는 user-todo 항목.
- ServerTickStart/End: `ServerCore.scheduledTick` 에서 구독자가 있을 때만(전역 스레드). tick 번호 = 전역 틱 기록 수 + 1, 남은 시간 = 50ms − 걸린 시간.
- ServerResourcesReloadedEvent 는 PR 1095(DataPacksReloadedEvent)가 발사한다 — 겹치지 않게 이 묶음에서 뺐다.
