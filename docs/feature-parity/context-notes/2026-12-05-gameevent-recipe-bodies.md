# GameEvent 바닐라 몸통 · 조합법 상위 Paper 클래스 (12-05)

## GameEvent
Paper GameEvent.register 는 `PaperRegistryListenerManager.INSTANCE.registerForHolderWithListeners(...)`(플러그인 레지스트리 이벤트, shim 세계 밖 — 초기화 덫)로
등록해 게임 이벤트 상수 60개와 그것을 쓰는 메서드(레벨 gameEvent 부르는 곳 등)가 막혀 있었다. 바닐라와 멤버가 같고 다른 것은 등록 경로뿐이라
(듣는 플러그인이 없으면 Paper 결과 = 바닐라 Registry.registerForHolder) 클래스째 바닐라 몸통(BodyCopies.VANILLA_BODIED — 이제 "/" 로 안 끝나는 줄은 그 클래스와 안쪽 클래스만).
정답기: game_event 레지스트리 60개 바닐라와 같음(완전 레지스트리 43 → 44). 메서드 +69.

## RecipeBookExactChoiceRecipe
ShapedRecipe·ShapelessRecipe·AbstractCookingRecipe 등의 Paper 상위 클래스(io.papermc — 범위 밖이라 값 없는 인스턴스 필드 때문에 초기화 덫)였다.
몸통은 필드 하나와 NMS 호출뿐인 순수 계산이라 BodyCopies.PAPER_PURE 로 NMS 범위로 만들고(FullShells.select) 몸통을 옮긴다 → 조합법 생성자·matches·assemble 등 +68.
