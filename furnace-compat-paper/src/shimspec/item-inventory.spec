# 아이템·인벤토리·음식 영역(4번) — 손 shim 을 명세 형식으로 옮긴 것(T-263 영역 스레드, 2026-11-24).
import org.domi.furnace.compat.nms.NmsItemFields
import org.domi.furnace.compat.nms.NmsRegistryHolders
# 머리(접근·상속·제네릭)는 서명표 잠금이 붙이고, 몸통은 src/shims/java 조각이 가진다. 빠진 바닐라·Paper 멤버는 합치기(T-261)가 던지는 몸통으로 덧붙인다.
# 연결 줄(->)은 아직 쓰지 않는다 — T-263 S2(정답기 자동 채택) 뒤.
class net.minecraft.world.food.FoodData
  foodLevel:I => org.domi.furnace.compat.nms.NmsFoodFields.foodLevel port write
  saturationLevel:F => org.domi.furnace.compat.nms.NmsFoodFields.saturationLevel port write
  exhaustionLevel:F => org.domi.furnace.compat.nms.NmsFoodFields.exhaustionLevel port write
  tickTimer:I => org.domi.furnace.compat.nms.NmsFoodFields.tickTimer port write
  lastFoodLevel:I => org.domi.furnace.compat.nms.NmsFoodFields.lastFoodLevel port write
  saturatedRegenRate:I => org.domi.furnace.compat.nms.NmsFoodFields.saturatedRegenRate port write
  unsaturatedRegenRate:I => org.domi.furnace.compat.nms.NmsFoodFields.unsaturatedRegenRate port write
  starvationRate:I => org.domi.furnace.compat.nms.NmsFoodFields.starvationRate port write
  entityhuman => org.domi.furnace.compat.nms.NmsFoodFields.entityhuman port
class net.minecraft.world.inventory.Slot
class net.minecraft.world.inventory.MenuType

# 패킷 생성기의 빈 채움 shim 은 Object 를 상속해 Paper 와 상속 사슬이 달랐다(몸통 복사가 그 형식을 쓰는 몸통 전부를 버림, 12-05).
# 명세 줄로 옮겨 Paper 머리(상위 클래스·제네릭)를 받는다.
class net.minecraft.world.scores.criteria.ObjectiveCriteria
class net.minecraft.stats.Stat
# 통계 맵(2026-12-21): Paper 몸통이 읽는 stats 는 서버 통계를 비추는 보기(NmsStatsMap) — ServerStatsCounter 가 주인 하나마다 하나를 든다
class net.minecraft.stats.StatsCounter
  <init> -> @hand
  stats:Lit/unimi/dsi/fastutil/objects/Object2IntMap; => org.domi.furnace.compat.nms.NmsServerFields.statsMap read=any
# 바뀐 통계 집합·통계 파일(2026-12-21): 서버 통계의 바뀐 표시와 world/stats/<uuid>.json
class net.minecraft.stats.ServerStatsCounter
  dirty:Ljava/util/Set; => org.domi.furnace.compat.nms.NmsServerFields.statsDirty read=any
  file:Ljava/io/File; => org.domi.furnace.compat.nms.NmsServerFields.statsFile read=any
class net.minecraft.stats.RecipeBook
  <init> -> @hand
  known:Ljava/util/Set; => org.domi.furnace.compat.nms.NmsServerFields.recipeBookKnown read=any
  highlight:Ljava/util/Set; => org.domi.furnace.compat.nms.NmsServerFields.recipeBookHighlight read=any
  bookSettings:Lnet/minecraft/stats/RecipeBookSettings; => org.domi.furnace.compat.nms.NmsServerFields.recipeBookSettings read=any
class net.minecraft.stats.ServerRecipeBook

