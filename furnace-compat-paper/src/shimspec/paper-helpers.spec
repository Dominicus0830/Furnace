# Paper·Craft 도우미(2026-12-17): 손 도우미 클래스(io.papermc·org.bukkit.craftbukkit)가 이름으로 쓰는 NMS 형식의 컴파일용 틀.
# 몸통은 전체 껍데기(Paper 몸통 복사)가 정한다 — 여기엔 손 코드가 부르는 멤버만 적는다.
ref net.minecraft.advancements.AdvancementType
  TASK
  CHALLENGE
  GOAL
  createAnnouncement
ref net.minecraft.advancements.DisplayInfo
  getTitle
  getDescription
  getIcon
  getType
  getBackground
  getX
  getY
  isHidden
  shouldShowToast
  shouldAnnounceChat

# CrashReport 손 몸통(Paper CrashReport 바이트코드)이 부르는 형식. 새 SystemReport 는 지연 생성(얇은 껍데기 시험에서 던지지 않게)
ref net.minecraft.CrashReportCategory
  <init>(Ljava/lang/String;)V
  fillInStackTrace(I)I
  validateStackTrace(Ljava/lang/StackTraceElement;Ljava/lang/StackTraceElement;)Z
  getStacktrace()[Ljava/lang/StackTraceElement;
  getDetails(Ljava/lang/StringBuilder;)V
  setDetail(Ljava/lang/String;Ljava/lang/Object;)Lnet/minecraft/CrashReportCategory;
ref net.minecraft.SystemReport
  <init>()V
  setDetail(Ljava/lang/String;Ljava/util/function/Supplier;)V
  appendToCrashReportString(Ljava/lang/StringBuilder;)V
ref net.minecraft.ReportType
  CRASH
  appendHeader(Ljava/lang/StringBuilder;Ljava/util/List;)V

# ServerPlayer.textFilter: 채팅 필터가 없는 서버의 값(DUMMY)
ref net.minecraft.server.network.TextFilter
  join
  leave

# RCON 발신자(CraftRemoteConsoleCommandSender 생성자·getListener 가 받는 형식)
ref net.minecraft.server.rcon.RconConsoleSource
  sendSystemMessage

# CraftRecipe.getCategory 가 이름으로 옮기는 레시피 책 갈래
ref net.minecraft.world.item.crafting.CraftingBookCategory
  BUILDING
  REDSTONE
  EQUIPMENT
  MISC
ref net.minecraft.world.item.crafting.CookingBookCategory
  FOOD
  BLOCKS
  MISC

# CraftMerchantRecipe(MerchantOffer)·toMinecraft 가 이름으로 쓰는 상인 거래 형식
ref net.minecraft.world.item.trading.MerchantOffer
  <init>(Lnet/minecraft/world/item/trading/ItemCost;Ljava/util/Optional;Lnet/minecraft/world/item/ItemStack;IIIFIZLorg/bukkit/craftbukkit/inventory/CraftMerchantRecipe;)V
  baseCostA
  costB
  result
  uses
  maxUses
  rewardExp
  specialPriceDiff
  demand
  priceMultiplier
  xp
  ignoreDiscounts
  getSpecialPriceDiff
  asBukkit
  <init>(Lnet/minecraft/world/item/trading/ItemCost;Ljava/util/Optional;Lnet/minecraft/world/item/ItemStack;IIIFI)V
  getItemCostA
  getItemCostB
  getResult
  getUses
  getMaxUses
  getXp
  getPriceMultiplier
  shouldRewardExp
  getDemand
  increaseUses
ref net.minecraft.world.item.trading.ItemCost
  <init>(Lnet/minecraft/core/Holder;ILnet/minecraft/core/component/DataComponentExactPredicate;Lnet/minecraft/world/item/ItemStack;)V
  itemStack()Lnet/minecraft/world/item/ItemStack;
ref net.minecraft.core.component.DataComponentExactPredicate
  allOf
  builder
  EMPTY
  test(Lnet/minecraft/core/component/DataComponentGetter;)Z
ref net.minecraft.core.component.DataComponentExactPredicate$Builder
  expect(Lnet/minecraft/core/component/DataComponentType;Ljava/lang/Object;)Lnet/minecraft/core/component/DataComponentExactPredicate$Builder;
  build

# StackedContentsExtrasMap(손 복사)이 부르는 형식. 몸통은 전체 껍데기가 정한다
ref net.minecraft.world.item.ItemStackLinkedSet
  TYPE_AND_TAG
ref net.minecraft.world.item.crafting.PlacementInfo
  create(Lnet/minecraft/world/item/crafting/Ingredient;)Lnet/minecraft/world/item/crafting/PlacementInfo;
  ingredients()Ljava/util/List;
  slotsToIngredientIndex()Lit/unimi/dsi/fastutil/ints/IntList;
ref net.minecraft.world.entity.player.StackedContents$IngredientInfo
  acceptsItem(Ljava/lang/Object;)Z

# CraftBlockInventoryHolder 가 받는 블록 창 접근(몸통은 전체 껍데기가 정한다)
ref net.minecraft.world.inventory.ContainerLevelAccess
  isBlock
  getWorld
  getPosition
  evaluate(Ljava/util/function/BiFunction;)Ljava/util/Optional;   # 플러그인 모루의 접근 자리(월드·칸)를 읽는다(NmsPluginMenus.pair)
# 엔티티 선택자 손 조각(EntitySelector)의 바닐라 생성자·필드가 받는 범위 형(2026-12-19)
ref net.minecraft.advancements.critereon.MinMaxBounds
ref net.minecraft.advancements.critereon.MinMaxBounds$Bounds
ref net.minecraft.advancements.critereon.MinMaxBounds$Doubles
  ANY
# 선택자 읽개 손 조각(EntitySelectorParser)의 필드 형과 기본값
ref net.minecraft.advancements.critereon.MinMaxBounds$FloatDegrees
  ANY
ref net.minecraft.advancements.critereon.MinMaxBounds$Ints
  ANY
  matches(I)Z
ref net.minecraft.advancements.critereon.DataComponentMatchers
  test
ref net.minecraft.world.LockCode
  CODEC
  NO_LOCK
ref net.minecraft.advancements.critereon.ItemPredicate
  test(Lnet/minecraft/world/item/ItemStack;)Z
