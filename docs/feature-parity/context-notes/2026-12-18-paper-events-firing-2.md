# Paper 이벤트 발사 다리 2~3차 (2026-12-18)

- PlayerHandshakeEvent·PlayerSpawnLocationEvent 다리(PR 1097). 핸드셰이크 포워딩 맡기기는 user-todo 항목.
- ServerTickStart/End: `ServerCore.scheduledTick` 에서 구독자가 있을 때만(전역 스레드). tick 번호 = 전역 틱 기록 수 + 1, 남은 시간 = 50ms − 걸린 시간.
- ServerResourcesReloadedEvent 는 PR 1095(DataPacksReloadedEvent)가 발사한다 — 겹치지 않게 이 묶음에서 뺐다.
- UnknownCommandEvent (4차): Paper `Commands.finishParsing` 는 **문법 오류가 나면 전부**(없는 명령만이 아님) 이 이벤트를 부르고, 기본 문구는 `사유\n문맥` 한 문구다(javap 로 확인). 구독자가 없어도 Paper 와 같은 한 문구(사유+줄바꿈+문맥)로 보낸다(코디네이터 지시) — 기존에는 두 번 나눠 보냈고, 시험의 기대값을 한 문구로 고쳤다. SpigotConfig.unknownCommandMessage 가 빈 문자열이면 null 문구인 것은 Furnace 에 해당 설정이 없어 아직 반영 안 함.