# 아이템 하위 클래스 필드(12-05): 아이템 객체는 아이템 표가 ShimCtor 로 만들어 Paper 생성자 필드가 비어 있다 — 바닐라 Items 등록 인자로 잇는다
class net.minecraft.world.item.Item
  maxStackSize:I => NmsItemFields.maxStackSize pure
  maxDamage:I => NmsItemFields.maxDamage pure
  rarity:Lnet/minecraft/world/item/Rarity; => NmsItemFields.rarity pure
  isFireResistant:Z => NmsItemFields.fireResistant pure
  foodProperties:Lnet/minecraft/world/food/FoodProperties; => NmsItemFields.foodProperties pure
  requiredFeatures:Lnet/minecraft/world/flag/FeatureFlagSet; => NmsItemFields.requiredFeatures pure   # 1.20.1 은 모든 아이템이 바닐라 기능만
  builtInRegistryHolder:Lnet/minecraft/core/Holder$Reference; => NmsRegistryHolders.item pure   # 바닐라 등록 손잡이 — ITEM 의 같은 이름
  craftingRemainingItem:Lnet/minecraft/world/item/Item; => NmsItemFields.craftingRemainingItem pure   # 제작 뒤 남는 아이템(양동이·유리병, 없으면 null)
# 아이템 속성 묶음(2026-12-20): 손 Item(Properties) 생성자의 인자 형식 — Paper 처럼 얼린 ITEM 레지스트리에서 던진다(조각 Item.java)
ref net.minecraft.world.item.Item$Properties
ref net.minecraft.world.food.FoodProperties
ref net.minecraft.world.item.Rarity
  COMMON
  UNCOMMON
  RARE
  EPIC
class net.minecraft.world.item.AirItem
  block:Lnet/minecraft/world/level/block/Block; => NmsItemFields.block pure
class net.minecraft.world.item.StandingAndWallBlockItem
  wallBlock:Lnet/minecraft/world/level/block/Block; => NmsItemFields.wallBlock pure
  attachmentDirection:Lnet/minecraft/core/Direction; => NmsItemFields.attachmentDirection pure
class net.minecraft.world.item.DyeItem
  dyeColor:Lnet/minecraft/world/item/DyeColor; => NmsItemFields.dyeColor pure
  ITEM_BY_COLOR = org.domi.furnace.compat.nms.NmsItemFields.dyeByColor()   # 색 → 염료(Paper 는 생성자가 채운다, 12-20)
class net.minecraft.world.item.SpawnEggItem
  defaultType:Lnet/minecraft/world/entity/EntityType; => NmsItemFields.spawnEggType pure
  BY_ID = org.domi.furnace.compat.nms.NmsItemFields.spawnEggs()
  backgroundColor:I => NmsItemFields.spawnEggBackground pure   # 알 색은 서버 표(첫 기동 때 바닐라 jar 에서 뽑는다)
  highlightColor:I => NmsItemFields.spawnEggHighlight pure
class net.minecraft.world.item.BucketItem
  content:Lnet/minecraft/world/level/material/Fluid; => NmsItemFields.bucketContent pure
  # 게으른 정적 칸: Paper 도 처음엔 null 이고 쓰는 곳이 모두 Paper 몸통(양동이 비우기 이벤트가 잠깐 담는다)
  itemLeftInHandAfterPlayerBucketEmptyEvent = null
class net.minecraft.world.item.SignItem
  openSign = null
class net.minecraft.world.item.MobBucketItem
  type:Lnet/minecraft/world/entity/EntityType; => NmsItemFields.mobBucketType pure
  emptySound:Lnet/minecraft/sounds/SoundEvent; => NmsItemFields.mobBucketSound pure
ref net.minecraft.world.entity.vehicle.AbstractMinecart$Type
  RIDEABLE
  CHEST
  FURNACE
  TNT
  SPAWNER
  HOPPER
  COMMAND_BLOCK
class net.minecraft.world.item.BoatItem
  hasChest:Z => NmsItemFields.boatHasChest pure
