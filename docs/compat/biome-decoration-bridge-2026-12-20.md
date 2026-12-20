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

## 3. 아직 없는 것 (2단계 — 설정된 지형지물의 설정 값)

레지스트리의 설정된 지형지물은 지금도 설정(`config()`)이 null 이다(종류만 안다). 그래서

- `ConfiguredFeature.getFeatures()`(→ `PlacedFeature.getFeatures`, `BiomeGenerationSettings.getFlowerFeatures`)는 `UnsupportedNmsCall`.
  빈 하위로 답하면 바이옴 꽃 목록이 거짓으로 빈다.
- `GrassBlock.performBonemeal` 은 8번에 7번(풀 장식, 레지스트리의 `grass_bonemeal` → 서버 배치)은 되고, 1번(바이옴 꽃)은 꽃 목록에서 `UnsupportedNmsCall`.

2단계 계획: 하위 지형지물이 있는 설정(무작위 조각 `random_patch`·`flower`·`no_bonemeal_flower`, `random_selector`, `simple_random_selector`,
`random_boolean_selector`, 식생 조각, 뿌리 체계)부터 같은 번역기 방식으로 Paper 설정 객체를 만들고, JSON 안에 바로 적은(이름 없는) 배치된 지형지물의
`place` 를 서버가 JSON 으로 받아 놓게 한다(지금 서버 `placeNow` 는 레지스트리 이름만 받는다). 나무·광석 등 나머지 설정은 그다음(블록 상태 공급자·
나무 줄기/잎 배치기·장식기까지 같은 방식).

## 4. 함정

- 손 shim(`src/main`)에 Paper 칸을 선언하면 전체 껍데기가 나머지 Paper 몸통을 붙인다 — 칸이 없으면 "field missing" 으로 그 칸을 읽는 몸통이 모두 던진다.
- 손 코드는 전체 껍데기에만 있는 형식을 이름으로 못 쓴다 → `src/shimspec/levelgen-decoration.spec` 의 `ref` 줄. 손 상위 클래스(`IntProvider`)를 가진 `ref`
  하위 클래스는 생성기 생성자(`ShimCtor`)와 추상 메서드 줄이 필요하다.
- 서명 관문은 바닐라 서술자를 본다: `HolderSet.direct(Function, Collection)`(List 아님).
