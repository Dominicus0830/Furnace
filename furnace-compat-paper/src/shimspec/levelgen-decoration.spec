# 바이옴 장식 다리(2026-12-20): 서버 내장 월드젠 JSON 을 Paper 객체로 옮기는 손 코드(NmsWorldgenJson)가 부르는 Paper 공장·생성자의 컴파일용 틀.
# 실행 때는 전체 껍데기(Paper 몸통)가 이긴다. DFU 없이 만들므로 코덱은 쓰지 않는다. 설계 docs/compat/biome-decoration-bridge-2026-12-20.md
ref net.minecraft.world.level.levelgen.placement.PlacementModifier
ref net.minecraft.world.level.levelgen.placement.CountPlacement
  of(Lnet/minecraft/util/valueproviders/IntProvider;)Lnet/minecraft/world/level/levelgen/placement/CountPlacement;
ref net.minecraft.world.level.levelgen.placement.RarityFilter
  onAverageOnceEvery
ref net.minecraft.world.level.levelgen.placement.HeightmapPlacement
  onHeightmap
ref net.minecraft.world.level.levelgen.placement.InSquarePlacement
  spread
ref net.minecraft.world.level.levelgen.placement.BiomeFilter
  biome
ref net.minecraft.world.level.levelgen.placement.BlockPredicateFilter
  forPredicate
ref net.minecraft.world.level.levelgen.placement.SurfaceWaterDepthFilter
  forMaxDepth
ref net.minecraft.world.level.levelgen.placement.NoiseThresholdCountPlacement
  of
ref net.minecraft.world.level.levelgen.placement.NoiseBasedCountPlacement
  of
ref net.minecraft.world.level.levelgen.placement.CountOnEveryLayerPlacement
  of(Lnet/minecraft/util/valueproviders/IntProvider;)Lnet/minecraft/world/level/levelgen/placement/CountOnEveryLayerPlacement;
ref net.minecraft.world.level.levelgen.placement.EnvironmentScanPlacement
  scanningFor(Lnet/minecraft/core/Direction;Lnet/minecraft/world/level/levelgen/blockpredicates/BlockPredicate;Lnet/minecraft/world/level/levelgen/blockpredicates/BlockPredicate;I)Lnet/minecraft/world/level/levelgen/placement/EnvironmentScanPlacement;
ref net.minecraft.world.level.levelgen.placement.RandomOffsetPlacement
  of
ref net.minecraft.world.level.levelgen.placement.SurfaceRelativeThresholdFilter
  of
# shimtry ref net.minecraft.world.level.levelgen.placement.CarvingMaskPlacement
# shimtry   forStep
ref net.minecraft.world.level.levelgen.placement.FixedPlacement
  of
ref net.minecraft.world.level.levelgen.placement.HeightRangePlacement
  of
ref net.minecraft.world.level.levelgen.VerticalAnchor
  absolute
  aboveBottom
  belowTop
ref net.minecraft.world.level.levelgen.heightproviders.HeightProvider
ref net.minecraft.world.level.levelgen.heightproviders.ConstantHeight
  of
ref net.minecraft.world.level.levelgen.heightproviders.UniformHeight
  of
ref net.minecraft.world.level.levelgen.heightproviders.TrapezoidHeight
  of(Lnet/minecraft/world/level/levelgen/VerticalAnchor;Lnet/minecraft/world/level/levelgen/VerticalAnchor;I)Lnet/minecraft/world/level/levelgen/heightproviders/TrapezoidHeight;
ref net.minecraft.world.level.levelgen.heightproviders.BiasedToBottomHeight
  of
ref net.minecraft.world.level.levelgen.heightproviders.VeryBiasedToBottomHeight
  of
ref net.minecraft.world.level.levelgen.heightproviders.WeightedListHeight
  <init>
ref net.minecraft.util.valueproviders.BiasedToBottomInt
  of
  sample
  getMinValue
  getMaxValue
ref net.minecraft.util.valueproviders.ClampedInt
  of
  sample
  getMinValue
  getMaxValue
ref net.minecraft.util.valueproviders.ClampedNormalInt
  of
  sample(Lnet/minecraft/util/RandomSource;)I
  getMinValue
  getMaxValue
ref net.minecraft.util.valueproviders.WeightedListInt
  <init>
  sample
  getMinValue
  getMaxValue
ref net.minecraft.util.valueproviders.FloatProvider
ref net.minecraft.util.valueproviders.ConstantFloat
  of
