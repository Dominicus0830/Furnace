# Feature·Structure 바닐라 생성자 (2026-12-16, 레벨 shim 갈래)

- 효과 순 뿌리 1·2위(`Feature.configuredCodec`·`Structure.settings`)를 풀었다: 손 shim 이 바닐라 생성자 `Feature(Codec)`·`Structure(StructureSettings)` 와 필드를 갖는다.
  - `Feature(Codec)`: `configuredCodec = codec.fieldOf("config").xmap(cfg -> new ConfiguredFeature(this, cfg), ConfiguredFeature::config)` (Paper 바이트코드와 같음). 레지스트리 밖 객체라 종류 id 는 null.
  - `Structure(StructureSettings)`: 설정 필드 하나. 중첩 레코드 `Structure$StructureSettings` 를 만들려면 바깥 클래스가 조각(`src/shims/java`)이어야 해서 `Structure` 를 `src/main` 에서 조각으로 옮기고 spec 에 `class` 줄 셋(Structure·StructureSettings + 레코드 성분 형식 둘은 `ref`)을 더했다.
  - DFU 대역(`src/dfu`)에 `Codec.fieldOf`·`MapCodec.xmap` 선언만 추가(컴파일 전용, 실행은 진짜 DFU).
- `ServerLevel.hasPhysicsEvent = true`: Paper 는 틱마다 BlockPhysicsEvent 구독자 유무로 정하는 최적화 표지다(MinecraftServer). 구독자가 없을 때 이벤트를 불러도 관측이 같으므로 늘 참.
- 측정(클라우드 재현, T-263 기준): 살아 있음 45,797 → 45,971, 던짐 9,105 → 8,984(분모 +53: 새 레코드 클래스).
- 함정: `Level.captureDrops`·`preventPoiUpdated`·`pvpMode` 같은 Paper 가 더한 필드는 평범한 칸이 아니라 동작을 거는 표지라, 껍데기가 그 칸을 보고 반응하는 연결 없이 칸만 두면 거짓 parity 가 된다 — 건드리지 않았다.

## 추가(같은 날)
- `BiomeSource()` 바닐라 생성자 + `possibleBiomes`(처음 부를 때 `collectPossibleBiomes()` 를 모아 고정, Guava memoize 와 같은 한 번 계산). `collectPossibleBiomes` 는 spec 이름 줄로 추상 선언을 손 조각에 보이게 했고, 월드에 묶인 원천(`ChunkGenerator.getBiomeSource`)은 구현이 없어 UnsupportedNmsCall(전과 같이 정직하게 거절).
- `Level.profiler`: 프로파일링이 꺼진 바닐라 서버가 돌려주는 `InactiveProfiler.INSTANCE` 를 주는 공급자(Furnace 는 /debug profile 없음).
- 측정: 살아 있음 45,971 → 46,032, 던짐 8,984 → 8,936.
