# 서버 레벨의 예약 틱(2026-12-18): ServerLevel#getBlockTicks·getFluidTicks 가 서버 예약 틱에 건 LevelTicks 하위 클래스(NmsLevelTicks)를 준다.
# 껍데기 LevelTicks 의 진짜 생성자로 빈 것을 만든 뒤 서버 상태를 읽고 쓰는 멤버를 덮는다 — 플러그인이 직접 만든 LevelTicks 는 Paper 몸통 그대로.
ref net.minecraft.world.ticks.LevelTicks
  <init>
  schedule
  hasScheduledTick
  willTickThisTick
  count
ref net.minecraft.world.ticks.ScheduledTick
  type()Ljava/lang/Object;
  pos()Lnet/minecraft/core/BlockPos;
  triggerTick()J
  priority()Lnet/minecraft/world/ticks/TickPriority;
  <init>(Ljava/lang/Object;Lnet/minecraft/core/BlockPos;JLnet/minecraft/world/ticks/TickPriority;J)V
# 청크마다의 예약 틱(LevelChunk.getBlockTicks·getFluidTicks, 2026-12-23) — 로드된 청크는 서버 큐의 보기(NmsChunkTicks), 저장된 청크는 Paper 몸통 그대로
ref net.minecraft.world.ticks.LevelChunkTicks
  <init>()V
  <init>(Ljava/util/List;)V
  schedule
  setOnTickAdded
  peek
  poll
  hasScheduledTick
  removeIf
  getAll
  count
  save(JLjava/util/function/Function;)Lnet/minecraft/nbt/ListTag;
  unpack
  load
# 게임 이벤트 듣는 이(LevelChunk.getListenerRegistry, 2026-12-23) — 서버 구역 목록의 보기(NmsGameEventRegistry)
ref net.minecraft.world.level.gameevent.GameEventListenerRegistry
  isEmpty
  register
  unregister
  visitInRangeListeners
ref net.minecraft.world.level.gameevent.GameEventListenerRegistry$ListenerVisitor
  visit
class net.minecraft.world.level.gameevent.GameEventListener
  getListenerSource
  getListenerRadius
  handleGameEvent
  getDeliveryMode -> @hand pure
ref net.minecraft.world.level.gameevent.GameEventListener$DeliveryMode
  UNSPECIFIED
  BY_DISTANCE
# 빛 엔진 한 층(2026-12-23) — 플러그인이 직접 만든 엔진이 쥐는 형식들
class net.minecraft.world.level.lighting.LightEngine
ref net.minecraft.world.level.lighting.DataLayerStorageMap
ref net.minecraft.world.level.lighting.LayerLightSectionStorage
ref net.minecraft.world.level.lighting.BlockLightEngine
  <init>(Lnet/minecraft/world/level/chunk/LightChunkGetter;)V
  propagateLightSources(Lnet/minecraft/world/level/ChunkPos;)V
ref net.minecraft.world.level.lighting.SkyLightEngine
  <init>(Lnet/minecraft/world/level/chunk/LightChunkGetter;)V
  propagateLightSources(Lnet/minecraft/world/level/ChunkPos;)V
class net.minecraft.world.level.chunk.LightChunkGetter
ref net.minecraft.util.thread.ProcessorMailbox
  tell(Ljava/lang/Object;)V
  run()V
  close()V
ref net.minecraft.server.level.ChunkTaskPriorityQueueSorter
  close()V
ref net.minecraft.server.level.ChunkTaskPriorityQueueSorter$Message
# 예약 함수(PrimaryLevelData.getScheduledEvents, 2026-12-23) — 서버 큐의 보기(NmsScheduledEvents)
ref net.minecraft.world.level.timers.TimerQueue
  <init>(Lnet/minecraft/world/level/timers/TimerCallbacks;)V
  <init>(Lnet/minecraft/world/level/timers/TimerCallbacks;Ljava/util/stream/Stream;)V
  schedule
  remove
  getEventsIds
  store
  tick
ref net.minecraft.world.level.timers.TimerCallbacks
  SERVER_CALLBACKS
  serialize
  deserialize
ref net.minecraft.world.level.timers.TimerCallback
# level.dat 의 Data 묶음 읽기·쓰기(PrimaryLevelData.parse·createTag, 2026-12-23)
ref net.minecraft.world.level.storage.LevelVersion
  parse
  levelDataVersion()I
ref net.minecraft.core.UUIDUtil
  CODEC
ref net.minecraft.world.level.levelgen.WorldDimensions
ref net.minecraft.world.level.levelgen.WorldGenSettings
  encode(Lcom/mojang/serialization/DynamicOps;Lnet/minecraft/world/level/levelgen/WorldOptions;Lnet/minecraft/world/level/levelgen/WorldDimensions;)Lcom/mojang/serialization/DataResult;
# 포털 찾기(ServerLevel.getPortalForcer, 2026-12-23) — Paper 몸통이 관심 지점·블록을 레벨로 읽는다
ref net.minecraft.world.level.portal.PortalForcer
  <init>
ref net.minecraft.world.level.gameevent.PositionSourceType
  fromNetwork
  toNetwork
# 그림 종류 등록(2026-12-27) — BuiltInRegistries.bootStrap 을 다시 부를 때의 첫 일
ref net.minecraft.world.entity.decoration.PaintingVariants
  bootstrap(Lnet/minecraft/core/Registry;)Lnet/minecraft/world/entity/decoration/PaintingVariant;