ref net.minecraft.util.valueproviders.UniformFloat
  of
ref net.minecraft.util.valueproviders.ClampedNormalFloat
  of
ref net.minecraft.util.valueproviders.TrapezoidFloat
  of
ref net.minecraft.world.level.levelgen.blockpredicates.BlockPredicate
  allOf(Ljava/util/List;)Lnet/minecraft/world/level/levelgen/blockpredicates/BlockPredicate;
  anyOf(Ljava/util/List;)Lnet/minecraft/world/level/levelgen/blockpredicates/BlockPredicate;
  matchesBlocks(Lnet/minecraft/core/Vec3i;Ljava/util/List;)Lnet/minecraft/world/level/levelgen/blockpredicates/BlockPredicate;
  matchesTag(Lnet/minecraft/core/Vec3i;Lnet/minecraft/tags/TagKey;)Lnet/minecraft/world/level/levelgen/blockpredicates/BlockPredicate;
  matchesFluids(Lnet/minecraft/core/Vec3i;Ljava/util/List;)Lnet/minecraft/world/level/levelgen/blockpredicates/BlockPredicate;
  not
  replaceable(Lnet/minecraft/core/Vec3i;)Lnet/minecraft/world/level/levelgen/blockpredicates/BlockPredicate;
  wouldSurvive
  hasSturdyFace(Lnet/minecraft/core/Vec3i;Lnet/minecraft/core/Direction;)Lnet/minecraft/world/level/levelgen/blockpredicates/BlockPredicate;
  solid(Lnet/minecraft/core/Vec3i;)Lnet/minecraft/world/level/levelgen/blockpredicates/BlockPredicate;
  insideWorld
  alwaysTrue
  unobstructed(Lnet/minecraft/core/Vec3i;)Lnet/minecraft/world/level/levelgen/blockpredicates/BlockPredicate;
ref net.minecraft.world.level.levelgen.carver.CarverConfiguration
ref net.minecraft.world.level.levelgen.carver.CarverDebugSettings
  DEFAULT
  getAirState
  getWaterState
  getLavaState
  getBarrierState
  of(ZLnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/level/levelgen/carver/CarverDebugSettings;
ref net.minecraft.world.level.levelgen.carver.CaveCarverConfiguration
  <init>(FLnet/minecraft/world/level/levelgen/heightproviders/HeightProvider;Lnet/minecraft/util/valueproviders/FloatProvider;Lnet/minecraft/world/level/levelgen/VerticalAnchor;Lnet/minecraft/world/level/levelgen/carver/CarverDebugSettings;Lnet/minecraft/core/HolderSet;Lnet/minecraft/util/valueproviders/FloatProvider;Lnet/minecraft/util/valueproviders/FloatProvider;Lnet/minecraft/util/valueproviders/FloatProvider;)V
ref net.minecraft.world.level.levelgen.carver.CanyonCarverConfiguration
  <init>(FLnet/minecraft/world/level/levelgen/heightproviders/HeightProvider;Lnet/minecraft/util/valueproviders/FloatProvider;Lnet/minecraft/world/level/levelgen/VerticalAnchor;Lnet/minecraft/world/level/levelgen/carver/CarverDebugSettings;Lnet/minecraft/core/HolderSet;Lnet/minecraft/util/valueproviders/FloatProvider;Lnet/minecraft/world/level/levelgen/carver/CanyonCarverConfiguration$CanyonShapeConfiguration;)V
ref net.minecraft.world.level.levelgen.carver.CanyonCarverConfiguration$CanyonShapeConfiguration
  <init>
ref net.minecraft.world.level.levelgen.carver.WorldCarver
  CAVE
  NETHER_CAVE
  CANYON
ref net.minecraft.world.level.levelgen.carver.ConfiguredWorldCarver
  <init>
# 2단계(2026-12-20): 지형지물 설정 — 무작위 조각(꽃 목록·뼛가루 꽃)과 하위 지형지물을 내놓는 선택기 셋
ref net.minecraft.world.level.levelgen.feature.configurations.RandomPatchConfiguration
  <init>
ref net.minecraft.world.level.levelgen.feature.WeightedPlacedFeature
  <init>
ref net.minecraft.world.level.levelgen.feature.configurations.RandomFeatureConfiguration
  <init>
ref net.minecraft.world.level.levelgen.feature.configurations.SimpleRandomFeatureConfiguration
  <init>
ref net.minecraft.world.level.levelgen.feature.configurations.RandomBooleanFeatureConfiguration
  <init>
