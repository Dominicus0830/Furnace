# 네더에 들어온 자리 저장 (1.21.1)

- 바닐라 `ServerPlayer` 는 오버월드에서 네더로 들어갈 때의 자리(`enteredNetherPosition`)를 플레이어 파일에 `{x, y, z}` 로 저장한다. Furnace 는 메모리에만 둬서, 네더에서 나갔다 다시 들어오면(또는 재시작하면) 발전 과제 "지름길"(nether_travel)이 달성되지 않았다.
- 저장·불러오기·`Entity.load`(플러그인)·NMS 플레이어 저장이 모두 이 칸을 쓴다. 네더를 떠나 없어지면 파일에서도 지운다(`PlayerData.VITALS_KEYS`).
- 1.21.1 의 `/tp` 는 탈것을 다른 차원으로 보내면 승객을 내려놓고(`Entity.teleportTo` 의 `unRide`), 1.21.3 은 승객째 건너간다. 1.21.3 장면 `teleport` 견주기에서 이 버그를 찾았다.
