# 월드 저장 손잡이·차원 타입 나머지 값 (2026-12-17, 레벨 shim 3부)

- `ServerLevel.convertable`·`MinecraftServer.storageSource`(CraftBukkit 공개 필드)는 그 월드의 레벨 폴더(서버 `World.levelRoot`)로 만든 손잡이다.
  기본 세 차원은 주 월드 폴더를 같이 쓰므로 네더 손잡이의 레벨 이름도 주 월드 이름이고, 청크 폴더는 그 아래 `DIM-1`(서버가 쓰는 곳)이다.
- **CraftBukkit 함정:** `LevelStorageAccess#getDimensionPath(key)` 는 인자를 보지 않고 손잡이의 차원 줄기 키(`dimensionType`)로 폴더를 고른다.
  오버월드 손잡이에 `Level.NETHER` 를 줘도 월드 폴더가 나온다 — Paper 와 같다.
- 손잡이는 잠금(session.lock)을 두지 않는다(서버가 쥔다). 그래서 잠금을 확인하는 Paper 몸통(level.dat 읽기·플레이어 저장소·백업·지우기·이름 바꾸기)은 막히고,
  잠금 확인 없이 level.dat 을 쓰는 `saveLevelData`·`restoreLevelDataFromOld` 는 손으로 거절한다(`saveDataTag` 는 `saveLevelData` 에서 거절됨).
- **바닐라 값:** 엔드의 몬스터 스폰 빛은 오버월드처럼 `UniformInt(0, 7)` 이다(고정값은 네더 7 하나뿐). 한 값이면 `ConstantInt`(난수를 쓰지 않음).
