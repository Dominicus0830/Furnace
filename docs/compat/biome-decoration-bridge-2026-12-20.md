# 바이옴 장식 다리 설계 (2026-12-20)

레벨 갈래가 남긴 뿌리(`docs/feature-parity/context-notes/2026-12-20-level-shim-roots-part4.md`):
`BiomeGenerationSettings.features·flowerFeatures·featureSet·carvers`(약 86), `PlacedFeature.placement`·"레코드가 아님"(약 70).
막힌 까닭은 "장식 데이터가 호환 계층에 없어 채우면 거짓 parity" 였다. 이 문서는 그 데이터를 어디서 가져오고 무엇이 아직 없는지를 정한다.

## 1. 원칙

- **데이터는 서버 생성기가 실제로 쓰는 것.** 서버 장식(`BiomeFeatureData`)·카버(`OverworldCarvers`)는 내장 1.21.1 JSON
  (`worldgen/1.21.1/worldgen/{biome,placed_feature,configured_feature}`, `worldgen/1.21.1/configured_carver`)을 읽는다.
  새 API `GameRegistries.worldgenJson(registry, id)` 가 그 글을 그대로 넘긴다(`WorldgenIndex.json`). 그래서 shim 이 보여 주는 장식은 서버가 실제로 놓는 장식과 같다.
- **객체는 Paper 객체.** JSON 을 Paper 코덱이 읽은 것과 같은 Paper 객체로 옮긴다(`NmsWorldgenJson`). 코덱(DFU)을 쓰지 않고 Paper 공장 메서드
  (`CountPlacement.of`, `BlockPredicate.matchesBlocks`, `UniformHeight.of`, `new CaveCarverConfiguration(…)` …)를 부른다.
  DFU 는 그것을 쓰는 플러그인이 있을 때만 서버가 붙이므로, 코덱에 기대면 DFU 없는 서버에서 장식 정보가 사라진다.
  기본값(환경 탐색의 allowed_search_condition = 항상 참, noise_offset = 0, 높이 공급자의 inner = 1·plateau = 0, 카버 디버그 설정 …)은 바닐라 코덱과 같다.
- **못 만들면 거짓 값 대신 UnsupportedNmsCall.** Paper 클래스는 전체 껍데기에만 있으므로 값은 처음 읽을 때 만든다(지연 목록·지도).
  껍데기가 없거나 모르는 종류면 그 목록을 읽을 때마다 `UnsupportedNmsCall`(빈 목록으로 답하지 않는다).

## 2. 1단계 (이 PR)

| 대상 | 방법 |
|---|---|
| `PlacedFeature` | 손 shim 을 Paper 와 같은 레코드 `(feature, placement)` 로. 레지스트리 항목의 `placement` 는 서버 JSON 을 옮긴 지연 목록. `place` 는 지금처럼 서버 생성 코드로(T-211). `getFeatures` 는 바닐라대로 설정된 지형지물에 넘긴다. 코덱·`placeWithBiomeCheck`·`placeWithContext` 는 Paper 몸통. |
| 설정된 카버 레지스트리 | `Registries.CONFIGURED_CARVER` + `NmsWorldgen.configuredCarvers()`(처음 읽을 때 채움). 값은 `ConfiguredWorldCarver(WorldCarver.CAVE/NETHER_CAVE/CANYON, 설정)`. 서버 레지스트리 묶음(`RegistryAccess.SERVER`)에도 보인다. |
| `BiomeGenerationSettings` | Paper 칸 넷(`carvers`·`features`·`flowerFeatures`·`featureSet`)과 Paper 생성자. 레지스트리 바이옴의 값은 내장 바이옴 JSON: 장식 단계마다 배치된 지형지물 레지스트리 손잡이 묶음(JSON 순서 그대로), 카버는 단계별 카버 레지스트리 손잡이 묶음(지연 지도). 정의 JSON 이 없는 바이옴(플러그인이 키로만 만든 것)은 서버도 장식하지 않으므로 `EMPTY`. 읽기 메서드(`features`·`getCarvers`·`hasFeature`·`getFlowerFeatures`)·코덱은 Paper 몸통. |
| 기타 | `HolderSet.direct(Function, Collection/…)`(바닐라), `FeatureConfiguration.getFeatures()` 기본(빈 흐름), `IntProvider` 껍데기 하위 클래스용 생성기 생성자. |

