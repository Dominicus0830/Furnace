# 레벨·청크·저장 영역(5번) — 손 shim 을 명세 형식으로 옮긴 것(영역 스레드, 2026-11-27). 머리는 잠금, 몸통은 src/shims/java 조각. 멤버 줄은 아직 없다
import org.domi.furnace.compat.nms.NmsLevelFields
class net.minecraft.world.level.BlockGetter
class net.minecraft.world.level.ChunkPos
class net.minecraft.world.level.GameRules
class net.minecraft.world.level.ItemLike
class net.minecraft.world.level.LevelTimeAccess
  dayTime                                                  # 바닐라가 추상 — 추상 선언(Paper 몸통 getMoonPhase·getTimeOfDay 가 부른다, 손 LevelAccessor 가 구현)
class net.minecraft.world.level.LevelHeightAccessor
class net.minecraft.world.level.LevelSettings
class net.minecraft.world.level.StructureManager
class net.minecraft.world.level.biome.Biome
class net.minecraft.world.level.biome.BiomeManager
class net.minecraft.world.level.biome.BiomeSource
  collectPossibleBiomes                                    # 바닐라가 추상 — 추상 선언(손 조각의 possibleBiomes 가 부른다)
  getNoiseBiome                                            # 바닐라가 추상 — 추상 선언(Terra 생성기 바꿔 끼우기가 바뀐 바이옴 원천을 부른다)
class net.minecraft.world.level.biome.BiomeSpecialEffects
class net.minecraft.world.level.biome.Biomes
# 바이옴 몹 스폰(2026-12-23): 서버 정의와 바닐라 목록 사이는 NmsMobSpawns
class net.minecraft.world.level.biome.MobSpawnSettings
ref net.minecraft.world.level.biome.MobSpawnSettings$SpawnerData
  <init>(Lnet/minecraft/world/entity/EntityType;II)V
  type()Lnet/minecraft/world/entity/EntityType;
  minCount()I
  maxCount()I
ref net.minecraft.world.level.biome.MobSpawnSettings$MobSpawnCost
  <init>(DD)V
  energyBudget()D
  charge()D
class net.minecraft.world.level.border.BorderStatus
  GROWING
  SHRINKING
  STATIONARY
ref net.minecraft.world.level.border.BorderChangeListener
  onSetSize
  onLerpSize
  onSetCenter
  onSetWarningTime
  onSetWarningBlocks
  onSetDamagePerBlock
  onSetSafeZone
class net.minecraft.world.level.border.WorldBorder
# 블렌딩 자료(옛 판 청크 이어 붙이기) — Furnace 는 옛 판 청크를 받지 않아 늘 없다(ChunkAccess#getBlendingData 의 반환 형식)
ref net.minecraft.world.level.levelgen.blending.BlendingData
class net.minecraft.world.level.chunk.ChunkAccess
class net.minecraft.world.level.chunk.ChunkGenerator
  fillFromNoise                                            # 바닐라가 추상 — 추상 선언(Terra 생성기 바꿔 끼우기가 바뀐 생성기를 부른다)
  buildSurface                                             # 바닐라가 추상 — 추상 선언(Terra 생성기 바꿔 끼우기가 바뀐 생성기를 부른다)
  applyCarvers                                             # 바닐라가 추상 — 추상 선언(Terra 생성기 바꿔 끼우기가 바뀐 생성기를 부른다)
  spawnOriginalMobs                                        # 바닐라가 추상 — 추상 선언(Terra 생성기 바꿔 끼우기가 바뀐 생성기를 부른다)
  getGenDepth                                              # 바닐라가 추상 — 추상 선언(Terra 생성기 바꿔 끼우기가 바뀐 생성기를 부른다)
  getSeaLevel                                              # 바닐라가 추상 — 추상 선언(Terra 생성기 바꿔 끼우기가 바뀐 생성기를 부른다)
  getMinY                                                  # 바닐라가 추상 — 추상 선언(Terra 생성기 바꿔 끼우기가 바뀐 생성기를 부른다)
  getBaseHeight                                            # 바닐라가 추상 — 추상 선언(Terra 생성기 바꿔 끼우기가 바뀐 생성기를 부른다)
  getBaseColumn                                            # 바닐라가 추상 — 추상 선언(Terra 생성기 바꿔 끼우기가 바뀐 생성기를 부른다)
