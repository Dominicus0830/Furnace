# 다시 읽히는 서버 데이터(2026-12-20): MinecraftServer.resources 는 서버 데이터 팩 자원 보기(NmsResourceManager)와 관리자 묶음(손 조각
# ReloadableServerResources — Paper 생성자는 private 이고 명령 등록 정적 초기화에 막혀 하위 클래스로 못 만든다)을 쥔 레코드다.
# 레시피는 NmsRecipeManager, 발전 과제는 NmsAdvancementManager(서버 표가 바뀔 때마다 Paper 코덱으로 다시 읽는다), 함수는 NmsFunctions.Library.
class net.minecraft.server.ReloadableServerResources
ref net.minecraft.server.MinecraftServer$ReloadableResources
  <init>
  close
  resourceManager()Lnet/minecraft/server/packs/resources/CloseableResourceManager;
  managers()Lnet/minecraft/server/ReloadableServerResources;
ref net.minecraft.server.packs.resources.ResourceProvider
  getResource
ref net.minecraft.server.packs.resources.ResourceManager
  getNamespaces
  getResourceStack
  listResources
  listResourceStacks
  listPacks
# listeners() 가 주는 다시 읽기 차례(2026-12-27)
ref net.minecraft.server.packs.resources.PreparableReloadListener
  reload
ref net.minecraft.server.packs.resources.PreparableReloadListener$SharedState
  <init>
  resourceManager
ref net.minecraft.server.packs.resources.PreparableReloadListener$PreparationBarrier
  wait
ref net.minecraft.server.packs.resources.CloseableResourceManager
  close
ref net.minecraft.server.packs.resources.Resource
  <init>(Lnet/minecraft/server/packs/PackResources;Lnet/minecraft/server/packs/resources/IoSupplier;)V
  open
  sourcePackId
ref net.minecraft.server.packs.resources.IoSupplier
  get
ref net.minecraft.advancements.AdvancementTree
  <init>
  addAll
  roots()Ljava/lang/Iterable;
  get(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/advancements/AdvancementNode;
ref net.minecraft.advancements.AdvancementNode
  holder()Lnet/minecraft/advancements/AdvancementHolder;
  root
  parent()Lnet/minecraft/advancements/AdvancementNode;
ref net.minecraft.advancements.TreeNodePosition
  run
# 플러그인이 API 로 더한 레시피(원문 JSON 없음)를 Paper Craft*Recipe.addToCraftingManager 와 같은 생성자로 만든다
ref net.minecraft.world.item.crafting.ShapedRecipePattern
  of(Ljava/util/Map;[Ljava/lang/String;)Lnet/minecraft/world/item/crafting/ShapedRecipePattern;
ref net.minecraft.world.item.crafting.ShapedRecipe
  <init>(Ljava/lang/String;Lnet/minecraft/world/item/crafting/CraftingBookCategory;Lnet/minecraft/world/item/crafting/ShapedRecipePattern;Lnet/minecraft/world/item/ItemStack;)V
ref net.minecraft.world.item.crafting.ShapelessRecipe
  <init>
ref net.minecraft.world.item.crafting.SmeltingRecipe
  <init>
ref net.minecraft.world.item.crafting.BlastingRecipe
  <init>
ref net.minecraft.world.item.crafting.SmokingRecipe
  <init>
ref net.minecraft.world.item.crafting.CampfireCookingRecipe
  <init>
ref net.minecraft.world.item.crafting.StonecutterRecipe
  <init>
ref net.minecraft.world.item.crafting.TransmuteResult
  <init>(Lnet/minecraft/core/Holder;ILnet/minecraft/core/component/DataComponentPatch;)V
ref net.minecraft.world.item.crafting.SmithingTransformRecipe
  <init>(Ljava/util/Optional;Lnet/minecraft/world/item/crafting/Ingredient;Ljava/util/Optional;Lnet/minecraft/world/item/crafting/TransmuteResult;Z)V
ref net.minecraft.world.item.equipment.trim.TrimPattern
ref net.minecraft.world.item.crafting.SmithingTrimRecipe
  <init>(Lnet/minecraft/world/item/crafting/Ingredient;Lnet/minecraft/world/item/crafting/Ingredient;Lnet/minecraft/world/item/crafting/Ingredient;Lnet/minecraft/core/Holder;Z)V