class net.minecraft.world.item.SmithingTemplateItem
  appliesTo:Lnet/minecraft/network/chat/Component; => org.domi.furnace.compat.nms.NmsSmithingTemplates.appliesTo pure
  ingredients:Lnet/minecraft/network/chat/Component; => org.domi.furnace.compat.nms.NmsSmithingTemplates.ingredients pure
  upgradeDescription:Lnet/minecraft/network/chat/Component; => org.domi.furnace.compat.nms.NmsSmithingTemplates.upgradeDescription pure
  baseSlotDescription:Lnet/minecraft/network/chat/Component; => org.domi.furnace.compat.nms.NmsSmithingTemplates.baseSlotDescription pure
  additionsSlotDescription:Lnet/minecraft/network/chat/Component; => org.domi.furnace.compat.nms.NmsSmithingTemplates.additionsSlotDescription pure
  baseSlotEmptyIcons:Ljava/util/List; => org.domi.furnace.compat.nms.NmsSmithingTemplates.baseSlotIcons pure
  additionalSlotEmptyIcons:Ljava/util/List; => org.domi.furnace.compat.nms.NmsSmithingTemplates.additionalSlotIcons pure
class net.minecraft.world.item.BannerPatternItem
  bannerPattern:Lnet/minecraft/tags/TagKey; => NmsItemFields.bannerPattern pure
class net.minecraft.world.item.RecordItem
  analogOutput:I => NmsItemFields.recordAnalogOutput pure   # 음반(서버 표)
  lengthInTicks:I => NmsItemFields.recordLengthInTicks pure
  sound:Lnet/minecraft/sounds/SoundEvent; => NmsItemFields.recordSound pure
  getBySound -> org.domi.furnace.compat.nms.NmsItemFields.recordBySound pure
class net.minecraft.world.item.InstrumentItem
  instruments:Lnet/minecraft/tags/TagKey; => NmsItemFields.instruments pure
class net.minecraft.world.item.MinecartItem
  type:Lnet/minecraft/world/entity/vehicle/AbstractMinecart$Type; => NmsItemFields.minecartType pure
class net.minecraft.world.item.SolidBucketItem
  placeSound:Lnet/minecraft/sounds/SoundEvent; => NmsItemFields.solidBucketSound pure
class net.minecraft.world.item.TieredItem
  tier:Lnet/minecraft/world/item/Tier; => NmsItemFields.tier pure   # 도구 재질(아이템 이름 앞 wooden·stone·iron·golden·diamond·netherite)
class net.minecraft.world.item.ArmorItem
  material:Lnet/minecraft/world/item/ArmorMaterial; => NmsItemFields.armorMaterial pure   # 갑옷 재질(Items 등록 이름 규칙)
  type:Lnet/minecraft/world/item/ArmorItem$Type; => NmsItemFields.armorType pure
  defense:I => NmsItemFields.armorDefense pure
  toughness:F => NmsItemFields.armorToughness pure
  knockbackResistance:F => NmsItemFields.armorKnockbackResistance pure
  defaultModifiers:Lcom/google/common/collect/Multimap; => NmsItemFields.defaultModifiers pure   # 기본 속성 수정자(서버 아이템 표)
class net.minecraft.world.item.SwordItem
  attackDamage:F => NmsItemFields.attackDamage pure
  defaultModifiers:Lcom/google/common/collect/Multimap; => NmsItemFields.defaultModifiers pure
class net.minecraft.world.item.DiggerItem
  blocks:Lnet/minecraft/tags/TagKey; => NmsItemFields.diggerBlocks pure
  speed:F => NmsItemFields.diggerSpeed pure
  attackDamageBaseline:F => NmsItemFields.attackDamage pure
  defaultModifiers:Lcom/google/common/collect/Multimap; => NmsItemFields.defaultModifiers pure
class net.minecraft.world.item.TridentItem
  defaultModifiers:Lcom/google/common/collect/Multimap; => NmsItemFields.defaultModifiers pure
