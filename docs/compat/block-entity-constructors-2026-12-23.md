# 플러그인이 `new` 로 만드는 화로·셜커 상자 (2026-12-23)

## 채운 생성자
- `AbstractFurnaceBlockEntity(BlockEntityType, BlockPos, BlockState, RecipeType)` — 플러그인의 하위 클래스가 부른다. 받은 레시피 종류를 객체가 든다
  (`recipeType`·`quickCheck` 읽기가 그것을 쓴다). 세 인자 길로 만든 것은 전처럼 클래스(용광로·훈연기·화로)로 정한다.
- `ShulkerBoxBlockEntity(DyeColor, BlockPos, BlockState)` — 색은 블록 상태와 상관없이 받은 값(null 은 물들이지 않은 것).

두 값 모두 객체의 딸린 값(`BlockEntity#furnaceOwn`)이다. 나머지 처음 값(칸 3·27개, 창 숫자 0, 굽는 속도 1.0, 쓴 레시피 빔, 뚜껑 닫힘)은 월드 밖 블록 엔티티의
처음 값이 이미 Paper 와 같다. 껍데기에 없는 Paper 필드 `maxStack`·`transaction` 은 전처럼 없다.

## Paper 와 견준 방법
Paper 1.21.1 빌드 133 서버 jar 를 `Bootstrap.bootStrap()` 한 뒤 같은 객체를 `new` 로 만들어 필드와 `saveWithoutMetadata`·`loadWithComponents` 결과를 찍었다.
`ShimBlockEntityStateProbe#constructors` 의 기댓값이 그 값이다. Paper 의 결과:

| 객체 | 처음 저장 | 값 |
|---|---|---|
| 화로 하위 클래스(레시피 BLASTING) | `{BurnTime:0s,CookTime:0s,CookTimeTotal:0s,Items:[],Paper.CookSpeedMultiplier:1.0d,RecipesUsed:{}}` | 숫자 0, 칸 3개 빔 |
| 셜커(RED, 기본 상자 상태) | `{}` | 색 red, 칸 27개 빔, CLOSED |
| 셜커(null, 빨간 상자 상태) | `{}` | 색 null |

## Paper 와 다른 점(이 일 전부터)
- 굽는 속도가 1.0 이면 `Paper.CookSpeedMultiplier` 를 저장하지 않는다(서버 `FurnaceBlockEntity` 가 바닐라 저장물과 같게 두려고 고른 것, 놓인 화로도 같다).
- 색을 따로 준 셜커 상자를 월드에 놓으면(`addAndRegisterBlockEntity`) 그 뒤 색은 서버가 블록에서 정한다. Paper 는 객체의 색을 계속 든다. 저장물에는 어느 쪽도 색이 없다.
