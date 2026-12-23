# 블록 코덱 — 묘목·맹그로브 새싹·층 있는 가마솥 (2026-12-23)

대상: 분류표(`remaining-menu-block-2026-12-23.tsv`)의 C 묶음 4개(`SaplingBlock#codec`, `MangrovePropaguleBlock#codec`, `LayeredCauldronBlock#codec`, `BlockTypes#bootstrap`)와,
같은 필드에 막힌 O 묶음의 `AbstractCauldronBlock#useItemOn`. 코드는 PR 1539 가지(`8c1f02eca`)를, Paper 는 1.21.1 빌드 133 의 바이트코드를 읽었다.

그 가지로 껍데기 jar 를 만들어 막힌 까닭을 확인했다. **막는 것은 필드 둘뿐이다.** 분류표에 적힌 자수정·초 케이크 코덱은 이미 채워졌다. 나머지는 읽기만 했고 실행해 보지 않았다.

## 1. 순서

| 순서 | 부품 | 풀리는 메서드 | 서버를 고치나 |
|---|---|---|---|
| ① | `SaplingBlock.treeGrower` | `SaplingBlock#codec`, `MangrovePropaguleBlock#codec` | 아니오 |
| ② | `AbstractCauldronBlock.interactions` + 상호작용 표 채우기 | `LayeredCauldronBlock#codec`, `AbstractCauldronBlock#useItemOn` | 아니오 |
| ③ | 없음(①②가 되면 저절로) | `BlockTypes#bootstrap` | 아니오 |

한 PR 로 낸다. 이을 수 없는 것은 없다. **②의 두 부분은 나누면 안 된다**(3장의 함정).

## 2. ① 묘목의 나무 종류

`block-core2.spec` 에 한 줄을 더한다. 모델은 같은 파일의 `precipitationType` 줄이다.
`treeGrower:Lnet/minecraft/world/level/block/grower/TreeGrower; => NmsBlockFields.treeGrower pure`

- 값은 블록 정의 인자 `tree`(`param(self, "tree")`). 정의 자료에 묘목마다 이름이 있다(참나무 `oak`, 맹그로브 새싹 `mangrove`).
- 이름 → 객체는 `TreeGrower.CODEC` 으로 읽는다. 껍데기에서 이미 산다. **`TreeGrower.OAK` 같은 정적 상수와 같은 객체**가 나와야 한다. Paper 에서는 `==` 로 견줄 수 있다.
- 모르는 이름이면 다른 필드들처럼 `IllegalStateException` 을 던진다. 조용히 참나무로 바꾸지 않는다.
- `SaplingBlock#advanceTree` 는 이미 서버로 이어져 있어 이 필드를 쓰지 않는다. 필드를 더한 뒤에도 그대로인지 바뀐 메서드 목록에서 확인한다.

## 3. ② 가마솥의 상호작용 표

`interactions:Lnet/minecraft/core/cauldron/CauldronInteraction$InteractionMap; => NmsBlockFields.cauldronInteractions pure`

| 블록 | 정의 인자 | 값 |
|---|---|---|
| `water_cauldron` | `interactions: water` | `CauldronInteraction.WATER` |
| `powder_snow_cauldron` | `interactions: powder_snow` | `CauldronInteraction.POWDER_SNOW` |
| `cauldron` | 없음 | `CauldronInteraction.EMPTY` |
| `lava_cauldron` | 없음 | `CauldronInteraction.LAVA` |

아래 두 블록은 인자가 없으므로 블록 종류로 정한다. Paper 도 그 둘은 생성자에서 상수로 박는다. 이름이 있는 것은 `CauldronInteraction.INTERACTIONS` 에서 꺼내면 상수와 같은 객체다.

### 함정: 필드만 더하면 `useItemOn` 이 조용히 틀린다
이 필드가 생기면 `AbstractCauldronBlock#useItemOn` 의 Paper 몸통이 저절로 산다. 그런데 네 표의 내용은 Paper 가 기동할 때 `CauldronInteraction.bootStrap()` 으로 채우고, 호환 계층에서는 아무도 그것을
부르지 않는다. 그러면 표가 비어 있어서, 던지던 메서드가 **무엇을 들고 눌러도 "할 일 없음"** 을 돌려준다. 던지는 것보다 나쁘다.