class net.minecraft.world.item.HorseArmorItem
  protection:I => NmsItemFields.horseArmorProtection pure
  texture:Ljava/lang/String; => NmsItemFields.horseArmorTexture pure
ref net.minecraft.world.item.ArmorItem$Type
  HELMET
  CHESTPLATE
  LEGGINGS
  BOOTS
ref net.minecraft.world.item.Tier
  getSpeed
class net.minecraft.world.item.HangingEntityItem
  type:Lnet/minecraft/world/entity/EntityType; => NmsItemFields.hangingType pure




# 통계(12-05): 손 조각 Stat 이 통계 종류·표시 형식을 이름으로 쓴다(몸통은 껍데기 복사)
ref net.minecraft.stats.StatType
  iterator
  getRegistry
  get(Ljava/lang/Object;)Lnet/minecraft/stats/Stat;   # 통계 맵 보기(NmsStatsMap)가 값 → 통계를 찾는다
ref net.minecraft.stats.StatFormatter
  format


# 아이템 스택(12-22): 값의 주인은 손 ItemStack 하나. Paper 몸통이 읽는 components 는 그 스택을 비추는 살아 있는 지도다.
class net.minecraft.world.item.ItemStack
ref net.minecraft.world.item.AdventureModeCheck
# 갑옷 재질(ArmorItem.material)
ref net.minecraft.world.item.ArmorMaterial

# 1.20.1: 마법 부여·명령 아이템 인자·진동의 값 클래스(Paper 몸통 그대로)
ref net.minecraft.world.item.enchantment.EnchantmentCategory
ref net.minecraft.world.entity.MobType
ref net.minecraft.commands.arguments.item.ItemInput
  <init>
  createItemStack
  serialize
  test(Lnet/minecraft/world/item/ItemStack;)Z
ref net.minecraft.commands.arguments.item.ItemParser
  parseForItem
ref net.minecraft.commands.arguments.item.ItemParser$ItemResult
  item()Lnet/minecraft/core/Holder;
  nbt()Lnet/minecraft/nbt/CompoundTag;
ref net.minecraft.world.level.gameevent.BlockPositionSource
  <init>
ref net.minecraft.world.level.chunk.ChunkStatus$ChunkType
  PROTOCHUNK
  LEVELCHUNK
ref net.minecraft.world.level.chunk.ChunkStatus$GenerationTask
  doWork
ref net.minecraft.world.level.chunk.ChunkStatus$LoadingTask
  doWork
ref net.minecraft.world.level.portal.PortalInfo
  pos
  speed
  yRot
  xRot
  world

# 1.20.1 마법 부여는 게임에 박힌 상수 — 바닐라 Registry.register 자리를 호환 레지스트리에 넣는 것으로 바꾼다(NmsEnchantments 가 서버 목록과 순서를 견준다)
class net.minecraft.world.item.enchantment.Enchantments
  register(Ljava/lang/String;Lnet/minecraft/world/item/enchantment/Enchantment;)Lnet/minecraft/world/item/enchantment/Enchantment; -> org.domi.furnace.compat.nms.NmsEnchantments.register pure

# 갑옷 장식(2026-12-27): 손 Craft 클래스(CraftTrimMaterial·CraftTrimPattern)의 생성자와 getHandle 이 부르는 바닐라 레코드
ref net.minecraft.world.item.armortrim.TrimMaterial
  assetName()Ljava/lang/String;
  ingredient()Lnet/minecraft/core/Holder;
  itemModelIndex()F
  overrideArmorMaterials()Ljava/util/Map;
  description()Lnet/minecraft/network/chat/Component;
ref net.minecraft.world.item.armortrim.TrimPattern
  assetId()Lnet/minecraft/resources/ResourceLocation;
  templateItem()Lnet/minecraft/core/Holder;
  description()Lnet/minecraft/network/chat/Component;
