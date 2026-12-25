# 서버 사용자 캐시(2026-12-18): MinecraftServer#getProfileCache 는 껍데기 GameProfileCache 의 하위 클래스 NmsProfileCache 가
# 서버 usercache.json 을 읽고 쓴다. 덮는 공개 메서드와 생성자를 틀에 적는다(나머지는 Paper 몸통 그대로).
ref net.minecraft.server.players.GameProfileCache
  <init>(Lcom/mojang/authlib/GameProfileRepository;Ljava/io/File;)V
  add
  getProfileIfCached
  get(Ljava/lang/String;)Ljava/util/Optional;
  get(Ljava/util/UUID;)Ljava/util/Optional;
  getAsync
  setExecutor
  clearExecutor
  save

# /perf 기록 중 getProfiler 가 주는 NmsPerfProfiler(ProfilerFiller 구현, level-chunk.spec 의 ref 틀)의 markForCharting 인자 형식
class net.minecraft.util.profiling.metrics.MetricCategory
  PATH_FINDING = ("pathfinding")
  EVENT_LOOPS = ("event-loops")
  CONSECUTIVE_EXECUTORS
  TICK_LOOP = ("ticking")
  JVM = ("jvm")
  CHUNK_RENDERING = ("chunk rendering")
  CHUNK_RENDERING_DISPATCHING = ("chunk rendering dispatching")
  CPU = ("cpu")
  GPU = ("gpu")
# shimtry   PATH_FINDING = ("pathfinding")
# shimtry   EVENT_LOOPS = ("event-loops")
# shimtry   MAIL_BOXES = ("mailboxes")
# shimtry   TICK_LOOP = ("ticking")
# shimtry   JVM = ("jvm")
# shimtry   CHUNK_RENDERING = ("chunk rendering")
# shimtry   CHUNK_RENDERING_DISPATCHING = ("chunk rendering dispatching")
# shimtry   CPU = ("cpu")
# shimtry   GPU = ("gpu")
