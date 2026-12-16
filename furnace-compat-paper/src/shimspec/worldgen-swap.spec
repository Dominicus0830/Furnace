# 생성기 바꿔 끼우기(Terra, 2026-12-16): 플러그인 ChunkGenerator·BiomeSource 하위 클래스가 재정의하는 메서드의 서명 형식과,
# 플러그인이 만드는 값 형식의 컴파일용 틀. 실행 때는 전체 껍데기(Paper)가 이긴다. 설계 docs/feature-parity/compat-nms-generator-swap-design-2026-12-16.md
ref net.minecraft.world.level.levelgen.GenerationStep$Carving
ref net.minecraft.world.level.levelgen.blending.Blender
ref net.minecraft.world.level.levelgen.DensityFunction
ref net.minecraft.world.level.levelgen.DensityFunction$FunctionContext
  blockX
  blockY
  blockZ
ref net.minecraft.world.level.levelgen.DensityFunction$SinglePointContext
ref net.minecraft.world.level.biome.Climate
ref net.minecraft.world.level.biome.Climate$Sampler
ref net.minecraft.world.level.chunk.status.WorldGenContext
  <init>
  level()Lnet/minecraft/server/level/ServerLevel;
  generator()Lnet/minecraft/world/level/chunk/ChunkGenerator;
  structureManager()Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplateManager;
  lightEngine()Lnet/minecraft/server/level/ThreadedLevelLightEngine;
  mainThreadMailBox()Lnet/minecraft/util/thread/ProcessorHandle;
ref net.minecraft.world.level.NoiseColumn
  <init>
  getBlock
  setBlock
ref net.minecraft.world.level.levelgen.DensityFunctions$BeardifierOrMarker
