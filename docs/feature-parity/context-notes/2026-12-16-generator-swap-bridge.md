# 생성기 바꿔 끼우기 다리 (2026-12-16, Terra 3·4단계)

설계: `docs/feature-parity/compat-nms-generator-swap-design-2026-12-16.md`.

## 무엇
Paper 에서 Terra 는 WorldInitEvent 때 `ChunkMap.worldGenContext` 를 리플렉션으로 바꿔 자기 NMS `ChunkGenerator` 하위 클래스
(`NMSChunkGeneratorDelegate`)를 끼운다. 그 생성기는 미리 받아 둔 원래 생성기(`getChunkSource().getGenerator()`)의 메서드를
단계마다 부른다(노이즈 → 원래 + beard, 지표·동굴 → 없음, 장식·몹 → 원래).

## 어떻게
- 서버: `GeneratorInternals`(api.internal) ↔ `ReplacedGenerator`(서버 핵심) — `NoiseWorldSource.generatorOverride`. 단계마다 바뀐 생성기를
  부르고 "원래 단계" 를 `Runnable` 로 건넨다. 바이옴·기준 높이·기준 기둥도 바뀐 생성기 값. 구조물 위치 계산은 원래 생성기(바닐라도 레벨을 만들 때 정함).
- 호환: `ChunkMap.worldGenContext`(Paper 처럼 `public final`, 레벨 만들 때 채움), `ServerChunkCache.getGenerator()` = 생성 문맥의 생성기
  (Paper 와 같다 — 바꾼 뒤엔 바꾼 생성기), 원래 생성기는 `ChunkMap.furnaceNativeGenerator()`.
  WorldInitEvent 를 보낸 뒤(`Compat.revealWorldsAfterStartup`·`Mappings` 의 처리기 뒤 걸개) `NmsGeneratorSwap.afterWorldInit` 이 바뀐 것을 알아보고 끼운다.
- 원래 생성기(`NoiseBasedChunkGenerator` 손 조각)의 단계 메서드는 `NmsGeneratorSwap.nativeStep` — 서버가 그 단계로 바뀐 생성기를 부르는 동안(스레드 지역 묶음)만
  서버의 원래 단계를 돌린다. 그 밖의 때는 UnsupportedNmsCall.
- 생성 중 청크 `NmsStageChunk`(ProtoChunk 하위, 서버 청크 보기가 아닌 가벼운 생성자) — 블록·바이옴을 서버 단계 청크에 바로 읽고 쓴다.
- `Beardifier.forStructuresInChunk` 는 연결 줄(0-other.links) → `NmsBeardifier`(Paper Beardifier 하위, compute 만 서버 값).
  `Beardifier`·`WorldGenRegion` 은 손 참조 틀(@NmsShellRef), `WorldGenContext`·`NoiseColumn` 등은 명세 ref 줄(`worldgen-swap.spec`).
- `ChunkGenerator`·`BiomeSource` 는 `@NmsInheritable`. 추상 단계 메서드 9개는 명세 이름 줄(level-chunk.spec), 세 구체 조각이 구현.

## 함정
- 손 참조 틀의 상위 형식은 껍데기와 같아야 한다(ShellRefChecks): Beardifier 는 `DensityFunctions$BeardifierOrMarker` ref 줄이 있어야 컴파일된다.
- 명세 ref 레코드 성분 이름은 접근자와 겹쳐 서술자를 적어야 한다(`level()Lnet/...;`).
- 컴파일 틀 열거형(`GenerationStep$Carving`)엔 상수가 없다 — 실행 때 `Enum.valueOf` 로 꺼낸다.
- `possibleBiomes()` 는 껍데기의 몸통 복사라 손으로 덮으면 채움 수가 준다 — 호환 코드는 `furnacePossibleBiomes()` 를 부른다.
- `GeneratorInternals.installed` 는 노이즈 생성기가 아닌 월드에서 던지면 안 된다(WorldInit 마다 불림 — 평지 시험 월드가 깨졌다).

## 가정(설계 6장)
바뀐 생성기에 `WorldGenRegion`·`Blender`·`BiomeManager`·기후 표본기는 null, 구조물 관리자·난수 상태는 서버 레벨 것을 건넨다.