정답기: 전체 껍데기 시험 `BiomeDecorationShellTest` — 배치된 지형지물 전부와 카버 4개에 대해, 서버 JSON 을 Paper 코덱으로 푼 객체와
번역기 객체를 같은 Paper 코덱으로 다시 써서 JSON 이 같은지 본다(종류·값·기본값이 하나라도 다르면 다르다). 들판 바이옴의 장식 단계·카버 이름 순서,
`hasFeature`, 꽃 목록이 거짓으로 비지 않는지(`UnsupportedNmsCall`)도 본다.

측정(전체 껍데기 jar, `ShimThrowList`): 던지는 메서드 5,538 → 5,444(−94, 새로 던지는 것 0). 살아난 것의 대부분은 데이터 생성 부트스트랩
(`OverworldBiomes` 36, `PlacementUtils` 7, `EndBiomes`·`NetherBiomes` …)과 `BiomeGenerationSettings` 5·`PlacedFeature` 4·`PlainBuilder.build`·
`FixedBiomeSource`/`CheckerboardColumnBiomeSource.codec`·`FlatLevelGeneratorSettings.adjustGenerationSettings`·`GrassBlock.performBonemeal`.

## 3. 2단계 — 설정된 지형지물의 설정 값 (같은 날 이어서)

바닐라 1.21.1 에서 `FeatureConfiguration#getFeatures` 를 덮는 설정은 셋뿐이다(javap): `RandomFeatureConfiguration`(random_selector),
`SimpleRandomFeatureConfiguration`(simple_random_selector), `RandomBooleanFeatureConfiguration`(random_boolean_selector). 나머지 설정은 모두 빈 하위다
(무작위 조각·식생 조각·뿌리 체계도 하위를 내놓지 않는다). 그래서

| 무엇 | 어떻게 |
|---|---|
| 서버 항목의 설정 값 | `ConfiguredFeature.furnaceServer(종류, 설정 공급자, leaf)`: 무작위 조각 셋(`flower`·`no_bonemeal_flower`·`random_patch`)과 선택기 셋은 처음 읽을 때 서버 JSON 을 Paper 설정으로(`NmsWorldgenJson.featureConfig` — 코덱 이름·기본값 128/7/3 그대로) |
| `getFeatures` | 설정이 있으면 바닐라(자기 + 설정의 하위). 설정을 옮기지 않는 종류는 바닐라에서 하위가 없는 설정이라 자기 하나. 설정이 null 인 플러그인 객체만 `UnsupportedNmsCall` |
| `getFlowerFeatures` | 위로 Paper 몸통 그대로 — 들판은 `flower_plain` 하나 |
| 바로 적은 하위 지형지물 놓기 | 번역기가 만든 객체 → JSON 글을 약한 열쇠 표(`NmsWorldgen.inlineJson`)에 둔다. `PlacedFeature/ConfiguredFeature#place` 가 이름이 없으면 그 글을 `placeNow` 에 넘기고, 서버(`LiveFeatures`)는 "{" 로 시작하는 id 를 JSON 으로 푼다(`BiomeFeatureData.placedFeatureFromJson`·`configuredFeatureFromJson`) |
| `GrassBlock.performBonemeal` | Paper 몸통 그대로: 8번에 1번 꽃 목록 첫째의 무작위 조각 하위 → 위 길로 서버가 놓는다 |

정답기(`BiomeDecorationShellTest`): 설정된 지형지물 전부의 `getFeatures` 차례를 JSON 에서 바닐라 규칙으로 센 것과, 무작위 조각 설정 값·하위 배치 조건을
JSON(배치 조건은 Paper 코덱으로 다시 쓴 것)과, 들판 꽃 목록을 견주고, Paper 뼛가루 몸통이 풀 위에 꽃을 피우는지 본다. 바로 적은 JSON 놓기는 일반 시험
`NmsFeaturePlaceTest#inlineFeatureJsonIsPlacedByTheServer`.

