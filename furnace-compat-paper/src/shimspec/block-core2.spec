# 블록 영역 핵심 클래스(영역 1, 2026-11-24) — 몸통은 손 조각(원래 손 shim 그대로), 머리는 잠금 파일. 멤버 줄은 아직 없다
import org.domi.furnace.compat.nms.NmsBlockFields
class net.minecraft.world.level.block.state.BlockBehaviour
  # 필드 리다이렉트: 서버 고정 블록 속성 표(12-05)
  hasCollision:Z => NmsBlockFields.hasCollision pure
  speedFactor:F => NmsBlockFields.speedFactor pure
  explosionResistance:F => NmsBlockFields.explosionResistance port write-final   # 플러그인이 블록 폭발 저항을 바꾼다(BedWars TNT 저항 유리)
  jumpFactor:F => NmsBlockFields.jumpFactor pure
  dynamicShape:Z => NmsBlockFields.dynamicShape pure
  isRandomlyTicking:Z => NmsBlockFields.isRandomlyTicking pure
  drops:Ljava/util/Optional; => NmsBlockFields.drops pure
  soundType:Lnet/minecraft/world/level/block/SoundType; => NmsBlockFields.soundType pure   # 블록 속성의 sound(서버 블록 소리 표 → 바닐라 상수)
  properties:Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties; => NmsBlockFields.properties pure   # 블록 속성 묶음(서버 블록 표로 다시 짠 Properties)
  requiredFeatures:Lnet/minecraft/world/flag/FeatureFlagSet; => NmsBlockFields.requiredFeatures pure   # 블록 속성의 requiredFeatures