그래서 같은 PR 에서 표를 채운다.
- 작은 도우미 클래스의 정적 초기화에서 Paper `bootStrap()` 을 한 번 부른다(껍데기에 복사돼 있다). 다른 스레드는 끝날 때까지 기다리고, 같은 스레드가 다시 들어와도 멈추지 않는다.
- 부르는 곳은 둘이다. 위의 `cauldronInteractions` 와 `InteractionMap#map()`. 뒤엣것이 있어야 `CauldronInteraction.WATER.map()` 을 바로 읽는 플러그인도 채워진 표를 본다.
- `bootStrap()` 안에서도 `map()` 을 부른다. 같은 스레드의 재진입이라 괜찮지만, 도우미가 **초기화 중에 다시 들어온 호출은 그대로 통과**시키는지 시험한다.
- `CauldronInteraction` 의 정적 초기화에서 바로 부르지 않는다. 아이템·블록 초기화와 서로 물려 상수가 `null` 로 굳을 수 있다.
- 플러그인이 `bootStrap()` 을 직접 불러도 같은 열쇠에 다시 넣을 뿐이라 해가 없다.

### 같지 않은 것 하나
플러그인이 `CauldronInteraction.WATER.map().put(아이템, 동작)` 으로 새 동작을 더하면, Paper 에서는 플레이어가 그 아이템으로 가마솥을 눌렀을 때 그 동작이 돈다. Furnace 의 게임은 서버의
`block/types/CauldronInteraction` 표를 보므로 돌지 않는다. 지금도 그렇고 이 PR 로 나빠지지 않는다.
- 고치려면 표를 "바뀐 것을 아는 맵"으로 만들고, 플러그인이 바꾼 적이 있을 때만 서버가 가마솥 클릭에서 그 표에 먼저 묻는다. 바꾼 적이 없으면 `boolean` 하나만 본다.
- 이 묶음에는 넣지 않는다. 쓰는 플러그인이 있는지는 찾아보지 않았다. 남은 차이로 `context-notes` 에 적는다.

## 4. ③ `BlockTypes#bootstrap`

블록 종류 이름마다 코덱을 레지스트리에 넣는다. 껍데기에서 세 코덱만 모자랐으므로 ①②가 되면 산다. Paper 도 기동할 때 한 번만 부르고 플러그인이 부를 일은 없다.
플러그인이 볼 것은 결과인 `BuiltInRegistries.BLOCK_TYPE` 과 `BlockTypes.CODEC` 이다. 둘은 98개 목록에 없고, 레지스트리를 만드는 `BuiltInRegistries` 정적 초기화의 한 줄에 막혀 있다.
③이 되면 그 줄도 풀리는지 막힌 까닭 파일에서 확인하고, 풀리면 같은 PR 에 넣는다. 다른 것이 더 필요하면 남겨 둔다.

## 5. 코덱으로 블록 만들기는 Paper 에서도 안 된다

코덱의 쓰기(블록 → 저장 꼴)는 되고, 읽기(저장 꼴 → 새 블록)는 예외가 난다. 껍데기의 블록 생성자가 늘 던지기 때문이다. Paper 도 기동이 끝난 뒤에는 블록 레지스트리가 잠겨서 새 블록을 만들면
`IllegalStateException` 이 난다. 그러니 이대로 둔다. 시험에서 "읽으면 블록이 나온다"를 기대하지 않는다. 예외 종류가 같은지만 본다.

## 6. 속도

핫 경로가 없다. 서버는 이 필드들을 읽지 않는다. 값은 `pure` 라 블록마다 한 번 만들고 다시 쓴다. 표 채우기는 처음 물을 때 한 번뿐이고 서버 기동에는 더하지 않는다.

## 7. 시험

| 무엇 | 어떻게 |
|---|---|
| 코덱이 있나 | 묘목·맹그로브 새싹·물 가마솥·가루눈 가마솥의 `codec()` 이 `null` 이 아니고 두 번 불러 같은 객체 |
| 값 | 코덱으로 쓴 결과의 `tree`, `interactions`, `precipitation` 이 블록 정의 자료와 같음. 묘목 전부와 가마솥 둘 |
| 같은 객체 | 묘목의 `treeGrower` 가 `TreeGrower` 의 정적 상수와 `==`. 가마솥 넷의 `interactions` 가 표 상수와 `==` |
| 표가 찼나 | 아무것도 부르지 않은 새 껍데기에서 `CauldronInteraction.WATER.map()` 을 먼저 읽기, 가마솥을 먼저 부르기, 두 스레드가 함께 부르기. 셋 다 같은 개수 |
| `useItemOn` | 물 가마솥 + 빈 양동이 → 성공과 빈 가마솥. 맨손 → "할 일 없음". 예전에 던지던 자리에서 조용히 "할 일 없음"이 나오지 않는지가 핵심 |
| Paper 와 같은가 | 비교 플러그인으로 네 표의 아이템 이름 목록과 코덱 출력을 두 서버에서 찍어 비교 |
| 등록 | 빈 레지스트리에 `BlockTypes.bootstrap` → 이름 목록이 Paper 와 같음 |
| 숫자 | 던짐이 C 4개와 `useItemOn` 만큼 줄고, 다른 메서드가 뜻밖에 살아나지 않았는지 목록으로 확인 |