같이 고친 것: `NmsFeatures` 가 레벨의 `ensureCanWrite`·`blockUpdated`·`addFreshEntity` 정의 클래스를 `Class#getMethod` 로 찾았는데, 전체 껍데기
`ServerLevel` 은 메서드 전부를 반사하다 서명 속 Paper 의존(`alternate.current.wire.WireHandler`)이 없어 `NoClassDefFoundError` — 서버 레벨에 NMS 로
지형지물을 놓는 길이 실서버(전체 껍데기)에서 늘 깨졌다. 클래스마다 `getDeclaredMethod`, 걸리면 클래스 파일(ASM)에서 이름·서술자로 찾는다.

## 3-1. 3단계 — 나머지 설정 값 (같은 날 이어서)

실험: 서버 설정된 지형지물 JSON 전부를 Paper 의 `ConfiguredFeature.DIRECT_CODEC` 으로 전체 껍데기에서 풀어 보니 화석(처리 목록 레지스트리가 없었다) 하나만
빼고 모두 풀렸다. 화석은 처리 목록 레지스트리를 채워 풀린다(아래 표). 서버 JSON 은 Paper 가 같은 코덱으로 읽는 데이터 팩 그대로라, 남은 종류(나무 줄기·잎·뿌리 배치기, 장식기, 블록 상태 공급자, 광석
규칙 등 수십 가지)를 손으로 옮기는 대신 **Paper 의 설정 코덱으로 푼다**(`NmsFeatureCodecs.decodeConfig` — 그 종류의 `Feature#configuredCodec`).

| 무엇 | 어떻게 |
|---|---|
| 지형지물 종류 객체 | `Feature.byType` 이 전체 껍데기의 Paper 레지스트리(`BuiltInRegistries.FEATURE`) 객체를 준다 — 전에는 서버 항목의 종류가 `Feature.ORE` 등과 다른 객체라 `==` 가 틀렸다. 레지스트리가 없으면(일반 시험·코덱 라이브러리 없는 서버 — Paper 상수도 null) 이름만 아는 객체 |
| 나머지 설정 값 | DataFixerUpper 가 붙은 서버: Paper 코덱. 없으면 `config()` 가 `UnsupportedNmsCall`(전에는 null). `getFeatures` 는 선택기 셋이 아니면 설정을 읽지 않는다 |
| 처리 목록 레지스트리 | `worldgen/processor_list`: 서버 내장 JSON(`GameRegistries.worldgenJson`, 서버 `WorldgenIndex` 에 폴더 추가)을 Paper `StructureProcessorType.DIRECT_CODEC` 으로(`NmsWorldgen.processorLists`, 처음 읽을 때). 이름 목록은 늘, 값은 코덱 라이브러리가 있을 때 |
| 서버가 이름을 모르는 지형지물 놓기 | 코덱으로 푼 설정 속 하위 지형지물·플러그인이 만든 객체: Paper 코덱(`DIRECT_CODEC`)으로 JSON 을 써서 서버에 넘긴다(`NmsWorldgen.inlineJson`). 쓸 수 없는 것(레지스트리 밖 종류)은 전처럼 `UnsupportedNmsCall` |

정답기(`BiomeDecorationShellTest` 8번): 설정된 지형지물 전부에서 종류 객체가 Paper 레지스트리의 것과 같고, 설정을 Paper 코덱으로 다시 쓴 JSON 이 서버
JSON 을 Paper 코덱으로 푼 것과 같다(화석 포함). 처리 목록 전부도 같고, 화석의 처리 목록 손잡이는 레지스트리 값이다. 이끼 조각의 하위 지형지물·플러그인이 만든 철광석이 서버에 넘길 JSON 으로 써진다.

남은 것: 코덱 라이브러리 없는 서버의 나머지 설정 값, 플러그인 고유 지형지물 종류 놓기.

## 4. 함정

- 손 shim(`src/main`)에 Paper 칸을 선언하면 전체 껍데기가 나머지 Paper 몸통을 붙인다 — 칸이 없으면 "field missing" 으로 그 칸을 읽는 몸통이 모두 던진다.
- 손 코드는 전체 껍데기에만 있는 형식을 이름으로 못 쓴다 → `src/shimspec/levelgen-decoration.spec` 의 `ref` 줄. 손 상위 클래스(`IntProvider`)를 가진 `ref`
  하위 클래스는 생성기 생성자(`ShimCtor`)와 추상 메서드 줄이 필요하다.
- 서명 관문은 바닐라 서술자를 본다: `HolderSet.direct(Function, Collection)`(List 아님).
