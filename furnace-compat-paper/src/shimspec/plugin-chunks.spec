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

# 청크 IO 스레드(RegionFileIOThread)의 상위와 그 줄 — 몸통은 Paper 것(청크 작업 자체는 서버가 한다)
ref ca.spottedleaf.concurrentutil.executor.standard.PrioritisedQueueExecutorThread
  <init>(Lca/spottedleaf/concurrentutil/executor/standard/PrioritisedExecutor;)V
ref ca.spottedleaf.concurrentutil.executor.standard.PrioritisedThreadedTaskQueue
  <init>

# 청크 엔티티 묶음의 저장 꼴(ChunkEntitySlices#save) — 몸통은 Paper 것
ref net.minecraft.world.level.chunk.storage.EntityStorage
  saveEntityChunk(Ljava/util/List;Lnet/minecraft/world/level/ChunkPos;Lnet/minecraft/server/level/ServerLevel;)Lnet/minecraft/nbt/CompoundTag;
  close()V

# 청크 자리(NewChunkHolder)가 돌려주는 종류 — 서버에는 따로 도는 불러오기 일이 없어 늘 null
ref io.papermc.paper.chunk.system.scheduling.ChunkLoadTask$EntityDataLoadTask
ref io.papermc.paper.chunk.system.scheduling.ChunkLoadTask$PoiDataLoadTask
ref io.papermc.paper.chunk.system.scheduling.ChunkLoadTask$CallbackDataLoadTask
ref io.papermc.paper.chunk.system.scheduling.GenericDataLoadTask
ref io.papermc.paper.chunk.system.scheduling.ChunkProgressionTask

# 엔티티 하나씩 넘기기(EntityLookup#get)
ref net.minecraft.util.AbortableIterationConsumer
  accept(Ljava/lang/Object;)Lnet/minecraft/util/AbortableIterationConsumer$Continuation;
ref net.minecraft.util.AbortableIterationConsumer$Continuation
  shouldAbort()Z