class net.minecraft.world.level.chunk.DataLayer
class net.minecraft.world.level.chunk.GlobalPalette
class net.minecraft.world.level.chunk.HashMapPalette
class net.minecraft.world.level.chunk.LevelChunk
class net.minecraft.world.level.chunk.LevelChunkSection
class net.minecraft.world.level.chunk.LinearPalette
class net.minecraft.world.level.chunk.MissingPaletteEntryException
class net.minecraft.world.level.chunk.Palette
class net.minecraft.world.level.chunk.PaletteResize
class net.minecraft.world.level.chunk.PalettedContainer
class net.minecraft.world.level.chunk.PalettedContainerRO
ref net.minecraft.world.level.chunk.Strategy
ref net.minecraft.world.level.chunk.PalettedContainerFactory
  create
class net.minecraft.world.level.chunk.SingleValuePalette
class net.minecraft.world.level.chunk.status.ChunkDependencies
class net.minecraft.world.level.chunk.status.ChunkStatus
class net.minecraft.world.level.chunk.status.ChunkStep
class net.minecraft.world.level.chunk.storage.ChunkIOErrorReporter
# 로드된 청크의 직렬화(Dynmap 류 copyOf(...).write()) — copyOf 는 연결 줄(5-level-chunk-storage.links)이 서버 저장 꼴로 만들고 나머지는 Paper 몸통
ref net.minecraft.world.level.levelgen.blending.BlendingData$Packed
ref net.minecraft.world.level.chunk.storage.SerializableChunkData
  parse
class net.minecraft.world.level.chunk.storage.RegionFileVersion
class net.minecraft.world.level.entity.EntityAccess
class net.minecraft.world.level.entity.LevelEntityGetter
class net.minecraft.world.level.lighting.LayerLightEventListener
class net.minecraft.world.level.lighting.LevelLightEngine
class net.minecraft.world.level.lighting.LightEventListener
class net.minecraft.world.level.material.EmptyFluid
class net.minecraft.world.level.material.FlowingFluid
class net.minecraft.world.level.material.Fluid
class net.minecraft.world.level.material.FluidState
class net.minecraft.world.level.material.Fluids
class net.minecraft.world.level.material.LavaFluid
class net.minecraft.world.level.material.MapColor
class net.minecraft.world.level.material.WaterFluid
class net.minecraft.world.level.saveddata.maps.MapDecorationTypes
class net.minecraft.world.level.storage.DataVersion
class net.minecraft.world.level.storage.LevelData
class net.minecraft.world.level.storage.LevelResource
class net.minecraft.world.level.storage.LevelStorageSource
# 플러그인이 만든 월드 폴더(12-23): 폴더 잠금과 심볼릭 링크 검사
class net.minecraft.util.DirectoryLock
class net.minecraft.world.level.validation.DirectoryValidator
ref net.minecraft.world.level.validation.PathAllowList
  matches
  readPlain
# 플레이어 저장 파일(PlayerList.playerIo, 2026-12-22): 읽기·쓰기는 서버 저장 줄로(NmsPlayerFiles)
class net.minecraft.world.level.storage.PlayerDataStorage
# 디스크 저장소(2026-12-22, 설계 docs/compat/level-region-storage-2026-12-22.md): 플러그인이 만든 것은 Paper 그대로, 서버 월드의 것은 서버 저장에 묶는다(NmsLevelStorages)
ref net.minecraft.world.level.chunk.storage.RegionFileStorage
  getRegionFile(Lnet/minecraft/world/level/ChunkPos;)Lnet/minecraft/world/level/chunk/storage/RegionFile;
  getRegionFile(Lnet/minecraft/world/level/ChunkPos;Z)Lnet/minecraft/world/level/chunk/storage/RegionFile; -> @bound
  moonrise$getRegionFileIfExists(II)Lnet/minecraft/world/level/chunk/storage/RegionFile; -> @bound
  flush()V -> @bound
  read
  write
  close
ref net.minecraft.world.level.chunk.storage.RegionFile
  getPath()Ljava/nio/file/Path; -> @bound
  hasChunk(Lnet/minecraft/world/level/ChunkPos;)Z -> @bound
  doesChunkExist(Lnet/minecraft/world/level/ChunkPos;)Z -> @bound
  getChunkDataInputStream(Lnet/minecraft/world/level/ChunkPos;)Ljava/io/DataInputStream; -> @bound
  getChunkDataOutputStream(Lnet/minecraft/world/level/ChunkPos;)Ljava/io/DataOutputStream; -> @bound
  clear(Lnet/minecraft/world/level/ChunkPos;)V -> @bound
  flush()V -> @bound
  close()V -> @bound
  isOversized(II)Z -> @bound
  setOversized(IIZ)V -> @bound
  getOversizedData(II)Lnet/minecraft/nbt/CompoundTag; -> @bound
  recalculateHeader()Z -> @bound
