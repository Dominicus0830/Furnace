# 엔티티 핵심 영역(영역 2) 손 shim 이전 2묶음(2026-11-24): EntityType·Inventory. 몸통은 손 조각(원래 손 shim 그대로), 머리는 잠금 파일.
# of·furnaceKey 류는 Furnace 전용이라 줄이 없다.
import org.domi.furnace.compat.nms.NmsRegistryHolders
import org.domi.furnace.compat.nms.NmsEntityTypeFields

class net.minecraft.world.entity.EntityType
  ACACIA_BOAT = @hand
  ACACIA_CHEST_BOAT = @hand
  ALLAY = @hand
  AREA_EFFECT_CLOUD = @hand
  ARMADILLO = @hand
  ARMOR_STAND = @hand
  ARROW = @hand
  AXOLOTL = @hand
  BAMBOO_CHEST_RAFT = @hand
  BAMBOO_RAFT = @hand
  BAT = @hand
  BEE = @hand
  BIRCH_BOAT = @hand
  BIRCH_CHEST_BOAT = @hand
  BLAZE = @hand
  BLOCK_DISPLAY = @hand
  BOGGED = @hand
  BREEZE = @hand
  BREEZE_WIND_CHARGE = @hand
  CAMEL = @hand
  CAT = @hand
  CAVE_SPIDER = @hand
  CHERRY_BOAT = @hand
  CHERRY_CHEST_BOAT = @hand
  CHEST_MINECART = @hand
  CHICKEN = @hand
  COD = @hand
  COMMAND_BLOCK_MINECART = @hand
  COW = @hand
  CREAKING = @hand
  CREEPER = @hand
  DARK_OAK_BOAT = @hand
  DARK_OAK_CHEST_BOAT = @hand
  DOLPHIN = @hand
  DONKEY = @hand
  DRAGON_FIREBALL = @hand
  DROWNED = @hand
  EGG = @hand
  ELDER_GUARDIAN = @hand
  ENDERMAN = @hand
  ENDERMITE = @hand
  ENDER_DRAGON = @hand
  ENDER_PEARL = @hand
  END_CRYSTAL = @hand
  EVOKER = @hand
  EVOKER_FANGS = @hand
  EXPERIENCE_BOTTLE = @hand
  EXPERIENCE_ORB = @hand
  EYE_OF_ENDER = @hand
  FALLING_BLOCK = @hand
  FIREBALL = @hand
  FIREWORK_ROCKET = @hand
  FISHING_BOBBER = @hand
  FOX = @hand
  FROG = @hand
  FURNACE_MINECART = @hand
  GHAST = @hand
  GIANT = @hand
  GLOW_ITEM_FRAME = @hand
  GLOW_SQUID = @hand
  GOAT = @hand
  GUARDIAN = @hand
  HOGLIN = @hand
  HOPPER_MINECART = @hand
  HORSE = @hand
  HUSK = @hand
  ILLUSIONER = @hand
  INTERACTION = @hand
  IRON_GOLEM = @hand
  ITEM = @hand
  ITEM_DISPLAY = @hand
  ITEM_FRAME = @hand
  JUNGLE_BOAT = @hand
  JUNGLE_CHEST_BOAT = @hand
  LEASH_KNOT = @hand
  LIGHTNING_BOLT = @hand
  LLAMA = @hand
  LLAMA_SPIT = @hand
  MAGMA_CUBE = @hand
  MANGROVE_BOAT = @hand
  MANGROVE_CHEST_BOAT = @hand
  MARKER = @hand
  MINECART = @hand
  MOOSHROOM = @hand
  MULE = @hand
  OAK_BOAT = @hand
  OAK_CHEST_BOAT = @hand
  OCELOT = @hand
  OMINOUS_ITEM_SPAWNER = @hand
  PAINTING = @hand
  PALE_OAK_BOAT = @hand
  PALE_OAK_CHEST_BOAT = @hand
  PANDA = @hand
  PARROT = @hand
  PHANTOM = @hand
  PIG = @hand
  PIGLIN = @hand
  PIGLIN_BRUTE = @hand
  PILLAGER = @hand
  PLAYER = @hand
  POLAR_BEAR = @hand
  SPLASH_POTION = @hand
  LINGERING_POTION = @hand
  HAPPY_GHAST = @hand
  PUFFERFISH = @hand
  RABBIT = @hand
  RAVAGER = @hand
  SALMON = @hand
  SHEEP = @hand
  SHULKER = @hand
  SHULKER_BULLET = @hand
  SILVERFISH = @hand
  SKELETON = @hand
  SKELETON_HORSE = @hand
  SLIME = @hand
  SMALL_FIREBALL = @hand
  SNIFFER = @hand
  SNOWBALL = @hand
  SNOW_GOLEM = @hand
  SPAWNER_MINECART = @hand
  SPECTRAL_ARROW = @hand
  SPIDER = @hand
  SPRUCE_BOAT = @hand
  SPRUCE_CHEST_BOAT = @hand
  SQUID = @hand
  STRAY = @hand
  STRIDER = @hand
  TADPOLE = @hand
  TEXT_DISPLAY = @hand
  TNT = @hand
  TNT_MINECART = @hand
  TRADER_LLAMA = @hand
  TRIDENT = @hand
  TROPICAL_FISH = @hand
  TURTLE = @hand
  VEX = @hand
  VILLAGER = @hand
  VINDICATOR = @hand
  WANDERING_TRADER = @hand
  WARDEN = @hand
  WIND_CHARGE = @hand
  WITCH = @hand
  WITHER = @hand
  WITHER_SKELETON = @hand
  WITHER_SKULL = @hand
  WOLF = @hand
  ZOGLIN = @hand
  ZOMBIE = @hand
  ZOMBIE_HORSE = @hand
  ZOMBIE_VILLAGER = @hand
  ZOMBIFIED_PIGLIN = @hand
  canSerialize -> @hand pure
  byString -> @hand pure
  by -> @hand pure
  create(Lnet/minecraft/world/level/storage/ValueInput;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/EntitySpawnReason;)Ljava/util/Optional; -> @hand read=any
  loadEntityRecursive(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/EntitySpawnReason;Ljava/util/function/Function;)Lnet/minecraft/world/entity/Entity; -> @hand read=any
  loadEntityRecursive(Lnet/minecraft/world/level/storage/ValueInput;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/EntitySpawnReason;Ljava/util/function/Function;)Lnet/minecraft/world/entity/Entity; -> @hand read=any
  getKey -> @hand pure
  create(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/EntitySpawnReason;) -> @hand read=any
  is(Lnet/minecraft/tags/TagKey;) -> @hand read=any
  builtInRegistryHolder:Lnet/minecraft/core/Holder$Reference; => NmsRegistryHolders.entityType pure   # 바닐라 등록 손잡이 — ENTITY_TYPE 레지스트리의 같은 이름
  # 바닐라 생성자 고정 값 — 서버 종류 표(바닐라 jar 추출). Paper 몸통(getDimensions·getWidth·getSpawnAABB·isBlockDangerous 등)이 이 값을 읽는다
  dimensions:Lnet/minecraft/world/entity/EntityDimensions; => NmsEntityTypeFields.dimensions pure
  spawnDimensionsScale:F => NmsEntityTypeFields.spawnDimensionsScale pure
  immuneTo:Lcom/google/common/collect/ImmutableSet; => NmsEntityTypeFields.immuneTo pure
  clientTrackingRange:I => NmsEntityTypeFields.clientTrackingRange pure
  updateInterval:I => NmsEntityTypeFields.updateInterval pure
  requiredFeatures:Lnet/minecraft/world/flag/FeatureFlagSet; => NmsEntityTypeFields.requiredFeatures pure
  getDescriptionId -> @hand pure
  getDescription -> @hand pure
  getDefaultLootTable -> @hand pure
