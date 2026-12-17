# 청크의 구조물 보기 (2026-12-17, 레벨 shim 2부)

- **한 일:** NMS `ChunkAccess` 의 구조물 읽기(`getStartForStructure`·`getAllStarts`·`getReferencesForStructure`·`getAllReferences`·`hasAnyStructureReferences`)를
  서버 청크의 시작점·참조(`ChunkStructures`)로 비춘다(새 다리 `ChunkInternals#chunkStructuresNow`, 주인 스레드 — 다른 스레드는 `NmsOwner` 왕복).
  `StructureManager#structureHasPieceAt` 은 서버 조각 상자로 판정하는 손 몸통. 그 위로 Paper `StructureManager` 찾기(getStructureAt·getStructureWithPieceAt·
  startsForStructure·hasAnyStructureAt …)와 `LocationPredicate`·`NaturalSpawner` 의 구조물 판정이 Paper 몸통 그대로 돈다. 던지는 메서드 7,215 → 7,175(−40).
- **쓰기는 거절:** `setStartForStructure`·`addReferenceForStructure` 등은 생성 단계의 일이라 `UnsupportedNmsCall`. 청크에서 읽은 시작점은 다시 놓기(`placeInChunk`)도 거절
  (서버가 불러온 청크의 시작점은 NBT 만 든다 — 놓을 수 있는 시작은 `Structure#generate` 로 얻는다).
- **Paper 와 다른 점:** 시작점 객체를 부를 때마다 새로 만든다(Paper 는 청크가 든 같은 객체). 저장 NBT 에서 `INVALID` 로 적힌 시작점은 빠진다(Paper 는 `INVALID_START` 를 넣는다 —
  찾기 몸통은 `isValid()` 로 거르므로 결과는 같다). 조각 목록(`getPieces`)은 아직 없다(다음 묶음).
- **바닐라 함정(시험으로 확인):** 묻힌 보물은 시작점 상자가 y=90 에서 처음 잰 값으로 고정되고(참조 단계), 놓을 때 조각 상자만 땅속으로 내려간다.
  그래서 바닐라 `getStructureAt(조각 칸)` 은 거짓, `getStructureWithPieceAt(조각 칸)` 은 참이다 — 서버·shim 도 같다(`StructureViewShellTest`).
