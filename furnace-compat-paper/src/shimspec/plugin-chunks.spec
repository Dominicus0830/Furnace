# 플러그인이 직접 만든 청크(2026-12-22, 설계 docs/compat/plugin-made-chunks-2026-12-22.md): ChunkAccess·ProtoChunk 의 Paper 생성자로 만든 것은 서버와 이어지지
# 않는 바닐라 청크다. 손 조각이 쥐는 필드·생성자의 형식들.
ref net.minecraft.world.level.chunk.UpgradeData
  EMPTY
ref net.minecraft.world.level.chunk.CarvingMask
ref net.minecraft.world.level.levelgen.NoiseChunk
ref net.minecraft.world.ticks.TickContainerAccess
ref net.minecraft.world.ticks.SerializableTickContainer
ref net.minecraft.world.ticks.ProtoChunkTicks
  <init>
  scheduledTicks
ref ca.spottedleaf.moonrise.patches.starlight.light.SWMRNibbleArray
  <init>([B)V
  <init>([BZ)V
ref net.minecraft.world.level.chunk.status.ChunkType
  PROTOCHUNK
  LEVELCHUNK
ref net.minecraft.util.StaticCache2D
ref net.minecraft.world.level.chunk.status.ChunkStatusTask
  doWork
ref net.minecraft.world.level.chunk.status.ChunkStatusTasks
  passThrough
  initializeLight
  light
  generateSpawn
# 플러그인이 직접 만든 LevelChunk(2026-12-23) — 월드에 없는 청크의 게임 이벤트 묶음과 저장할 예약 틱
ref net.minecraft.world.level.gameevent.EuclideanGameEventListenerRegistry
  <init>
ref net.minecraft.world.level.gameevent.EuclideanGameEventListenerRegistry$OnEmptyAction
  apply
# shimtry ref net.minecraft.world.level.chunk.ChunkAccess$TicksToSave
# shimtry   <init>
