# 구조물 템플릿 저장소(2026-12-22, 설계 docs/compat/structure-templates-2026-12-22.md): StructureTemplateManager 손 조각의 structureRepository 가
# 서버 저장소의 보기(NmsTemplateRepository)다. 템플릿 객체는 Paper 몸통 그대로 — 보기가 NBT 로 서버 템플릿과 주고받는다.
ref net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate
  palettes
  entityInfoList
  persistentDataContainer
  <init>
  getSize()Lnet/minecraft/core/Vec3i;
  setAuthor
  getAuthor
  save
  load
ref net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate$Palette
  blocks()Ljava/util/List;
ref net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate$StructureBlockInfo
  pos()Lnet/minecraft/core/BlockPos;
  state()Lnet/minecraft/world/level/block/state/BlockState;
  nbt()Lnet/minecraft/nbt/CompoundTag;
ref net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate$StructureEntityInfo
# 플러그인이 건넨 NMS 레벨을 생성 영역으로 볼 때(NmsDecorationRegion)
ref net.minecraft.world.entity.EntitySpawnReason
  COMMAND
  DISPENSER
  LOAD
  STRUCTURE
ref net.minecraft.world.level.levelgen.WorldgenRandom
  <init>
  setDecorationSeed
ref net.minecraft.world.entity.SpawnGroupData