ref net.minecraft.nbt.StreamTagVisitor
ref net.minecraft.world.level.chunk.storage.IOWorker
  <init>
  storage
  close
  scanChunk
ref net.minecraft.world.level.chunk.storage.SimpleRegionStorage
  <init>
  worker
  close
ref net.minecraft.world.level.levelgen.structure.LegacyStructureDataHandler
# 저장 데이터 Factory 의 자료 고침 종류(DimensionDataStorage)
ref net.minecraft.util.datafix.DataFixTypes
  POI_CHUNK
  LEVEL
  PLAYER
  WORLD_GEN_SETTINGS
  updateToCurrentVersion(Lcom/mojang/datafixers/DataFixer;Lcom/mojang/serialization/Dynamic;I)Lcom/mojang/serialization/Dynamic;
# 월드 저장 손잡이의 레벨 폴더(Paper 몸통이 경로를 푼다)
ref net.minecraft.world.level.storage.LevelStorageSource$LevelDirectory
  <init>
  path()Ljava/nio/file/Path;
  directoryName
  iconFile
  dataFile
  oldDataFile
  corruptedDataFile
  lockFile
  resourcePath
class net.minecraft.world.level.storage.PrimaryLevelData
class net.minecraft.world.level.storage.ServerLevelData
class net.minecraft.world.level.storage.WorldData
class net.minecraft.world.level.storage.WritableLevelData
class net.minecraft.world.level.LightLayer
  SKY
  BLOCK
class net.minecraft.world.level.material.PushReaction
  NORMAL
  DESTROY
  BLOCK
  IGNORE
  PUSH_ONLY
class net.minecraft.world.level.GameType
  SURVIVAL = (0, "survival")
  CREATIVE = (1, "creative")
  ADVENTURE = (2, "adventure")
  SPECTATOR = (3, "spectator")
class net.minecraft.world.level.EmptyBlockGetter
  INSTANCE
class net.minecraft.world.level.LevelAccessor
class net.minecraft.world.level.LevelWriter
class net.minecraft.world.level.CommonLevelAccessor
class net.minecraft.world.level.LevelReader
class net.minecraft.world.level.ServerLevelAccessor
class net.minecraft.world.level.WorldGenLevel
ref net.minecraft.util.profiling.ProfilerFiller
  # /perf 기록 중 플러그인 구간을 서버 보고서로 보내는 NmsPerfProfiler 가 구현한다(server-profiles.spec 설명)
  startTick
  endTick
  push(Ljava/lang/String;)V
  push(Ljava/util/function/Supplier;)V
  pop
  popPush(Ljava/lang/String;)V
  popPush(Ljava/util/function/Supplier;)V
  markForCharting
  incrementCounter(Ljava/lang/String;I)V
  incrementCounter(Ljava/util/function/Supplier;I)V
ref net.minecraft.util.profiling.InactiveProfiler
  INSTANCE
ref net.minecraft.world.level.redstone.NeighborUpdater
  shapeUpdate
  neighborChanged(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;Lnet/minecraft/world/level/redstone/Orientation;)V
  neighborChanged(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;Lnet/minecraft/world/level/redstone/Orientation;Z)V
  updateNeighborsAtExceptFromFacing
class net.minecraft.world.level.Level
  # 물리 갱신이 스택을 넘친 자리(감시 스레드가 읽는 진단 값): 쓰는 몸통도 읽는 몸통도 껍데기 쪽이라 평범한 정적 필드
  lastPhysicsProblem = null
  levelData:Lnet/minecraft/world/level/storage/WritableLevelData; => NmsLevelFields.levelData read=any
  # Paper 표지: 월드별 pvp — 서버 월드 값(World.isPvp/setPvp)을 읽고 쓴다(설계 level-shim-roots-design 2.1)
  pvpMode:Lnet/kyori/adventure/util/TriState; => NmsLevelFields.pvpMode port write   # 서버 setPvp 는 아무 스레드라 접근자 검사가 필요 없다
  # Paper PlayerList.sendLevelInfo 등이 읽는 날씨 세기(보간 전 값, 하늘빛 없는 차원은 0) — 서버 날씨 시계 값, 읽기만
  rainLevel:F => NmsLevelFields.rainLevel read=any
  thunderLevel:F => NmsLevelFields.thunderLevel read=any
  # Paper: 한 틱 동안만 쓰는 폭발 가림 값(optimize-explosions). 플러그인이 만든 폭발이 읽고 쓴다(2026-12-23)
  explosionDensityCache:Ljava/util/Map; => NmsLevelFields.explosionDensityCache pure
  # 블록 엔티티 틱 목록(2026-12-23): 읽으면 region 목록들을 이은 사본, 넣으면 그 자리 region 이 돌린다
  blockEntityTickers:Ljava/util/List; => org.domi.furnace.compat.nms.NmsBlockTickers.of read=any
  # 종류마다 스폰을 해 보는 간격 — 서버 월드 값에서 만들고, 넣으면 월드 값도 바뀐다
  ticksPerSpawnCategory:Lit/unimi/dsi/fastutil/objects/Object2LongOpenHashMap; => org.domi.furnace.compat.nms.NmsSpawning.ticksPerSpawnCategory read=any
