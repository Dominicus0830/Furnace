# 1.21.3 조합법·전리품 묶음 (2026-12-25)

## 바닐라 1.21.3 에서 달라진 모양
- 조합법 표시는 서버가 만들어 보낸다. `RecipeDisplay`(5종)·`SlotDisplay`(8종) 레지스트리 번호, 조합법 책 분류 13개.
  Furnace 는 `recipe/RecipeDisplays` 가 조합법 하나에서 표시를 만든다. 지도 확장만 예외 모양이다.
- `update_recipes` 는 조합법 목록이 아니라 "재료가 될 수 있는 아이템 모음"과 석재 절단기 선택지다.
- 클라이언트는 조합법 id 대신 표시 번호(VarInt)를 보낸다(놓기·본 조합법). 책은 add/remove/settings 세 패킷이다.
- 재료(Ingredient)는 비어 있을 수 없고 공기를 담을 수 없다. 빈 칸은 `Optional` 로 따로 표현한다.

## 함정
- 대장장이 변환의 결과 패치 덮어쓰기와 화로·용광로·훈연기의 조합법 책 놓기는 1.21.1 에도 틀려 있었다(기준 브랜치에는 아직).
- `/reload` 뒤에는 `update_recipes` 다음에 조합법 책을 다시 보낸다(Paper 와 같은 순서).
- `ServerRecipeBook` 의 known·highlight 는 1.21.3 에서 identity 해시라 보내는 순서가 실행마다 다르다. 순서를 맞출 것이 없다.
  `StackedContents` 의 동률 재료 고르기도 같다.
- 고고학·금고 전리품 문맥에 `TOOL` 이 새로 들어갔다. 기본 표는 쓰지 않는다(데이터 팩의 `match_tool` 만). 넘기는 쪽은 블록 묶음 몫이다.
- 양털 깎기는 `shearing/sheep` 표 하나가 색·깎임 조건으로 색별 표를 부른다. `level.giftLoot("minecraft:shearing/sheep", ...)` 로 된다.
- 전리품·발전 과제의 기능 깃발 거르기(꺼진 아이템의 조합법·표시 빼기)는 옮기지 않았다. 기본 자료와 기본 깃발에서는 차이가 없다.

## 확인하는 법
- 정답 파일은 1.21.3 바닐라 서버 jar 에서 뽑았다(`VanillaRecipesTest` 의 sha256 은 바닐라 `update_recipes` 바이트).
- mineflayer 1.21.3 의 패킷 이름: `declare_recipes`(update_recipes), `craft_recipe_request`(place_recipe),
  `craft_recipe_response`(place_ghost_recipe). `recipe_book_remove` 의 칸 이름은 `recipeIds`.
- 소스 실행 jar 로 접속 시험할 때는 `-Dfurnace.vanillaJar=<1.21.3 server.jar>` 가 있어야 조합법이 읽힌다.