# 쓰기 메서드(setItem·removeItem·add·clearContent 등)는 서버 인벤토리의 잠금 안에서 아무 스레드에서나 되므로(조각 머리 주석) 검사 종류가 맞지 않아 적지 않는다.
# Bukkit 쪽 메서드(getLocation·getOwner·getViewers·onOpen·onClose·setMaxStackSize)는 CraftInventory 가 맡아 줄이 없다.
class net.minecraft.world.entity.player.Inventory
  POP_TIME_DURATION = @hand
  INVENTORY_SIZE = @hand
  SLOT_OFFHAND = @hand
  NOT_FOUND_INDEX = @hand
  items = @hand
  equipment = @hand
  selected = @hand
  player = @hand
  <init> -> @hand
  isHotbarSlot -> @hand pure
  getSelectionSize -> @hand pure
  getContainerSize -> @hand pure
  getItem -> @hand read=any
  isEmpty -> @hand read=any
  getSelectedItem -> @hand read=any
  getSelectedSlot -> @hand read=any
  setSelectedSlot -> @hand read=any
  getNonEquipmentItems -> @hand read=any
  stillValid -> @hand read=any
  contains(Lnet/minecraft/world/item/ItemStack;) -> @hand read=any
  contains(Ljava/util/function/Predicate;) -> @hand read=any
  contains(Lnet/minecraft/tags/TagKey;) -> @hand read=any
  findSlotMatchingItem -> @hand read=any
  getFreeSlot -> @hand read=any
  getName -> @hand pure
  getContents -> @hand read=any
  getMaxStackSize -> @hand pure

# 손 EntityType.dimensions 를 바닐라 Builder.build 처럼 짓는 데 쓰는 껍데기(몸통 복사로 살아 있음)
ref net.minecraft.world.entity.EntityDimensions
  fixed(FF)Lnet/minecraft/world/entity/EntityDimensions;
  scalable
  withEyeHeight
  withAttachments
  scale(FF)Lnet/minecraft/world/entity/EntityDimensions;
ref net.minecraft.world.entity.EntityAttachments
  builder
ref net.minecraft.world.entity.EntityAttachments$Builder
  attach(Lnet/minecraft/world/entity/EntityAttachment;Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/entity/EntityAttachments$Builder;
ref net.minecraft.world.entity.EntityAttachment
  PASSENGER
  VEHICLE
  NAME_TAG
  WARDEN_CHEST
