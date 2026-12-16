# Server 레시피 메서드 — Paper 와 다른 점 (2026-12-16)

Server·Bukkit 에 레시피 13개(addRecipe 2·getRecipe·getRecipesFor·recipeIterator·removeRecipe 2·clearRecipes·resetRecipes·updateRecipes·getCraftingRecipe·craftItem 2·craftItemResult 2)와 Paper 원문 레시피 클래스(ShapedRecipe 등 15개)를 넣었다. 서버 쪽은 Furnace API 에 정확 일치 재료(`RecipeChoice.Exact`)·`Recipe.SmithingTrim`·`registerPermanent`·`clear/reset/resend`·`findCrafting` 를 더했다.

Paper 와 다른 점(코디네이터·도미니코 확인 필요):

1. `craftItem(…, Player)`·`craftItemResult(…, Player)` 는 PrepareItemCraftEvent 를 부르지 않는다. 그 이벤트는 제작 창(메뉴)이 있어야 하는데 창 없이 부르는 길이 서버에 없다. 가짜 제작 메뉴를 서버에 여는 틀이 생기면 맞춘다.
2. 돌려주는 레시피 객체는 Paper 의 `CraftShapedRecipe` 같은 Craft 클래스가 아니라 평범한 `ShapedRecipe` 등이다(`instanceof ShapedRecipe` 는 같다). 갑옷 염색 같은 특수 레시피는 `CompatRecipes.Special`(ComplexRecipe).
3. `MaterialChoice(Tag)` 는 올릴 때 아이템 목록으로 펴진다(Paper 도 같다). 서버에 올라 있는 태그 재료를 되돌려 받을 때는 태그 안의 아이템 목록 MaterialChoice 가 된다.
4. 정확 일치 재료는 클라이언트 레시피 북에는 같은 종류의 아이템으로 보인다(Paper 와 같다). 자동 채우기(StackedContents)는 종류만 본다.
5. `addRecipe` 는 플러그인이 꺼져도 남는다(Paper 와 같게 소유자 없는 등록). 재시작하면 사라진다(Paper 도 같다).
