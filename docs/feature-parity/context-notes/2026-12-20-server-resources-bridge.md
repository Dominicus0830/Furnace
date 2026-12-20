# 2026-12-20 MinecraftServer.resources 다리 (레시피·발전 과제·자원 관리자)

- `MinecraftServer.resources`(Paper 공개 칸, 뿌리 32)는 리다이렉트 `NmsServerResources.resources` — `ReloadableResources(NmsResourceManager, ReloadableServerResources)`.
  서버 자원 관리자가 바뀌면(데이터 팩 다시 읽기) 새 레코드·새 묶음(바닐라와 같다), 그 사이에는 같은 객체.
- `ReloadableServerResources` 는 손 조각(`class` 줄): Paper 생성자는 private 이고 몸통이 명령 트리를 새로 만들어(PaperCommands 정적 초기화 덫) 하위 클래스로 못 만든다.
  `commands` 칸·getCommands 는 서버 명령 트리 거울(NmsCommands), 함수 라이브러리는 NmsFunctions 관리자와 같은 객체, fullRegistries 는 MinecraftServer#reloadableRegistries.
- 레시피(`NmsRecipeManager`)·발전 과제(`NmsAdvancementManager`)는 서버 표의 원문(`Internals.recipeSources/advancementSources` — 서버가 받아들인 JSON + 순서)이
  바뀔 때마다 Paper 코덱으로 다시 읽는다. 공개 칸 `byType`·`byName`·`advancements` 는 지금 한 벌을 가리키는 Forwarding 보기(VarHandle 로 한 번 넣음 —
  하위 클래스라 틀에 인스턴스 칸을 적을 수 없다). 모양은 Paper 순서 그대로: 데이터 팩 묶음은 apply(ImmutableMultimap→LinkedHashMultimap, HashMap /
  과제는 HashMap·트리 한꺼번에), 플러그인이 더한 것은 addRecipe / CraftMagicNumbers.loadAdvancement 처럼 하나씩.
- 플러그인이 API 로 더한 레시피(원문 없음)는 Paper `Craft*Recipe.addToCraftingManager` 와 같은 생성자로 NMS 값을 만든다(정확한 재료 유지).
  NMS 쓰기(addRecipe·removeRecipe·clearRecipes·replaceRecipes)는 서버 표로 — addRecipe 는 Paper `toBukkitRecipe` → Bukkit 등록 길. 그래서
  `CraftShapedRecipe`·`CraftShapelessRecipe` 에 Paper 생성자(NamespacedKey, ItemStack, NMS 레시피)를 더했다(Paper ShapedRecipe·ShapelessRecipe.toBukkitRecipe 몸통도 산다).
  Paper toBukkitRecipe 는 모양 글자를 A 부터 매긴다.
- 함정: (1) Paper `ItemStack.validateComponents` 가 모든 아이템 코덱에서 `CONTAINER`·`BUNDLE_CONTENTS` 를 읽어 Raw 구성요소 종류가 던졌다 → `DataComponents.paperValue`
  (Paper 값 클래스 코덱이 있으면 그 값). (2) Paper `DisplayInfo` 생성자가 title 을 넣기 전에 `new PaperAdvancementDisplay(this)` → 손 표시 객체를 게으르게.
  (3) 깃발 무늬 아이콘 과제는 `minecraft:banner_pattern` 레지스트리가 필요 → `NmsDataDrivenRegistries`(trim·banner·jukebox 4개, 서버 정의 JSON + DIRECT_CODEC).
  (4) DFU(Codec·DynamicOps)를 만지는 몸통은 `$Lib` 안에만(CompatLinkTest). (5) Paper 서버가 바닐라 사슬에 끼운 `io.papermc.paper` 클래스(RecipeBookExactChoiceRecipe)는
  `ref` 줄로 틀을 낸다(ShimSpec 허용). (6) 틀에는 throws 가 없다 — IoSupplier 람다는 IOException 을 몰래 던진다.
- 시험: `ServerResourcesShellTest`(전체 껍데기). 측정(ShimMethodCount, 같은 기준 커밋): 던짐 5,111 → 5,080.
