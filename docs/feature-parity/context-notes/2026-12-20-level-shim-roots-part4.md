# 레벨 shim 뿌리 4부 (2026-12-20)

- 기준(막힘 전부 패치 조건, b8e92fccc): 동작 50,790/56,398, 던짐 5,608. 이 묶음 뒤 던짐 5,603(−5).
- 채운 것: `GameType.getLongDisplayName/getShortDisplayName`(바닐라 translatable "gameMode.<이름>" / "selectWorld.gameMode.<이름>", 바이트코드로 순서 확인), `Level.getBlockRandomPos`·`nextSubTickCount`(Paper 필드 randValue·subTickCount), `Level.getChunkEntities`(올라온 청크만, 안 올리고 빈 배열).
- 남은 레벨 뿌리를 살펴본 결과(손대지 않은 까닭):
  - `MapItemSavedData.carriedBy` 계열(약 70): 서버 쪽에 표식 쓰기 다리가 없어 Paper 몸통만 복사하면 쓰기가 서버에 안 닿는 거짓 동작이 된다. 먼저 `mapDecorations` 의 쓰기 다리가 필요.
  - `BiomeGenerationSettings.featureSet`(57)·`PlacedFeature`(29): 장식 데이터가 서버에 없어 거짓 parity 위험.
  - `LightEngine.*`·starlight 접근자: Furnace 빛 저장과 모양이 달라 껍데기만 늘어난다. SWMRNibbleArray 는 껍데기 세계에 없음.
  - `Level#explode` 8개 오버로드: 서버는 `createExplosionNow` 만 있고 Explosion 객체(toBlow 목록)를 돌려주지 못한다. 서버가 터진 칸 목록을 돌려주는 다리를 먼저 만들 것.
  - `ProtoChunk`·`ImposterProtoChunk`: Furnace 는 생성 중 청크를 플러그인에 보이지 않는다(채워도 아무도 안 부른다).
- 시험: `LevelBitsShellTest`(전체 껍데기, 청크 엔티티는 region 스레드에서 불러야 함).
