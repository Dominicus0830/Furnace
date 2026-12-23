# 비동기 엔티티 찾기와 감싸개 수명 (2026-12-23)

FastAsyncWorldEdit 2.16.3 의 `//copy -e` 가 Furnace 에서만 실패·누락됐다. 원인 두 가지.

1. **비동기 읽기 거절**: Paper 1.21.1 의 `Chunk#getEntities`·`ChunkEntitySlices#getAllEntities`·NMS `Level#getEntities` 는 AsyncCatcher 가 없다
   (바이트코드 확인). `getNearbyEntities` 두 개는 있다. → `ChunkInternals#entitiesIn{Chunk,Box}AnyThread`: region·전역 구간은 그대로, 그 밖은 기다리지 않고 색인 사본.
2. **감싸개가 GC 에 사라짐**: FAWE `BukkitEntity` 는 Bukkit 엔티티를 약하게만 쥔다. Paper 는 NMS 엔티티가 CraftEntity 를 강하게 쥐지만
   Furnace 는 표(`Compat.State#entities`)도 약해서, 복사 도중 GC 가 돌면 `getState()` 가 null → 그 엔티티가 조용히 빠졌다(대개 첫 복사).
   → 서버 엔티티가 감싸개를 붙잡는다(`Entity#retainPluginView`).

함정: 플랫 월드 시험은 `generate-structures=false` 로 한다(마을이 생기면 소환한 엔티티가 빠지고 마을 주민이 섞인다).
