# 주 스레드 코드의 다른 region 청크 동기 읽기 (2026-12-22)

## 문제
ItemsAdder 4.0.17 이 접속 직후 Bukkit 동기 작업(전역 스레드, LegacyScheduler 박동 = 빌림 구간 하나)에서 `CraftChunk.getHandle()` 로
다른 region 의 청크를 읽다가 작업 70건이 죽었다(Paper 에서는 성공).

```
[BORROW] Could not borrow region #1 - the tick did not finish within 1000 ms - furnace-region-2 at EntityStore$LongMap.get
IllegalStateException: chunk 0, 4 ... belongs to another region and has no published snapshot yet
  at ChunkInternalsImpl.awaitChunkView ← ServerChunkCache.getChunk ← CraftChunk.getHandle ← LegacyScheduler
```

## 원인 (실측)
- 스레드 덤프 150장(0.5초 간격): region 스레드가 `EntitiesLoadEvent` → ItemsAdder → `Chunk#getEntities` → `WorldHandle.entitiesInChunkNow`
  → `EntityStore.forEachIn` 에서 오래 돈다. 그 조회가 높이 ±1e7 상자로 3×3 열 × 125만 구역을 해시로 찾았다 — 한 번에 약 75ms(200번 15초).
  엔티티가 올라오는 청크마다 불려 region 틱이 몇 초씩 걸렸고, 전역 구간은 1초 한도에서 빌리기를 포기했다.
- 그래서 두 층의 문제다: (1) 느린 조회 하나가 틱을 끌었다, (2) 틱이 느리면 주 스레드 코드가 실패한다(Paper 는 실패하지 않음).

## 설계
1. **청크 엔티티 조회**: `entitiesInChunkNow` 는 그 열의 구역만 본다(`EntityStore.inChunk` — 구역 TreeMap 한 구간). 결과·순서는 예전과 같다
   (그 열의 구역을 가려진 y 순으로, 구역 안은 넣은 순). 높이 밖 엔티티도 그대로 든다.
2. **주 스레드 기다림**: 전역 빌림 구간(옛 주 스레드 코드)은 바쁜 region 의 틱이 끝날 때까지 기다린다. Paper 의 주 스레드는 그 틱을 몸소 돌리므로
   그 코드는 늘 성공한다 — 기다리는 시간도 Paper 에서 그 틱이 걸리는 시간과 같다.
   - 교착 판정은 그대로다(PR 144·751): 상대가 전역 결과를 기다림(GlobalWait)·전역이 쥔 잠금을 기다림·빌려 주기로 못 푸는 고리면 곧바로 포기.
     전역이 기다리는 동안 쥔 region 은 (모니터를 안 쥐었으면) 남에게 빌려 준다.
   - 알아챌 수 없는 고리(표시 없이 전역을 기다리는 region)에 대비해 안전망 한도 `furnace.primaryBorrowWaitMillis`(기본 60초, Paper 감시견·
     `furnace.syncChunkLoadMillis` 와 같은 값)를 둔다. region 스레드의 저절로 열린 구간은 예전처럼 1초(`furnace.regionBorrowWaitMillis`).
   - 1초 넘게 기다리면 `[BORROW]` 경고 한 줄(같은 원인 5초에 한 번) — 운영자가 느린 region 을 알 수 있게.
3. **안 올라온 청크**: 구간 안 `ServerChunkCache#getChunk(…, create=true)`(= `CraftChunk.getHandle`, `Level.getChunk`)는 PR 1303 의
   `RegionBorrow.loadChunkForPrimary` 로 Paper 처럼 그 자리에서 올린다(다리 `ChunkInternals.loadChunkForPrimary`). 구간 밖은 예전처럼 예외.

## 안 바뀐 것
- region 스레드·구간 밖 전역 작업(Paper GlobalRegionScheduler 등 Folia 규칙)은 다른 region 을 기다리지 않는다(PR 382 검토 R1).
- 비동기 스레드는 공개 스냅샷을 기다린다(상한 30초, N2b-3).

## 확인
- 시험: `RegionBorrowTest.theGlobalSectionWaitsOutASlowRegionTick`(1.6초 틱을 기다려 빌림, 못 빌림 0),
  `BukkitWorldStateTest.chunkEntitiesAtAnyHeightAreCheap`(고치기 전 15초로 실패 → 12ms), `NmsSnapshotReadTest.primaryThreadLookupLoadsAnUnloadedChunk`,
  기존 교착 시험(`globalLookupWhileRegionWaitsOnGlobalDoesNotDeadlock`·`globalHoldingPluginLockDoesNotDeadlockWithRegion`·CrossRegionBorrowTest) 통과.
- ItemsAdder 4.0.17 + mineflayer 봇(새 월드, 접속·텔레포트 넷): 작업 실패 70 → 0, 빌림 실패 경고 4 → 0.