ref net.minecraft.world.level.block.entity.TickingBlockEntity
  tick
  isRemoved
  getPos
  getType
class net.minecraft.world.level.chunk.ChunkSource
class net.minecraft.util.context.ContextKey
class net.minecraft.world.level.storage.loot.parameters.LootContextParams
class net.minecraft.util.context.ContextKeySet
class net.minecraft.util.context.ContextMap
class net.minecraft.world.level.storage.loot.parameters.LootContextParamSets
class net.minecraft.world.level.storage.loot.LootParams
# 플러그인이 만든 전리품 표: 손 조각이 내용을 들고, 굴리기는 Paper 몸통이 아래 형식들로 한다(서버 데이터 팩 표는 서버 다리)
class net.minecraft.world.level.storage.loot.LootTable
ref net.minecraft.world.level.storage.loot.LootContext
  getRandom
ref net.minecraft.world.level.storage.loot.LootContext$Builder
  <init>
  withOptionalRandomSeed
  create
ref net.minecraft.world.level.storage.loot.LootPool
ref net.minecraft.world.level.storage.loot.functions.LootItemFunction
ref net.minecraft.world.level.storage.loot.functions.LootItemFunctions
  compose
# 길 종류 캐시(ServerLevel.pathTypesByPosCache — 설계 level-shim-roots-design 1.1): 손 하위 클래스 NmsPathTypeCache 가 늘 계산(서버 길찾기와 같은 답)
ref net.minecraft.world.level.pathfinder.PathType
ref net.minecraft.world.level.pathfinder.PathTypeCache
  <init>
  getOrCompute
  invalidate
ref net.minecraft.world.level.pathfinder.WalkNodeEvaluator
  <init>
  getPathTypeFromState
# EntityLookup#getEntitiesWithoutDragonParts 가 거른다. EnderDragon#getSubEntities 가 서버 부위에 묶인 객체를 준다(2026-12-20, 폭발 계산기 되부르기 —
# 위치·상자는 부위 핸들 DragonPartHandle, 이름·크기는 바닐라 EnderDragon 생성자의 부위 표). 나머지 몸통은 전체 껍데기(몸통 복사)
class net.minecraft.world.entity.boss.EnderDragonPart  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  name = @hand
  parentMob = @hand
  size = @hand
  getDimensions -> @hand pure
  is -> @hand pure
# 습격(ServerLevel.raids — 설계 level-shim-roots-design 1.2): 서버 습격을 비추는 손 보기. 틱·파도·저장은 서버(부르면 H7 덫)
class net.minecraft.world.entity.raid.Raid
  raidEvent:Lnet/minecraft/server/level/ServerBossEvent; => org.domi.furnace.compat.nms.NmsLiveBossEvent.raid port
class net.minecraft.world.entity.raid.Raids
  raidMap => org.domi.furnace.compat.nms.NmsRaids.raidMap read=any
# 지도 깃발 표식(MapItemSavedData#getBanners 가 서버 깃발 목록으로 만든다 — 지도 표식 쓰기 다리 2026-12-20)
ref net.minecraft.world.level.saveddata.maps.MapBanner
  <init>(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/item/DyeColor;Ljava/util/Optional;)V
# 폭발 원인 종류(Level#explode 인자 — 폭발 결과 다리 2026-12-20): 서버 게임 규칙으로 블록 처리 방식을 정한다
ref net.minecraft.world.level.Level$ExplosionInteraction
  NONE
  BLOCK
  MOB
  TNT
  TRIGGER
  STANDARD
# 풀·잎 색 표: 서버에는 색 그림이 없어 바닐라 서버도 0 으로 찬 표에서 시작한다(init 이 바꾼다)(12-22)
class net.minecraft.world.level.GrassColor
  pixels = new int[65536]
class net.minecraft.world.level.FoliageColor
  pixels = new int[65536]