class net.minecraft.world.level.block.state.BlockBehaviour$BlockStateBase
  ignitedByLava:Z => NmsBlockFields.ignitedByLava pure
  liquid:Z => NmsBlockFields.stateLiquid pure
  isRandomlyTicking:Z => NmsBlockFields.stateRandomlyTicking pure
  offsetFunction:Lnet/minecraft/world/level/block/state/BlockBehaviour$OffsetFunction; => NmsBlockFields.stateOffsetFunction pure   # 블록 속성의 어긋남 함수(없으면 null)
  # 상태 생성자·initCache 값(2026-12-20): 블록 속성 묶음과 서버가 뽑은 빈 세계 캐시 값으로 다시 계산(NmsBlockStateFields)
  isSuffocating:Lnet/minecraft/world/level/block/state/BlockBehaviour$StatePredicate; => org.domi.furnace.compat.nms.NmsBlockStateFields.isSuffocating pure
  isViewBlocking:Lnet/minecraft/world/level/block/state/BlockBehaviour$StatePredicate; => org.domi.furnace.compat.nms.NmsBlockStateFields.isViewBlocking pure
  emissiveRendering:Lnet/minecraft/world/level/block/state/BlockBehaviour$StatePredicate; => org.domi.furnace.compat.nms.NmsBlockStateFields.emissiveRendering pure
  instrument:Lnet/minecraft/world/level/block/state/properties/NoteBlockInstrument; => org.domi.furnace.compat.nms.NmsBlockStateFields.instrument pure
  spawnTerrainParticles:Z => org.domi.furnace.compat.nms.NmsBlockStateFields.spawnTerrainParticles pure
  shapeExceedsCube:Z => org.domi.furnace.compat.nms.NmsBlockStateFields.shapeExceedsCube pure
  isConditionallyFullOpaque:Z => org.domi.furnace.compat.nms.NmsBlockStateFields.isConditionallyFullOpaque pure
  lightBlock:I => org.domi.furnace.compat.nms.NmsBlockStateFields.lightBlock pure
  solidRender:Z => org.domi.furnace.compat.nms.NmsBlockStateFields.solidRender pure
  propagatesSkylightDown:Z => org.domi.furnace.compat.nms.NmsBlockStateFields.propagatesSkylightDown pure
  occlusionShape:Lnet/minecraft/world/phys/shapes/VoxelShape; => org.domi.furnace.compat.nms.NmsBlockStateFields.occlusionShape pure
  occlusionShapesByFace:[Lnet/minecraft/world/phys/shapes/VoxelShape; => org.domi.furnace.compat.nms.NmsBlockStateFields.occlusionShapesByFace pure
  emptyConstantCollisionShape:Z => org.domi.furnace.compat.nms.NmsBlockStateFields.emptyConstantCollisionShape pure
  emptyCollisionShape:Z => org.domi.furnace.compat.nms.NmsBlockStateFields.emptyCollisionShape pure
class net.minecraft.world.level.block.state.BlockState

# 받침 종류(바닐라 SupportType — 상수마다 몸통이 있는 추상 열거형): 손 BlockStateBase#isFaceSturdy 가 이름으로 받는다. 실행 때는 껍데기(몸통 복사)가 이긴다(12-05).
ref net.minecraft.world.level.block.SupportType
  FULL
  CENTER
  RIGID

# 블록 하위 클래스 필드(12-05): 블록 객체는 블록 표가 ShimCtor 로 만들어 Paper 생성자가 채우는 필드가 비어 있다 — 서버 블록 정의 값으로 잇는다
class net.minecraft.world.level.block.FlowerPotBlock
  potted:Lnet/minecraft/world/level/block/Block; => NmsBlockFields.potted pure
  POTTED_BY_CONTENT = org.domi.furnace.compat.nms.NmsBlockFields.pottedByContent()   # 내용물 → 화분(Paper 는 생성자가 채운다 — 레지스트리에서 처음 쓸 때 짠다, 12-20)
# 발사기 동작의 이벤트(CraftEventFactory#handleBlockDispenseEvent)가 인자로 받는 형식
ref net.minecraft.core.dispenser.BlockSource
  level()
  pos()
ref net.minecraft.core.dispenser.DispenseItemBehavior
  dispense
class net.minecraft.world.level.block.DispenserBlock
  DISPENSER_REGISTRY = org.domi.furnace.compat.nms.NmsDispenserRegistry.create()   # 아이템 → 발사기 동작: 플러그인 put 은 서버 발사기에 후크로, get 은 서버 동작 감싸개(12-20)
class net.minecraft.world.level.block.LiquidBlock
  stateCache:Ljava/util/List; => NmsBlockFields.liquidStates pure
  fluid:Lnet/minecraft/world/level/material/FlowingFluid; => NmsBlockFields.fluid pure
class net.minecraft.world.level.block.GrowingPlantBlock
  growthDirection:Lnet/minecraft/core/Direction; => NmsBlockFields.growthDirection pure
  shape:Lnet/minecraft/world/phys/shapes/VoxelShape; => NmsBlockFields.growingShape pure
  scheduleFluidTicks:Z => NmsBlockFields.scheduleFluidTicks pure
# 3차(12-05): 블록 정의 인자(서버 블록 정의 보고서)·생성자 상수(Paper 바이트코드로 확인)
class net.minecraft.world.level.block.GrowingPlantHeadBlock
  growPerTickProbability:D => NmsBlockFields.growPerTickProbability pure
ref net.minecraft.world.level.block.MultifaceSpreader
  <init>(Lnet/minecraft/world/level/block/MultifaceBlock;)V
ref net.minecraft.world.level.block.state.pattern.BlockPattern
class net.minecraft.world.level.block.GlowLichenBlock
  spreader:Lnet/minecraft/world/level/block/MultifaceSpreader; => NmsBlockFields.lichenSpreader pure
# 게으른 블록 무늬: Paper 도 처음엔 null 이고 getOrCreate… 가 짜 넣는다(쓰는 곳이 모두 Paper 몸통)
class net.minecraft.world.level.block.CarvedPumpkinBlock
  snowGolemBase:Lnet/minecraft/world/level/block/state/pattern/BlockPattern;
  snowGolemFull:Lnet/minecraft/world/level/block/state/pattern/BlockPattern;
  ironGolemBase:Lnet/minecraft/world/level/block/state/pattern/BlockPattern;
  ironGolemFull:Lnet/minecraft/world/level/block/state/pattern/BlockPattern;
class net.minecraft.world.level.block.SaplingBlock
  treeType = null
  treeGrower:Lnet/minecraft/world/level/block/grower/TreeGrower; => NmsBlockFields.treeGrower pure
class net.minecraft.world.level.block.WitherSkullBlock
  witherPatternFull = null
  witherPatternBase = null
class net.minecraft.world.level.block.EndPortalFrameBlock
  portalShape = null
class net.minecraft.world.level.block.AbstractBannerBlock
  color:Lnet/minecraft/world/item/DyeColor; => NmsBlockFields.color pure
class net.minecraft.world.level.block.ShulkerBoxBlock
  color:Lnet/minecraft/world/item/DyeColor; => NmsBlockFields.color pure
class net.minecraft.world.level.block.WoolCarpetBlock
  color:Lnet/minecraft/world/item/DyeColor; => NmsBlockFields.color pure
class net.minecraft.world.level.block.BedBlock
  color:Lnet/minecraft/world/item/DyeColor; => NmsBlockFields.color pure
class net.minecraft.world.level.block.StainedGlassBlock
  color:Lnet/minecraft/world/item/DyeColor; => NmsBlockFields.color pure
class net.minecraft.world.level.block.StainedGlassPaneBlock
  color:Lnet/minecraft/world/item/DyeColor; => NmsBlockFields.color pure
class net.minecraft.world.level.block.InfestedBlock
  hostBlock:Lnet/minecraft/world/level/block/Block; => NmsBlockFields.hostBlock pure
  BLOCK_BY_HOST_BLOCK = org.domi.furnace.compat.nms.NmsBlockFields.infestedByHost()   # 숙주 → 감염 블록(12-20)
  HOST_TO_INFESTED_STATES = new java.util.IdentityHashMap<>()   # Paper 처럼 빈 표에서 시작해 Paper 몸통이 처음 물을 때 채우는 캐시
  INFESTED_TO_HOST_STATES = new java.util.IdentityHashMap<>()
class net.minecraft.world.level.block.ConcretePowderBlock
  concrete:Lnet/minecraft/world/level/block/Block; => NmsBlockFields.concrete pure
class net.minecraft.world.level.block.CoralBlock
  deadBlock:Lnet/minecraft/world/level/block/Block; => NmsBlockFields.deadBlock pure
class net.minecraft.world.level.block.CoralFanBlock
  deadBlock:Lnet/minecraft/world/level/block/Block; => NmsBlockFields.deadBlock pure
class net.minecraft.world.level.block.CoralPlantBlock
  deadBlock:Lnet/minecraft/world/level/block/Block; => NmsBlockFields.deadBlock pure
# 4차(12-20): 정의 인자로 정해지는 생성자 필드
ref net.minecraft.world.level.biome.Biome$Precipitation   # 가마솥 날씨 필드 형식 — Paper 껍데기가 이긴다
ref net.minecraft.world.item.component.SuspiciousStewEffects   # 꽃의 수상한 스튜 효과 — Paper 껍데기가 이긴다
ref net.minecraft.world.item.component.SuspiciousStewEffects$Entry
class net.minecraft.world.level.block.BonemealableFeaturePlacerBlock
  feature:Lnet/minecraft/resources/ResourceKey; => NmsBlockFields.bonemealFeature pure
class net.minecraft.world.level.block.DropExperienceBlock
  xpRange:Lnet/minecraft/util/valueproviders/IntProvider; => NmsBlockFields.xpRange pure
class net.minecraft.world.level.block.piston.PistonBaseBlock
  isSticky:Z => NmsBlockFields.pistonSticky pure
class net.minecraft.world.level.block.FlowerBlock
  suspiciousStewEffects:Lnet/minecraft/world/item/component/SuspiciousStewEffects; => NmsBlockFields.stewEffects pure
class net.minecraft.world.level.block.AbstractCauldronBlock
  interactions:Lnet/minecraft/core/cauldron/CauldronInteraction$InteractionMap; => NmsBlockFields.cauldronInteractions pure
class net.minecraft.core.cauldron.CauldronInteraction
  INTERACTIONS = new it.unimi.dsi.fastutil.objects.Object2ObjectArrayMap<>()
  EMPTY = org.domi.furnace.compat.nms.NmsCauldrons.newMap("empty")
  WATER = org.domi.furnace.compat.nms.NmsCauldrons.newMap("water")
  LAVA = org.domi.furnace.compat.nms.NmsCauldrons.newMap("lava")
  POWDER_SNOW = org.domi.furnace.compat.nms.NmsCauldrons.newMap("powder_snow")
class net.minecraft.world.level.block.LayeredCauldronBlock
  precipitationType:Lnet/minecraft/world/level/biome/Biome$Precipitation; => NmsBlockFields.precipitation pure
class net.minecraft.world.level.block.CoralWallFanBlock
  deadBlock:Lnet/minecraft/world/level/block/Block; => NmsBlockFields.deadBlock pure
class net.minecraft.world.level.block.TripWireBlock
  hook:Lnet/minecraft/world/level/block/Block; => NmsBlockFields.hook pure
class net.minecraft.world.level.block.ChorusFlowerBlock
  plant:Lnet/minecraft/world/level/block/Block; => NmsBlockFields.plant pure
class net.minecraft.world.level.block.BrushableBlock
  turnsInto:Lnet/minecraft/world/level/block/Block; => NmsBlockFields.turnsInto pure
class net.minecraft.world.level.block.CrossCollisionBlock
  shapes:Ljava/util/function/Function; => NmsBlockFields.crossShapes pure
  collisionShapes:Ljava/util/function/Function; => NmsBlockFields.crossCollisionShapes pure
  PROPERTY_BY_DIRECTION = org.domi.furnace.compat.nms.NmsBlockFields.horizontalProperties()
class net.minecraft.world.level.block.StairBlock
  base:Lnet/minecraft/world/level/block/Block; => NmsBlockFields.stairBase pure
  baseState:Lnet/minecraft/world/level/block/state/BlockState; => NmsBlockFields.stairBaseState pure
class net.minecraft.world.level.block.ButtonBlock
  ticksToStayPressed:I => NmsBlockFields.ticksToStayPressed pure
  type:Lnet/minecraft/world/level/block/state/properties/BlockSetType; => NmsBlockFields.blockSetType pure
class net.minecraft.world.level.block.WeightedPressurePlateBlock
  maxWeight:I => NmsBlockFields.maxWeight pure
class net.minecraft.world.level.block.CommandBlock
  automatic:Z => NmsBlockFields.automatic pure
class net.minecraft.world.level.block.CampfireBlock
  spawnParticles:Z => NmsBlockFields.spawnParticles pure
  fireDamage:I => NmsBlockFields.campfireDamage pure
class net.minecraft.world.level.block.TorchBlock
  flameParticle:Lnet/minecraft/core/particles/SimpleParticleType; => NmsBlockFields.flameParticle pure
class net.minecraft.world.level.block.FungusBlock
  requiredBlock:Lnet/minecraft/world/level/block/Block; => NmsBlockFields.requiredBlock pure
  feature:Lnet/minecraft/resources/ResourceKey; => NmsBlockFields.feature pure
class net.minecraft.world.level.block.MushroomBlock
  feature:Lnet/minecraft/resources/ResourceKey; => NmsBlockFields.feature pure
class net.minecraft.world.level.block.AttachedStemBlock
  fruit:Lnet/minecraft/resources/ResourceKey; => NmsBlockFields.fruit pure
  stem:Lnet/minecraft/resources/ResourceKey; => NmsBlockFields.stem pure
  seed:Lnet/minecraft/resources/ResourceKey; => NmsBlockFields.seed pure
class net.minecraft.world.level.block.BaseRailBlock
  isStraight:Z => NmsBlockFields.railStraight pure
class net.minecraft.world.level.block.BaseFireBlock
  fireDamage:F => NmsBlockFields.fireDamage pure
class net.minecraft.world.level.block.FireBlock
  igniteOdds:Lit/unimi/dsi/fastutil/objects/Object2IntMap; => NmsBlockFields.igniteOdds pure
  burnOdds:Lit/unimi/dsi/fastutil/objects/Object2IntMap; => NmsBlockFields.burnOdds pure
class net.minecraft.world.level.block.AbstractChestBlock
  blockEntityType:Ljava/util/function/Supplier; => NmsBlockFields.chestEntityType pure
# 4차(12-05): 블록 묶음·나무·녹 단계·머리 종류 — 정의 인자 이름으로 바닐라 값(껍데기 상수)을 찾는다
class net.minecraft.world.level.block.DoorBlock
  type:Lnet/minecraft/world/level/block/state/properties/BlockSetType; => NmsBlockFields.blockSetType pure
class net.minecraft.world.level.block.TrapDoorBlock
  type:Lnet/minecraft/world/level/block/state/properties/BlockSetType; => NmsBlockFields.blockSetType pure
class net.minecraft.world.level.block.BasePressurePlateBlock
  type:Lnet/minecraft/world/level/block/state/properties/BlockSetType; => NmsBlockFields.blockSetType pure
class net.minecraft.world.level.block.FenceGateBlock
  type:Lnet/minecraft/world/level/block/state/properties/WoodType; => NmsBlockFields.woodType pure
class net.minecraft.world.level.block.SignBlock
  type:Lnet/minecraft/world/level/block/state/properties/WoodType; => NmsBlockFields.woodType pure
class net.minecraft.world.level.block.AbstractSkullBlock
  type:Lnet/minecraft/world/level/block/SkullBlock$Type; => NmsBlockFields.skullType pure
class net.minecraft.world.level.block.WeatheringCopperBulbBlock
  weatherState:Lnet/minecraft/world/level/block/WeatheringCopper$WeatherState; => NmsBlockFields.weatherState pure
class net.minecraft.world.level.block.WeatheringCopperDoorBlock
  weatherState:Lnet/minecraft/world/level/block/WeatheringCopper$WeatherState; => NmsBlockFields.weatherState pure
class net.minecraft.world.level.block.WeatheringCopperFullBlock
  weatherState:Lnet/minecraft/world/level/block/WeatheringCopper$WeatherState; => NmsBlockFields.weatherState pure
class net.minecraft.world.level.block.WeatheringCopperGrateBlock
  weatherState:Lnet/minecraft/world/level/block/WeatheringCopper$WeatherState; => NmsBlockFields.weatherState pure
class net.minecraft.world.level.block.WeatheringCopperSlabBlock
  weatherState:Lnet/minecraft/world/level/block/WeatheringCopper$WeatherState; => NmsBlockFields.weatherState pure
class net.minecraft.world.level.block.WeatheringCopperStairBlock
  weatherState:Lnet/minecraft/world/level/block/WeatheringCopper$WeatherState; => NmsBlockFields.weatherState pure
class net.minecraft.world.level.block.WeatheringCopperTrapDoorBlock
  weatherState:Lnet/minecraft/world/level/block/WeatheringCopper$WeatherState; => NmsBlockFields.weatherState pure
ref net.minecraft.world.level.block.state.properties.BlockSetType
  values
  name()Ljava/lang/String;
ref net.minecraft.world.level.block.state.properties.WoodType
  values
  name()Ljava/lang/String;
ref net.minecraft.world.level.block.WeatheringCopper$WeatherState
  values
  getSerializedName
class net.minecraft.world.level.block.SkullBlock$Type
  TYPES = org.domi.furnace.compat.nms.NmsSkullTypes.table()   # 이름 → 머리 종류: 바닐라는 블록 표를 만들 때 Types 상수가 채운다(12-22)
class net.minecraft.world.level.block.ComposterBlock
  COMPOSTABLES = org.domi.furnace.compat.nms.NmsBlockFields.compostables()   # 바닐라는 부트스트랩이 채운다 — 서버 퇴비 표를 처음 볼 때 짠다(12-22)
ref net.minecraft.world.level.block.SkullBlock$Types
  values
  getSerializedName
ref net.minecraft.world.level.block.SoundType
  getVolume
  getPitch
  getBreakSound
  getStepSound
  getPlaceSound
  getHitSound
  getFallSound
ref net.minecraft.world.level.block.state.properties.BlockSetType$PressurePlateSensitivity
# 블록 속성 묶음(12-05): 손 Block(Properties) 생성자가 이름으로 받고, NmsBlockFields.properties 가 서버 블록 표로 다시 짠다(빌더는 Paper 몸통)
ref net.minecraft.world.level.block.state.BlockBehaviour$Properties
  of
  mapColor(Ljava/util/function/Function;)Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;
  noCollission
  noOcclusion
  friction(F)Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;
  speedFactor(F)Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;
  jumpFactor(F)Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;
  sound
  lightLevel
  destroyTime(F)Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;
  explosionResistance(F)Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;
  requiresCorrectToolForDrops()Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;
  randomTicks
  dynamicShape()Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;
  noLootTable
  overrideLootTable(Ljava/util/Optional;)Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;
  ignitedByLava()Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;
  requiredFeatures([Lnet/minecraft/world/flag/FeatureFlag;)Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;
  liquid()Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;
  forceSolidOn()Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;
  forceSolidOff()Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;
  pushReaction(Lnet/minecraft/world/level/material/PushReaction;)Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;
  air
  isValidSpawn(Lnet/minecraft/world/level/block/state/BlockBehaviour$StateArgumentPredicate;)Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;
  isRedstoneConductor(Lnet/minecraft/world/level/block/state/BlockBehaviour$StatePredicate;)Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;
  isSuffocating(Lnet/minecraft/world/level/block/state/BlockBehaviour$StatePredicate;)Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;
  isViewBlocking(Lnet/minecraft/world/level/block/state/BlockBehaviour$StatePredicate;)Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;
  hasPostProcess(Lnet/minecraft/world/level/block/state/BlockBehaviour$StatePredicate;)Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;
  emissiveRendering(Lnet/minecraft/world/level/block/state/BlockBehaviour$StatePredicate;)Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;
  offsetType
  noTerrainParticles
  setId
  overrideDescription
  instrument(Lnet/minecraft/world/level/block/state/properties/NoteBlockInstrument;)Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;
  replaceable()Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;
ref net.minecraft.world.level.block.state.BlockBehaviour$StatePredicate
  test
ref net.minecraft.world.level.block.state.BlockBehaviour$StateArgumentPredicate
  test
ref net.minecraft.world.level.block.state.BlockBehaviour$OffsetFunction
  evaluate
ref net.minecraft.world.level.block.state.BlockBehaviour$OffsetType
  NONE
  XZ
  XYZ
class net.minecraft.world.level.block.AmethystClusterBlock
  height:F => NmsBlockFields.amethystHeight pure
  width:F => NmsBlockFields.amethystWidth pure
ref net.minecraft.util.ColorRGBA
  <init>(I)V
class net.minecraft.world.level.block.ColoredFallingBlock
  dustColor:Lnet/minecraft/util/ColorRGBA; => NmsBlockFields.dustColor pure
class net.minecraft.world.level.block.CandleCakeBlock
  candleBlock:Lnet/minecraft/world/level/block/CandleBlock; => NmsBlockFields.candleBlock pure
class net.minecraft.world.level.block.MultifaceBlock
  canRotate:Z => NmsBlockFields.multifaceTurns pure
  canMirrorX:Z => NmsBlockFields.multifaceTurns pure
  canMirrorZ:Z => NmsBlockFields.multifaceTurns pure
class net.minecraft.world.level.block.SculkVeinBlock
  veinSpreader:Lnet/minecraft/world/level/block/MultifaceSpreader; => NmsBlockFields.veinSpreader pure
  sameSpaceSpreader:Lnet/minecraft/world/level/block/MultifaceSpreader; => NmsBlockFields.sameSpaceSpreader pure
# 블록 코덱이 쓰는 형(12-23)
ref net.minecraft.world.level.block.grower.TreeGrower
ref net.minecraft.core.cauldron.CauldronInteraction$InteractionMap
