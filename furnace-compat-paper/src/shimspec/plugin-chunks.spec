# 플러그인이 직접 만든 청크(2026-12-22, 설계 docs/compat/plugin-made-chunks-2026-12-22.md): ChunkAccess·ProtoChunk 의 Paper 생성자로 만든 것은 서버와 이어지지
# 않는 바닐라 청크다. 손 조각이 쥐는 필드·생성자의 형식들.
ref io.papermc.paper.chunk.system.poi.PoiChunk
  <init>(Lnet/minecraft/server/level/ServerLevel;IIII[Lnet/minecraft/world/entity/ai/village/poi/PoiSection;)V
  getSection
  save
  parse
  minSection
  maxSection
ref io.papermc.paper.util.maplist.IteratorSafeOrderedReferenceSet
  <init>()V
  add
ref net.minecraft.world.level.chunk.UpgradeData
  EMPTY
ref net.minecraft.world.level.chunk.CarvingMask
ref net.minecraft.world.level.levelgen.NoiseChunk
ref net.minecraft.world.ticks.TickContainerAccess
ref net.minecraft.world.ticks.SerializableTickContainer
ref net.minecraft.world.ticks.ProtoChunkTicks
  <init>
  scheduledTicks
ref net.minecraft.world.level.lighting.ChunkSkyLightSources
  <init>
  fillFrom
ref ca.spottedleaf.starlight.common.light.SWMRNibbleArray
  <init>([B)V
  <init>([BZ)V
# 플러그인이 직접 만든 LevelChunk(2026-12-23) — 월드에 없는 청크의 게임 이벤트 묶음과 저장할 예약 틱
ref net.minecraft.world.level.gameevent.EuclideanGameEventListenerRegistry
  <init>
ref net.minecraft.world.level.gameevent.EuclideanGameEventListenerRegistry$OnEmptyAction
  apply
ref net.minecraft.world.level.chunk.ChunkAccess$TicksToSave
  <init>
