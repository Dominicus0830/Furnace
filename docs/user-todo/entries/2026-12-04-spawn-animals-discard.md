# spawn-animals / spawn-npcs=false 일 때 이미 있는 동물·NPC 를 지울까 — 2026-12-04

**무엇:** 바닐라 1.21.1 은 `spawn-animals=false`(또는 `spawn-npcs=false`)면 틱마다 이미 있는 동물·주민을 **지운다**(`ServerLevel.shouldDiscardEntity` → `discard()`).
Paper 1.21.1 은 이 호출을 빼서(메서드는 남아 있지만 부르는 곳이 없음, 바이트코드로 확인) **새로 생기는 것만 막고 있는 것은 그대로 둔다.**
Furnace 는 지금 바닐라처럼 지운다(`ChunkLevel.tickEntities`). 이 지우기는 원인이 없어 EntityRemoveEvent 도 안 낸다(바닐라·Paper 공통).

**예:** 서버를 `spawn-animals=false` 로 다시 켜면 바닐라·Furnace 는 농장 소·양이 모두 사라지고, Paper 는 남는다.

**안 하면?** 지금처럼 바닐라 동작 — Paper 에서 옮겨 온 서버는 설정을 끈 순간 동물을 잃을 수 있다.

**추천:** Paper 처럼 지우지 않기(설정 이름이 "스폰" 이라 운영자 기대와 맞고, 되돌릴 수 없는 손실을 막는다). 단 바닐라 동작이 정답이라는 원칙과 갈리므로 도미니코 결정.

**결정(2026-12-04, 도미니코): Paper 처럼 남기기 — 확정.** `ChunkLevel.tickEntities` 에서 `shouldDiscardEntity` 호출을 뺐다(판정 메서드는 바닐라 대조용으로 남김).
spawn-animals=false·spawn-npcs=false 는 새로 생기는 것만 막는다. 시험 `SpawnNpcsRegionTest.existingVillagersAndAnimalsStayLikePaper`.
