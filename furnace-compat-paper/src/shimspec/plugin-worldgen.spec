# 플러그인이 만든 월드 생성기·구조물 시작점(2026-12-22, 설계 docs/compat/plugin-world-generation-2026-12-22.md): 손 조각이 두 갈래(서버 것 · 플러그인 것)로
# 나뉘고 플러그인 쪽은 Paper 몸통이다. 여기는 손 코드가 쓰는 형식의 틀 — 실행 때는 전체 껍데기(Paper)가 이긴다.
ref net.minecraft.world.level.levelgen.Aquifer
ref net.minecraft.world.level.levelgen.Aquifer$FluidPicker
ref net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings
  <init>(Ljava/util/Optional;Lnet/minecraft/core/Holder;Ljava/util/List;)V
  createLakesList
  getLayersInfo
  setDecoration
  setAddLakes
  updateLayers
ref net.minecraft.world.level.levelgen.flat.FlatLayerInfo
  <init>
ref net.minecraft.world.level.biome.FeatureSorter
  buildFeaturesPerStep
ref net.minecraft.world.level.biome.FeatureSorter$StepFeatureData
ref net.minecraft.world.level.chunk.storage.ChunkScanAccess
ref net.minecraft.world.level.levelgen.structure.StructureSpawnOverride
ref net.minecraft.world.level.levelgen.structure.StructureSpawnOverride$BoundingBoxType
ref net.minecraft.world.level.levelgen.structure.placement.StructurePlacement
ref net.minecraft.world.level.levelgen.structure.StructureSet
ref net.minecraft.world.level.chunk.ChunkGeneratorStructureState
  createForNormal
  createForFlat
ref net.minecraft.world.level.levelgen.structure.StructureCheck
  <init>
  checkStart
  onStructureLoad
  incrementReference
ref net.minecraft.world.level.levelgen.structure.StructureCheckResult
  START_PRESENT
  START_NOT_PRESENT
  CHUNK_LOAD_NEEDED
ref net.minecraft.world.level.levelgen.structure.StructurePiece
  getBoundingBox
ref net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer
  pieces()Ljava/util/List;
  isEmpty
  load
ref net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext
  <init>
