# 월드 저장 손잡이·차원 타입 나머지 값 (2026-12-17, 레벨 shim 3부)

- `ServerLevel.convertable`·`MinecraftServer.storageSource`(CraftBukkit 공개 필드)는 그 월드의 레벨 폴더(서버 `World.levelRoot`)로 만든 손잡이다.
  기본 세 차원은 주 월드 폴더를 같이 쓰므로 네더 손잡이의 레벨 이름도 주 월드 이름이고, 청크 폴더는 그 아래 `DIM-1`(서버가 쓰는 곳)이다.
- **CraftBukkit 함정:** `LevelStorageAccess#getDimensionPath(key)` 는 인자를 보지 않고 손잡이의 차원 줄기 키(`dimensionType`)로 폴더를 고른다.
  오버월드 손잡이에 `Level.NETHER` 를 줘도 월드 폴더가 나온다 — Paper 와 같다.
- 손잡이는 잠금(session.lock)을 두지 않는다(서버가 쥔다). 그래서 잠금을 확인하는 Paper 몸통(level.dat 읽기·플레이어 저장소·백업·지우기·이름 바꾸기)은 막히고,
  잠금 확인 없이 level.dat 을 쓰는 `saveLevelData`·`restoreLevelDataFromOld` 는 손으로 거절한다(`saveDataTag` 는 `saveLevelData` 에서 거절됨).
- **바닐라 값:** 엔드의 몬스터 스폰 빛은 오버월드처럼 `UniformInt(0, 7)` 이다(고정값은 네더 7 하나뿐). 한 값이면 `ConstantInt`(난수를 쓰지 않음).

## 차원 저장 데이터(DimensionDataStorage)

- 플러그인 저장 데이터는 Paper 처럼 레벨의 `getDataStorage()` 캐시에 두고, **서버가 그 차원의 저장 데이터를 쓰는 차례**(서버 `World.flushAll` 의
  습격·명령 저장소·강제 청크 저장 자리 — 자동 저장·/save-all·월드 저장·내리기·종료가 모두 지난다)에 `<차원 폴더>/data/<이름>.dat` 로 쓴다
  (새 다리 `ChunkInternals#onSavedDataSave`). 파일 쓰는 곳은 하나다.
- 서버가 주인인 이름(raids·raids_end·idcounts·map_*·scoreboard·command_storage_*·random_sequences·chunks·furnace_*)은 서버 객체와 모양이 달라
  같은 객체를 줄 수 없다 — 읽기·쓰기 모두 거절한다(두 곳이 같은 파일을 쓰지 않게). 그래서 이 이름을 쓰는 Paper 몸통(점수판 읽기·forceload 목록·
  명령 저장소)은 이제 필드 없음 대신 이 거절로 멈춘다.
- 호환 계층에는 저장 데이터 자료 고침 표가 없다 → 지금 판(3955) 이상 파일만 읽는다(같은 판이면 바닐라 고침도 아무 일을 안 한다). 옛 판 파일은
  읽지 않고 그 이름을 막아 새로 만들어 덮어쓰지 않는다.
- **함정:** 전체 껍데기에서 NBT 이진 읽기(`CompoundTag.TYPE` = Paper `CompoundTag$1.load`)는 `CrashReport.details` 뿌리로 아직 막혀 있다(PR 1027 이 고친다).
  그래서 시험은 쓰기를 전체 껍데기에서, 읽기를 일반 시험(`NmsDimensionDataStorageTest`)에서 본다.
