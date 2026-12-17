# Server 레시피 메서드 — Paper 와 같게 맞춘 것과 남은 차이 (2026-12-16)

Server·Bukkit 에 레시피 13개(addRecipe 2·getRecipe·getRecipesFor·recipeIterator·removeRecipe 2·clearRecipes·resetRecipes·updateRecipes·getCraftingRecipe·craftItem 2·craftItemResult 2)와 Paper 원문 레시피 클래스, Paper 의 Craft*Recipe 13개(CraftRecipe·CraftShaped/Shapeless/Furnace/Blasting/Smoking/Campfire/Stonecutting/SmithingTransform/SmithingTrim/Complex·CraftItemCraftResult)를 넣었다. Paper 서버 바이트코드(javap)로 확인해 맞춘 점:

- `craftItemResult(…, Player)` 는 Paper 처럼 제작 창(3×3, 결과 칸)을 만들어 레시피가 없어도 PrepareItemCraftEvent 를 부르고, 처리기가 결과 칸에 둔 값이 결과가 된다.
- 칸은 정확히 9개여야 한다(메시지 포함 Paper 와 같음), 결과 칸 9개는 null 이 아니라 공기, 남는 아이템은 맞춘 입력(빈 줄·열 자름)의 칸 순서를 칸 번호에 그대로 쓰는 Paper 동작을 따른다. 맞는 레시피가 없으면 입력 스택 자신이 남는 아이템이 되는 Paper 동작도 그대로다.
- `getRecipe`·`recipeIterator`·`getRecipesFor` 는 Paper 처럼 Craft*Recipe 객체를 돌려주고, `addRecipe` 는 Paper 처럼 fromBukkitRecipe → addToCraftingManager 순서다.

남은 차이(Paper 와 다름, 서버 기능이 생기면 맞춘다):

1. `doLimitedCrafting` 게임 규칙이 켜진 서버에서 아직 배우지 않은 레시피를 막는 `setRecipeUsed` 검사는 하지 않는다(규칙 기본값은 꺼짐).
2. 접속자 자동 채우기(StackedContents)는 정확 일치 재료를 아이템 종류로만 본다.
3. Craft*Recipe 의 NMS 인자를 받는 생성자(`CraftShapedRecipe(key, result, NMS ShapedRecipe)` 등)는 껍데기가 던지는 몸통이다(Furnace 에는 NMS 레시피 객체가 없다).
