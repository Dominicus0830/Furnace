# 엔티티 핵심 영역(영역 2) 손 shim 의 명세 이전(2026-11-24). 상수와 순서는 바닐라 1.21.1, 몸통은 손 조각(src/shims/java).
class net.minecraft.world.BossEvent
class net.minecraft.world.entity.Pose
  STANDING
  FALL_FLYING
  SLEEPING
  SWIMMING
  SPIN_ATTACK
  CROUCHING
  LONG_JUMPING
  DYING
  CROAKING
  USING_TONGUE
  SITTING
  ROARING
  SNIFFING
  EMERGING
  DIGGING
  SLIDING
  SHOOTING
  INHALING
  id()I -> @hand pure
  BY_ID = @hand
class net.minecraft.world.entity.player.ChatVisiblity
  FULL = (0, "options.chat.visibility.full")
  SYSTEM = (1, "options.chat.visibility.system")
  HIDDEN = (2, "options.chat.visibility.hidden")
  getId -> @hand pure
  getKey -> @hand pure
  byId -> @hand pure
# 이동 종류(플러그인 하위 클래스의 move 재정의 걸개 T-237 — 서버 Entity.MOVER_* 와 같은 서수)
class net.minecraft.world.entity.MoverType
  SELF
  PLAYER
  PISTON
  SHULKER_BOX
  SHULKER
class net.minecraft.world.entity.HumanoidArm
  LEFT = (0, "left", "options.mainHand.left")
  RIGHT = (1, "right", "options.mainHand.right")
  getOpposite -> @hand pure
  getId -> @hand pure
  getKey -> @hand pure
  getSerializedName -> @hand pure
class net.minecraft.world.entity.Relative
  X = (0)
  Y = (1)
  Z = (2)
  Y_ROT = (3)
  X_ROT = (4)
  DELTA_X = (5)
  DELTA_Y = (6)
  DELTA_Z = (7)
  ROTATE_DELTA = (8)
  unpack -> @hand pure
  union -> @hand pure
  pack -> @hand pure
  ALL = @hand
  ROTATION = @hand
  DELTA = @hand
class net.minecraft.world.entity.npc.VillagerType
  DESERT = @hand
  JUNGLE = @hand
  PLAINS = @hand
  SAVANNA = @hand
  SNOW = @hand
  SWAMP = @hand
  TAIGA = @hand
  byBiome -> @hand pure
class net.minecraft.world.entity.npc.VillagerData
  MIN_VILLAGER_LEVEL = @hand
  MAX_VILLAGER_LEVEL = @hand
  withType(Lnet/minecraft/core/Holder;)Lnet/minecraft/world/entity/npc/VillagerData; -> @hand pure
  withProfession(Lnet/minecraft/core/Holder;)Lnet/minecraft/world/entity/npc/VillagerData; -> @hand pure
  withLevel -> @hand pure
  getMinXpPerLevel -> @hand pure
  getMaxXpPerLevel -> @hand pure
  canLevelUp -> @hand pure
class net.minecraft.world.entity.animal.wolf.WolfVariant
class net.minecraft.world.entity.animal.wolf.WolfVariant$AssetInfo
class net.minecraft.world.level.entity.UUIDLookup
  lookup
class net.minecraft.core.ClientAsset
class net.minecraft.core.ClientAsset$Texture
class net.minecraft.core.ClientAsset$ResourceTexture
ref net.minecraft.world.entity.variant.SpawnPrioritySelectors
  EMPTY
# 세터는 서버에 쓰는 다리(NmsChunks.bridge)의 스레드 규칙을 따르므로 적지 않는다(entity.spec 머리 주석과 같은 이유).
class net.minecraft.world.entity.player.Abilities
  invulnerable = @hand
  flying = @hand
  mayfly = @hand
  instabuild = @hand
  mayBuild = @hand
  flyingSpeed = @hand
  walkingSpeed = @hand
  <init> -> @hand
  getFlyingSpeed -> @hand read=any
  getWalkingSpeed -> @hand read=any

# 1.21.5 부터 생긴 값 형식: 전체 껍데기의 Paper 몸통이 이긴다
# 엔티티를 UUID 나 객체로 쥐는 손잡이 — 서버 칸과 오가는 것은 NmsEntityReferences
ref net.minecraft.world.entity.EntityReference
  of(Lnet/minecraft/world/level/entity/UniquelyIdentifyable;)Lnet/minecraft/world/entity/EntityReference;
  of(Ljava/util/UUID;)Lnet/minecraft/world/entity/EntityReference;
  getUUID
  getEntity(Lnet/minecraft/world/level/Level;Ljava/lang/Class;)Lnet/minecraft/world/level/entity/UniquelyIdentifyable;
  getEntity(Lnet/minecraft/world/level/entity/UUIDLookup;Ljava/lang/Class;)Lnet/minecraft/world/level/entity/UniquelyIdentifyable;
# 장비 칸 묶음 — 서버 장비에 묶인 보기 NmsLinkedEquipment 가 상속한다
ref net.minecraft.world.entity.EntityEquipment
  <init>()V
  set
  get
  isEmpty
  tick
  setAll
  dropAll
  clear
ref net.minecraft.world.entity.DropChances
  <init>
  byEquipment(Lnet/minecraft/world/entity/EquipmentSlot;)F
  byEquipment()Ljava/util/Map;
# 저장 값 읽기·쓰기(CompoundTag 를 감싼다) — NmsValueIo
ref net.minecraft.world.level.storage.ValueInput
  read(Lcom/mojang/serialization/MapCodec;)Ljava/util/Optional;
ref net.minecraft.world.level.storage.ValueOutput
  store(Lcom/mojang/serialization/MapCodec;Ljava/lang/Object;)V
ref net.minecraft.world.level.storage.TagValueInput
  read(Lcom/mojang/serialization/MapCodec;)Ljava/util/Optional;
  create(Lnet/minecraft/util/ProblemReporter;Lnet/minecraft/core/HolderLookup$Provider;Lnet/minecraft/nbt/CompoundTag;)Lnet/minecraft/world/level/storage/ValueInput;
ref net.minecraft.world.level.storage.TagValueOutput
  store(Lcom/mojang/serialization/MapCodec;Ljava/lang/Object;)V
  createWithContext
  buildResult
ref net.minecraft.util.ProblemReporter$Collector
  <init>()V
