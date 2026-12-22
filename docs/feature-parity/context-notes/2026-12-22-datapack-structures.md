# 데이터 팩 구조물 생성 — 2026-12-22

생성기가 구조물·세트·조각 풀·처리 목록·바이옴/구조물 태그·모양(.nbt)을 모두 내장 자료(classpath `worldgen/1.21.1`)에서만 읽었다. `WorldgenPacks` 가 그 위에 팩을 겹친다.

## 구조
- `WorldgenPacks`: 바닐라 팩이 아닌 팩의 JSON 을 시작 때 한 번 고정한다(바닐라 worldgen 레지스트리와 같이 `/reload` 로 안 바뀜). 바닐라 몫은 계속 내장 자료가 채우므로 겹칠 팩이 없으면 읽는 길이 전과 같다. `/reload` 때는 태그만 다시 읽는다(`biomes()` 는 살아 있는 집합).
- 생성기(`StructureEngine`)는 만들어질 때의 `WorldgenPacks.current()` 를 잡는다. 그래서 `FurnaceMain` 에서 데이터 팩을 오버월드 생성기보다 **먼저** 읽는다.
- 모양은 월드의 `TemplateManager` 를 같이 쓴다(generated → 팩 → 내장). `World.worldDir(..)` 이 붙인다. 저장소가 바뀌면 `TemplateManager.epoch()` 가 커져 엔진 캐시를 버린다. 저장소의 템플릿은 구조물 블록 저장이 제자리에서 고치므로 엔진은 `snapshot()` 을 쓴다.

## 바닐라 대조·함정
- 레지스트리 번호 순서는 파일 위치 순이다: 경로(`.json` 포함) 먼저, 그다음 이름공간. 구조물 번호가 장식 난수(`setFeatureSeed(seed, 번호, 단계)`)에 들어가서, 팩 구조물이 앞에 끼면 같은 단계의 뒤 구조물 난수가 바뀐다. 바닐라도 같다.
- 바닐라 구조물을 끄는 흔한 방법은 `structure_set` 을 빈 목록으로 덮는 것이다. 빈 세트를 지우면 안 된다 — 다른 세트의 `exclusion_zone` 이 그 배치를 본다(전초기지 → 마을).
- `ListPoolElement` 안쪽 요소는 목록의 projection 을 따른다. 내장 풀은 안팎이 모두 같아 결과가 안 바뀐다.
- 팩 JSON 은 형식 이름에 `minecraft:` 를 뺄 수 있다. 읽을 때 채우되 블록 상태 `Properties` 안의 `type`(반 블록 등)은 건드리지 않는다.
- `capped` 처리의 limit 이 상수면 난수를 쓰지 않고, 최소·최대가 같은 uniform 은 한 번 쓴다.
- 이 서버는 이웃의 구조물 시작점을 저장된 것에서 읽지 않고 다시 계산한다. 팩이 있을 때만, 시작 청크가 디스크에 있으면 저장된 시작점 id 로 거른다(`StructureEngine.keepStored`). `/locate` 도 같다.
- 광석이 바꿀 블록 태그가 비면 아무것도 바꾸지 않아야 하는데, 전에는 빈 목록을 "무엇이든"으로 읽어 물·공기·구조물 블록까지 광석이 됐다(팩이 `stone_ore_replaceables` 를 비우면 나던 결함, 가짜 바닐라 루트 시험에서 드러남). `OreFeature.Target` 이 둘을 나눈다.
- 구조물 템플릿 속 사용자 블록(공개 API)은 `FeatureWorldView.generating()` 이 받아 추가 코드 없이 따라온다.

## 한계(가정·미구현)
- 팩의 바이옴·바닐라 지형지물 덮어쓰기·노이즈 설정은 읽지 않는다. 조각 풀이 쓰는 지형지물은 내장에 없는 이름만 팩에서 읽는다. 풀 안에 바로 적은 placed feature 는 받지 않는다(그 풀을 뺀다).
- 바로 적은(이름 없는) 구조물을 세트에 넣은 것은 받지 않는다. 바로 적은 시작 풀·fallback 풀은 된다.
- 저장된 옛 시작점의 조각을 NBT 에서 되살리지 않는다. 팩이 바닐라 세트를 덮어 자리가 바뀌면 옛 구조물의 새 땅 쪽이 이어지지 않는다.
- `server.properties` 의 `generator-settings` 는 팩을 읽기 전에 해석해, 새 평지 월드의 `structure_overrides` 에 팩 세트를 적으면 모르는 이름으로 친다(필드가 없는 것 = 전부). `level.dat` 에 적힌 것은 된다.
- 규칙 처리의 블록 태그는 풀을 처음 읽을 때 고정된다(바닐라는 `/reload` 를 따라간다). 내장 자료도 전부터 같다.
- Mojang 바이트코드로 다시 대조하지 않은 것: `HeightProvider` 의 biased·very_biased·trapezoid 난수 순서(기존 `PlacementModifier` 구현과 바닐라 식 기준).

시험: `DatapackStructuresTest`, `HeightProviderTest`, `OreFeatureTest`.
