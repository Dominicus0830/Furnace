# 서버·명령 영역(영역 8) 손 shim 의 명세 이전(2026-11-27). 몸통은 손 조각(원래 손 shim 그대로), 머리는 잠금 파일. 열거형 상수는 명세가 적는다.
class net.minecraft.commands.BrigadierExceptions
class net.minecraft.commands.CommandBuildContext
  enabledFeatures
# 바닐라 명령 관리자(2026-12-19): 디스패처는 서버 명령 트리 거울(NmsCommands), 실행 메서드는 서버로 — 손 조각
class net.minecraft.commands.Commands
# 엔티티 명령 인자 값(2026-12-19): 읽기는 서버 선택자 읽개, 고르기는 서버 선택자 — 손 조각(NmsSelectors). 꺼내기·오류 상수는 Paper 몸통
class net.minecraft.commands.arguments.EntityArgument
class net.minecraft.commands.arguments.selector.EntitySelector
# 선택자 읽개(2026-12-19): parse 만 손 몸통(앞머리 오류는 바닐라 상수, 나머지는 서버 읽개) — 프로필·메시지·점수 주인 인자의 Paper 몸통이 쓴다
class net.minecraft.commands.arguments.selector.EntitySelectorParser
# 시간 인자(2026-12-19): 단위 표만 손 조각(Paper 정적 초기화의 put 은 몸통 복사가 안 옮김)
class net.minecraft.commands.arguments.TimeArgument
# 글자 모양 인자(2026-12-19): 읽기는 서버 style 읽개(shim Style 은 Furnace 값) — 손 조각
class net.minecraft.commands.arguments.StyleArgument
class net.minecraft.commands.CommandSource
  sendSystemMessage
  acceptsSuccess
  acceptsFailure
  shouldInformAdmins
class net.minecraft.commands.arguments.DimensionArgument
class net.minecraft.commands.arguments.blocks.BlockPredicateArgument
class net.minecraft.commands.arguments.blocks.BlockStateParser
class net.minecraft.commands.arguments.item.ItemPredicateArgument
class net.minecraft.server.MinecraftServer
  isRestarting:Z => org.domi.furnace.compat.nms.NmsServerState.isRestarting pure
  playerIdleTimeout:I => org.domi.furnace.compat.nms.NmsServerState.playerIdleTimeout port write
  motd:Lnet/kyori/adventure/text/Component; => org.domi.furnace.compat.nms.NmsServerState.motd port write
  customBossEvents:Lnet/minecraft/server/bossevents/CustomBossEvents; => org.domi.furnace.compat.nms.NmsCustomBossEvents.customBossEvents pure
  localIp:Ljava/lang/String; => org.domi.furnace.compat.nms.NmsServerState.localIp port write
  preventProxyConnections:Z => org.domi.furnace.compat.nms.NmsServerState.preventProxyConnections port write
  fuelValues:Lnet/minecraft/world/level/block/entity/FuelValues; => org.domi.furnace.compat.nms.NmsServerFields.fuelValues port write
  suppressedExceptions:Lnet/minecraft/server/SuppressedExceptionCollector; => org.domi.furnace.compat.nms.NmsServerFields.suppressedExceptions pure
  console:Lorg/bukkit/command/ConsoleCommandSender; => org.domi.furnace.compat.nms.NmsServerFields.console pure
  isDemo:Z => org.domi.furnace.compat.nms.NmsServerFields.isDemo pure
  functionManager:Lnet/minecraft/server/ServerFunctionManager; => org.domi.furnace.compat.nms.NmsFunctions.functionManager pure
  ticksUntilAutosave:I => org.domi.furnace.compat.nms.NmsServerFields.ticksUntilAutosave pure
  isSaving:Z => org.domi.furnace.compat.nms.NmsServerFields.isSaving pure
  onlineMode:Z => org.domi.furnace.compat.nms.NmsServerState.onlineMode port write
  packRepository:Lnet/minecraft/server/packs/repository/PackRepository; => org.domi.furnace.compat.nms.NmsPackRepository.packRepository pure
  port:I => org.domi.furnace.compat.nms.NmsServerState.port port write
  keyPair:Ljava/security/KeyPair; => org.domi.furnace.compat.nms.NmsServerState.keyPair port write
  services:Lnet/minecraft/server/Services; => org.domi.furnace.compat.nms.NmsServerState.services pure
  # 틱 반복 상태(2026-12-18)
  tickCount:I => org.domi.furnace.compat.nms.NmsServerState.tickCount pure
  running:Z => org.domi.furnace.compat.nms.NmsServerState.running pure
  hasStopped:Z => org.domi.furnace.compat.nms.NmsServerState.hasStopped pure
  stopLock:Ljava/lang/Object; => org.domi.furnace.compat.nms.NmsServerState.stopLock pure
  stopped:Z => org.domi.furnace.compat.nms.NmsServerState.stopped pure
  tickTimesNanos:[J => org.domi.furnace.compat.nms.NmsServerState.tickTimesNanos pure
  aggregatedTickTimesNanos:J => org.domi.furnace.compat.nms.NmsServerState.aggregatedTickTimesNanos pure
  smoothedTickTimeMillis:F => org.domi.furnace.compat.nms.NmsServerState.smoothedTickTimeMillis pure
  enforceWhitelist:Z => org.domi.furnace.compat.nms.NmsServerState.enforceWhitelist port write
  serverThread:Ljava/lang/Thread; => org.domi.furnace.compat.nms.NmsServerState.serverThread pure
  nextTickTimeNanos:J => org.domi.furnace.compat.nms.NmsServerState.nextTickTimeNanos pure
  # 플러그인 수요(2026-12-22): 데이터 픽서는 DataFixers.getDataFixer 와 같은 객체, recentTps 는 1·5·15분 TPS 를 담는 늘 같은 배열
  fixerUpper:Lcom/mojang/datafixers/DataFixer; => org.domi.furnace.compat.nms.NmsServerState.fixerUpper pure
  tps:[D => org.domi.furnace.compat.nms.NmsServerState.recentTps pure
  commandStorage:Lnet/minecraft/world/level/storage/CommandStorage; => org.domi.furnace.compat.nms.NmsServerState.commandStorage pure
  # 채팅 꾸밈은 Paper 이벤트를 부르는 객체 하나, 측정 기록은 늘 꺼진 기록기(2026-12-22)
  improvedChatDecorator:Lnet/minecraft/network/chat/ChatDecorator; => org.domi.furnace.compat.nms.NmsServerState.improvedChatDecorator pure
  metricsRecorder:Lnet/minecraft/util/profiling/metrics/profiling/MetricsRecorder; => org.domi.furnace.compat.nms.NmsMetrics.metricsRecorder port write
  # 다시 읽히는 데이터(2026-12-20): 서버 데이터 팩 자원·레시피·발전 과제·함수·명령을 비추는 묶음(NmsServerResources)
  resources:Lnet/minecraft/server/MinecraftServer$ReloadableResources; => org.domi.furnace.compat.nms.NmsServerResources.resources pure
  # 불러온 월드 표·양조 목록(2026-12-23): 표에 바닐라 addLevel 처럼 이미 있는 월드를 다시 넣는 것만 받는다. 양조 목록은 서버 양조와 이어진 객체 하나(NmsPotionBrewing)
  levels:Ljava/util/Map; => org.domi.furnace.compat.nms.NmsServerState.levels port write
  potionBrewing:Lnet/minecraft/world/item/alchemy/PotionBrewing; => org.domi.furnace.compat.nms.NmsPotionBrewing.potionBrewing pure
class net.minecraft.server.ServerInfo
class net.minecraft.server.ServerTickRateManager
class net.minecraft.world.TickRateManager
class net.minecraft.server.TickTask
class net.minecraft.server.PlayerAdvancements
class net.minecraft.server.dedicated.DedicatedPlayerList
class net.minecraft.server.dedicated.DedicatedServer
  settings:Lnet/minecraft/server/dedicated/DedicatedServerSettings; => org.domi.furnace.compat.nms.NmsDedicatedSettings.settings pure
  serverLinks:Lnet/minecraft/server/ServerLinks; => org.domi.furnace.compat.nms.NmsServerState.serverLinks pure
  # 글 거르기 서버는 없다(바닐라도 text-filtering-config 가 비었으면 null)
  serverTextFilter:Lnet/minecraft/server/network/ServerTextFilter; => org.domi.furnace.compat.nms.NmsServerState.serverTextFilter pure
class net.minecraft.server.level.ChunkResult
class net.minecraft.server.level.FullChunkStatus
  INACCESSIBLE
  FULL
  BLOCK_TICKING
  ENTITY_TICKING
# 플러그인이 임시 레벨에 붙이는 청크 공급원(2026-12-27, 땅 다시 만들기)의 생성자가 받는 형식
ref net.minecraft.world.level.entity.ChunkStatusUpdateListener
class net.minecraft.server.level.ServerChunkCache
class net.minecraft.server.level.ServerLevel
  wireHandler:Lalternate/current/wire/WireHandler; => org.domi.furnace.compat.nms.NmsLevelFields.wireHandler pure
  structureCheck:Lnet/minecraft/world/level/levelgen/structure/StructureCheck; => org.domi.furnace.compat.nms.NmsLevelFields.structureCheck pure
  sleepStatus:Lnet/minecraft/server/players/SleepStatus; => org.domi.furnace.compat.nms.NmsServerFields.levelSleepStatus pure
  simpleRandom:Lca/spottedleaf/moonrise/common/util/SimpleThreadUnsafeRandom; => org.domi.furnace.compat.nms.NmsLevelRandoms.simple pure
  dragonFight:Lnet/minecraft/world/level/dimension/end/EndDragonFight; => org.domi.furnace.compat.nms.NmsDragonFight.of port write   # 레벨마다 하나, 서버 전투에 묶인 보기(12-22)
ref ca.spottedleaf.moonrise.common.util.SimpleThreadUnsafeRandom
  <init>(J)V
  setSeed
  next(I)I
  nextGaussian
  fork
  forkPositional
ref alternate.current.wire.WireHandler
  <init>
ref net.minecraft.server.level.ChunkTrackingView
class net.minecraft.server.level.ServerPlayer  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  teleport -> @hand write
  seenCredits:Z => org.domi.furnace.compat.nms.NmsServerFields.seenCredits read=any write
  # 플러그인이 직접 만든 ServerPlayer(FancyNpcs 등)가 읽고 쓰는 공개 필드(gameProfile 은 Player 의 손 필드)(2026-12-22)
  listName:Lnet/minecraft/network/chat/Component; => org.domi.furnace.compat.nms.NmsPlayerState.listName read=any write
  # ServerPlayer.updateWeather(PlayerList.sendLevelInfo 가 부름)가 읽는 그 플레이어 날씨의 비 세기 — 읽기만
  pluginRainPosition:F => org.domi.furnace.compat.nms.NmsPlayerState.pluginRainPosition read=any write
  pluginRainPositionPrevious:F => org.domi.furnace.compat.nms.NmsPlayerState.pluginRainPositionPrevious read=any write
  # Paper 는 청크 보내기를 moonrise 가 맡아 이 필드를 EMPTY 로만 둔다(쓰는 곳은 플러그인뿐)
  chunkTrackingView:Lnet/minecraft/server/level/ChunkTrackingView; => client = org.domi.furnace.compat.nms.NmsPlayerState.emptyTrackingView()
  # 플레이어 자체 값(2026-12-22): 서버의 PlayerNamedFields 표
  lastSentHealth => org.domi.furnace.compat.nms.NmsEntityServerFields.serverPlayerLastSentHealth read=owner write
  lastSentFood => org.domi.furnace.compat.nms.NmsEntityServerFields.serverPlayerLastSentFood read=owner write
  lastSentExp => org.domi.furnace.compat.nms.NmsEntityServerFields.serverPlayerLastSentExp read=owner write
  newExp => org.domi.furnace.compat.nms.NmsEntityServerFields.serverPlayerNewExp read=owner write
  newLevel => org.domi.furnace.compat.nms.NmsEntityServerFields.serverPlayerNewLevel read=owner write
  newTotalExp => org.domi.furnace.compat.nms.NmsEntityServerFields.serverPlayerNewTotalExp read=owner write
  keepLevel => org.domi.furnace.compat.nms.NmsEntityServerFields.serverPlayerKeepLevel read=owner write
  spawnExtraParticlesOnFall => org.domi.furnace.compat.nms.NmsEntityServerFields.serverPlayerSpawnExtraParticlesOnFall read=owner write
  containerCounter => org.domi.furnace.compat.nms.NmsEntityServerFields.serverPlayerContainerCounter read=owner write
  timeOffset => org.domi.furnace.compat.nms.NmsEntityServerFields.serverPlayerTimeOffset read=owner write
  relativeTime => org.domi.furnace.compat.nms.NmsEntityServerFields.serverPlayerRelativeTime read=owner write
  levitationStartTime => org.domi.furnace.compat.nms.NmsEntityServerFields.serverPlayerLevitationStartTime read=owner write
  lastKnownClientMovement:Lnet/minecraft/world/phys/Vec3; => org.domi.furnace.compat.nms.NmsEntityFields.lastKnownClientMovement read=owner write
  levitationStartPos:Lnet/minecraft/world/phys/Vec3; => org.domi.furnace.compat.nms.NmsEntityFields.levitationStartPos read=owner write
  startingToFallPosition:Lnet/minecraft/world/phys/Vec3; => org.domi.furnace.compat.nms.NmsEntityFields.startingToFallPosition read=owner write
  enteredLavaOnVehiclePosition:Lnet/minecraft/world/phys/Vec3; => org.domi.furnace.compat.nms.NmsEntityFields.enteredLavaOnVehiclePosition read=owner write
  wardenSpawnTracker:Lnet/minecraft/world/entity/monster/warden/WardenSpawnTracker; => org.domi.furnace.compat.nms.NmsLinkedWardenTracker.of read=any
  isChangingDimension => org.domi.furnace.compat.nms.NmsEntityServerFields.serverPlayerIsChangingDimension read=any write   # 포털로 옮긴 뒤 클라이언트가 위치를 확인할 때까지(12-22)
  # Paper 는 순찰대를 플레이어마다 세는 설정(기본 꺼짐)일 때만 쓴다. 그 설정이 없어 늘 처음 값이다(12-23)
  patrolSpawnDelay:I => client
  wonGame:Z => org.domi.furnace.compat.nms.NmsServerFields.wonGame read=any write
  enteredNetherPosition:Lnet/minecraft/world/phys/Vec3; => org.domi.furnace.compat.nms.NmsEntityFields.enteredNetherPosition read=owner write
  # 열린 창 닫기(Player.containerMenu 리다이렉트와 짝 — 서버가 창을 닫고 필드를 맞춘다, 2026-12-17)
  closeContainer()V -> @hand write
  closeContainer(Lorg/bukkit/event/inventory/InventoryCloseEvent$Reason;)V -> @hand write
  closeUnloadedInventory -> @hand write
  doCloseContainer -> @hand write
  setCamera(Lnet/minecraft/world/entity/Entity;)V -> @hand write
  # 리스폰 지점 바꾸기(2026-12-20): 이벤트 두 개·알림·값 쓰기를 서버 PlayerVitals 가 Paper 순서로 한다
  setRespawnPosition(Lnet/minecraft/server/level/ServerPlayer$RespawnConfig;ZLcom/destroystokyo/paper/event/player/PlayerSetSpawnEvent$Cause;)Z -> @hand write
  server:Lnet/minecraft/server/MinecraftServer; => org.domi.furnace.compat.nms.NmsServerFields.playerServer pure
  camera:Lnet/minecraft/world/entity/Entity; => org.domi.furnace.compat.nms.NmsServerFields.playerCamera read=any
  particleStatus:Lnet/minecraft/server/level/ParticleStatus; => org.domi.furnace.compat.nms.NmsServerFields.playerParticleStatus read=any
  lastClientInput:Lnet/minecraft/world/entity/player/Input; => org.domi.furnace.compat.nms.NmsEntityFields.lastClientInput read=any write
  enderPearls:Ljava/util/Set; => org.domi.furnace.compat.nms.NmsEntityFields.enderPearls read=any
  chatVisibility:Lnet/minecraft/world/entity/player/ChatVisiblity; => org.domi.furnace.compat.nms.NmsServerFields.playerChatVisibility read=any
  stats:Lnet/minecraft/stats/ServerStatsCounter; => org.domi.furnace.compat.nms.NmsServerFields.playerStats read=any
  recipeBook:Lnet/minecraft/stats/ServerRecipeBook; => org.domi.furnace.compat.nms.NmsServerFields.playerRecipeBook read=any
  textFilter:Lnet/minecraft/server/network/TextFilter; => org.domi.furnace.compat.nms.NmsServerFields.playerTextFilter pure
  # 탭 목록에 알리는 세션(2026-12-23 쓰기까지) — 해독에 쓰는 것은 연결 쪽 칸
  chatSession:Lnet/minecraft/network/chat/RemoteChatSession; => org.domi.furnace.compat.nms.NmsServerFields.playerChatSession port write
  language:Ljava/lang/String; => org.domi.furnace.compat.nms.NmsServerFields.playerLanguage read=any
  # 발전 과제(2026-12-18): 플레이어마다 하나인 보기 — 달성·취소·보내기는 서버 진행으로, 트리거는 연결 줄(8-server-commands-stats.links)이 서버로
  advancements:Lnet/minecraft/server/PlayerAdvancements; => org.domi.furnace.compat.nms.NmsAdvancements.playerAdvancements read=any
  getShoulderEntityLeft -> org.domi.furnace.compat.nms.NmsPlayerState.shoulderEntityLeft read=owner
  getShoulderEntityRight -> org.domi.furnace.compat.nms.NmsPlayerState.shoulderEntityRight read=owner
  setShoulderEntityLeft -> org.domi.furnace.compat.nms.NmsPlayerState.shoulderEntityLeft write
  setShoulderEntityRight -> org.domi.furnace.compat.nms.NmsPlayerState.shoulderEntityRight write
  timeEntitySatOnShoulder:J => org.domi.furnace.compat.nms.NmsEntityFields.timeEntitySatOnShoulder read=owner write
  isRealPlayer:Z => org.domi.furnace.compat.nms.NmsPlayerState.isRealPlayer read=any
  weatherType:Lorg/bukkit/WeatherType; => org.domi.furnace.compat.nms.NmsPlayerState.weather read=any
  respawnConfig:Lnet/minecraft/server/level/ServerPlayer$RespawnConfig; => org.domi.furnace.compat.nms.NmsPlayerState.respawnConfig read=any
class net.minecraft.world.level.storage.LevelData$RespawnData
ref net.minecraft.server.level.ServerPlayer$RespawnConfig
  <init>
  respawnData()Lnet/minecraft/world/level/storage/LevelData$RespawnData;
  forced()Z
class net.minecraft.server.level.ServerPlayerGameMode
  level:Lnet/minecraft/server/level/ServerLevel; => org.domi.furnace.compat.nms.NmsServerFields.gameModeLevel read=any
  # 게임 모드·블록 캐기 상태(2026-12-22): 서버 BlockBreaking·PlayerVitals 의 값
  gameModeForPlayer:Lnet/minecraft/world/level/GameType; => org.domi.furnace.compat.nms.NmsGameModes.gameModeForPlayer port write
  previousGameModeForPlayer:Lnet/minecraft/world/level/GameType; => org.domi.furnace.compat.nms.NmsGameModes.previousGameModeForPlayer port write
  isDestroyingBlock:Z => org.domi.furnace.compat.nms.NmsGameModes.isDestroyingBlock port write
  destroyProgressStart:I => org.domi.furnace.compat.nms.NmsGameModes.destroyProgressStart port write
  destroyPos:Lnet/minecraft/core/BlockPos; => org.domi.furnace.compat.nms.NmsGameModes.destroyPos port write
  gameTicks:I => org.domi.furnace.compat.nms.NmsGameModes.gameTicks port write
  hasDelayedDestroy:Z => org.domi.furnace.compat.nms.NmsGameModes.hasDelayedDestroy port write
  delayedDestroyPos:Lnet/minecraft/core/BlockPos; => org.domi.furnace.compat.nms.NmsGameModes.delayedDestroyPos port write
  delayedTickStart:I => org.domi.furnace.compat.nms.NmsGameModes.delayedTickStart port write
  lastSentState:I => org.domi.furnace.compat.nms.NmsGameModes.lastSentState port write
class net.minecraft.server.level.TicketType
class net.minecraft.server.level.progress.LevelLoadListener
class net.minecraft.server.network.ServerCommonPacketListenerImpl
  server:Lnet/minecraft/server/MinecraftServer; => org.domi.furnace.compat.nms.NmsServerFields.packetListenerServer pure
  # 끊김 처리가 끝났는가(2026-12-20): 서버 연결이 닫혀 퇴장 처리가 된 것
  processedDisconnect:Z => org.domi.furnace.compat.nms.NmsServerFields.processedDisconnect read=any
  # keep-alive(2026-12-20): 서버 연결이 판정에 쓰는 값 그대로(서버 쪽 volatile, 아무 스레드) — 쓰면 다음 보내기·시간 초과 판정에 든다
  # 닫는 중(2026-12-23): close·checkIfClosed·keepConnectionAlive 의 Paper 몸통이 읽고 쓴다
  closed:Z => org.domi.furnace.compat.nms.NmsServerFields.closed port write
  closedListenerTime:J => org.domi.furnace.compat.nms.NmsServerFields.closedListenerTime port write
  latency:I => org.domi.furnace.compat.nms.NmsServerFields.listenerLatency port write
# 설정 단계로 되돌린 접속의 처리자(2026-12-23): returnToWorld 만
class net.minecraft.server.network.ServerConfigurationPacketListenerImpl
class net.minecraft.server.network.ServerConnectionListener
  # 연결 수신기의 서버(2026-12-23): 서버 객체는 하나
  server:Lnet/minecraft/server/MinecraftServer; => org.domi.furnace.compat.nms.NmsServerFields.connectionListenerServer pure
class net.minecraft.server.network.ServerGamePacketListenerImpl
  # 채팅 서명(2026-12-23, docs/compat/player-lifecycle-chat-signing-2026-12-23.md): 서버 값을 보는 하위 클래스. 바꾸는 일은 손 몸통(resetPlayerChatState)이 서버에 맡긴다
  chatSession:Lnet/minecraft/network/chat/RemoteChatSession; => org.domi.furnace.compat.nms.NmsChatSigning.session read=any
  signedMessageDecoder:Lnet/minecraft/network/chat/SignedMessageChain$Decoder; => org.domi.furnace.compat.nms.NmsChatSigning.decoder read=any
  lastSeenMessages:Lnet/minecraft/network/chat/LastSeenMessagesValidator; => org.domi.furnace.compat.nms.NmsChatSigning.lastSeen read=any
  messageSignatureCache:Lnet/minecraft/network/chat/MessageSignatureCache; => org.domi.furnace.compat.nms.NmsChatSigning.signatures read=any
  chatMessageChain:Lnet/minecraft/util/FutureChain; => org.domi.furnace.compat.nms.NmsChatSigning.chain read=any
class net.minecraft.server.packs.PackResources
class net.minecraft.server.packs.PackType
  CLIENT_RESOURCES = ("assets")
  SERVER_DATA = ("data")
class net.minecraft.server.packs.repository.Pack
class net.minecraft.server.packs.repository.PackCompatibility
  TOO_OLD = ("old")
  TOO_NEW = ("new")
  UNKNOWN = ("unknown")
  COMPATIBLE = ("compatible")
class net.minecraft.server.packs.repository.PackSource
class net.minecraft.server.packs.repository.RepositorySource
class net.minecraft.server.players.PlayerList
  sendAllPlayerInfoIn:I => org.domi.furnace.compat.nms.NmsServerFields.sendAllPlayerInfoIn port write
  ops:Lnet/minecraft/server/players/ServerOpList; => org.domi.furnace.compat.nms.NmsStoredLists.ops pure
  bans:Lnet/minecraft/server/players/UserBanList; => org.domi.furnace.compat.nms.NmsStoredLists.bans pure
  ipBans:Lnet/minecraft/server/players/IpBanList; => org.domi.furnace.compat.nms.NmsStoredLists.ipBans pure
  whitelist:Lnet/minecraft/server/players/UserWhiteList; => org.domi.furnace.compat.nms.NmsStoredLists.whitelist pure
  allowCommandsForAllPlayers:Z => org.domi.furnace.compat.nms.NmsStoredLists.allowCommandsForAllPlayers port write
  viewDistance:I => org.domi.furnace.compat.nms.NmsServerState.viewDistance port write
  simulationDistance:I => org.domi.furnace.compat.nms.NmsServerState.simulationDistance port write
  # 접속자 목록 필드(2026-12-21): 부를 때의 사본(PlayerList#getPlayers 와 같다) — 리플렉션이 아닌 getfield 읽기용
  players:Ljava/util/List; => org.domi.furnace.compat.nms.NmsServerFields.playerListPlayers read=any
  # 플레이어 저장 파일(2026-12-22): 접속하지 않은 플레이어를 읽고 고치는 플러그인(InvSee++ 꼴)
  playerIo:Lnet/minecraft/world/level/storage/PlayerDataStorage; => org.domi.furnace.compat.nms.NmsPlayerFiles.playerIo pure
class net.minecraft.server.level.GenerationChunkHolder
class net.minecraft.server.level.DistanceManager
  playersPerChunk:Lit/unimi/dsi/fastutil/longs/Long2ObjectMap; => org.domi.furnace.compat.nms.NmsLevelFields.playersPerChunk pure
class net.minecraft.server.level.ChunkMap$DistanceManager
ref net.minecraft.server.SuppressedExceptionCollector
  <init>()V
ref net.minecraft.server.level.Ticket
  <init>(Lnet/minecraft/server/level/TicketType;I)V
  <init>(Lnet/minecraft/server/level/TicketType;ILjava/lang/Object;)V
  compareTo
  getType
  getTicketLevel
ref net.minecraft.server.level.ChunkLevel
  byStatus(Lnet/minecraft/server/level/FullChunkStatus;)I
  byStatus(Lnet/minecraft/world/level/chunk/status/ChunkStatus;)I
# 관심 지점 묶음(2026-12-22): 올라온 청크·저장된 청크의 관심 지점을 Paper PoiChunk 로(NmsPoiChunks)
ref ca.spottedleaf.moonrise.patches.chunk_system.level.poi.PoiChunk
  <init>(Lnet/minecraft/server/level/ServerLevel;IIII[Lnet/minecraft/world/entity/ai/village/poi/PoiSection;)V
  minSection
  maxSection
  getSection
  save
  parse
ref net.minecraft.util.SortedArraySet
  create(I)Lnet/minecraft/util/SortedArraySet;
  first
  iterator
  size()I
class net.minecraft.server.level.ChunkMap
  chunkGeneratorState:Lnet/minecraft/world/level/chunk/ChunkGeneratorStructureState; => org.domi.furnace.compat.nms.NmsLevelFields.chunkGeneratorState pure
  playerMap:Lnet/minecraft/server/level/PlayerMap; => org.domi.furnace.compat.nms.NmsServerFields.chunkMapPlayerMap pure
class net.minecraft.server.level.ChunkHolder
  playerProvider = @hand
class net.minecraft.server.level.ChunkHolder$PlayerProvider
  getPlayers
class net.minecraft.server.level.ThreadedLevelLightEngine
class net.minecraft.commands.CommandSourceStack
  source:Lnet/minecraft/commands/CommandSource; => org.domi.furnace.compat.nms.NmsServerFields.stackSource read=any
  server:Lnet/minecraft/server/MinecraftServer; => org.domi.furnace.compat.nms.NmsServerFields.stackServer pure
  textName:Ljava/lang/String; => org.domi.furnace.compat.nms.NmsServerFields.stackTextName read=any
  silent:Z => org.domi.furnace.compat.nms.NmsServerFields.stackSilent pure
  permissionLevel:I => org.domi.furnace.compat.nms.NmsServerFields.stackPermissionLevel read=any
  worldPosition:Lnet/minecraft/world/phys/Vec3; => org.domi.furnace.compat.nms.NmsServerFields.stackWorldPosition read=any
  level:Lnet/minecraft/server/level/ServerLevel; => org.domi.furnace.compat.nms.NmsServerFields.stackLevel read=any
  entity:Lnet/minecraft/world/entity/Entity; => org.domi.furnace.compat.nms.NmsServerFields.stackEntity read=any
  rotation:Lnet/minecraft/world/phys/Vec2; => org.domi.furnace.compat.nms.NmsServerFields.stackRotation read=any
  displayName:Lnet/minecraft/network/chat/Component; => org.domi.furnace.compat.nms.NmsServerFields.stackDisplayName read=any
class net.minecraft.advancements.Advancement
class net.minecraft.advancements.AdvancementHolder
class net.minecraft.advancements.AdvancementRewards
class net.minecraft.advancements.AdvancementRequirements
class net.minecraft.commands.CommandResultCallback
class net.minecraft.commands.CommandSigningContext
class net.minecraft.commands.arguments.EntityAnchorArgument
class net.minecraft.util.TaskChainer
# 다시 읽히는 레지스트리 손잡이(2026-12-17): MinecraftServer#reloadableRegistries 가 서버 레지스트리 묶음(전리품 층 포함)으로 만든다
ref net.minecraft.server.ReloadableServerRegistries
ref net.minecraft.server.ReloadableServerRegistries$Holder
  <init>
  lookup
  getLootTable
# 전용 서버 설정 보기(2026-12-17): DedicatedServer.settings 를 읽는 Paper 몸통(getProperties·isSpawningMonsters 등 31개)이 살도록, 지금
# server.properties 값으로 만든 Paper DedicatedServerProperties 를 쥔 DedicatedServerSettings 를 돌려준다(NmsDedicatedSettings).
ref net.minecraft.server.dedicated.Settings
ref net.minecraft.server.dedicated.DedicatedServerProperties
  <init>
ref net.minecraft.server.dedicated.DedicatedServerSettings
  getProperties
# 관리자·차단·IP 차단·허용 목록(2026-12-17): PlayerList 목록 필드가 서버 목록을 비추는 Paper 목록 객체를 준다(NmsStoredLists).
class net.minecraft.server.players.NameAndId
ref net.minecraft.server.players.StoredUserEntry
  getUser
ref net.minecraft.server.players.StoredUserList
  add
  get
  remove(Ljava/lang/Object;)Z
  getUserList
  getEntries
  load()V
  save()V
  getFile()Ljava/io/File;
ref net.minecraft.server.players.ServerOpList
ref net.minecraft.server.players.UserBanList
  isBanned
ref net.minecraft.server.players.IpBanList
  isBanned(Ljava/lang/String;)Z
# 차단 목록 한 줄(CraftIpBanEntry·CraftProfileBanEntry 의 Paper 생성자, 12-27)
ref net.minecraft.server.players.BanListEntry
  getCreated
  getSource
  getExpires
  getReason
ref net.minecraft.server.players.IpBanListEntry
  <init>(Ljava/lang/String;Ljava/util/Date;Ljava/lang/String;Ljava/util/Date;Ljava/lang/String;)V
ref net.minecraft.server.players.UserBanListEntry
  <init>(Lnet/minecraft/server/players/NameAndId;Ljava/util/Date;Ljava/lang/String;Ljava/util/Date;Ljava/lang/String;)V
ref net.minecraft.server.players.UserWhiteList
# 접속 검사(2026-12-23): PlayerList.canPlayerLogin 이 읽는 연결과 거절할 때 부르는 끊기. 생성자(2026-12-24)는 로그인 단계 플레이어의 transferCookieConnection 이 쓴다
class net.minecraft.server.network.ServerLoginPacketListenerImpl
  <init> -> @hand
  authenticatedProfile = @hand
  connection = @hand
  # 로그인 인사를 가로채는 플러그인(Floodgate)이 자기 프로필로 로그인을 잇는다(2026-12-24)
  disconnect(Lnet/minecraft/network/chat/Component;)V -> @hand pure
  disconnect(Ljava/lang/String;)V -> @hand pure
  callPlayerPreLoginEvents -> @hand pure
  startClientVerification -> @hand pure
# 서비스 묶음(2026-12-18): MinecraftServer.services 가 세션 서비스·공개키·프로필 저장소·사용자 캐시로 만든다
# (레코드 틀은 정준 생성자만 — 마지막 칸 Paper 설정 형식은 손 클래스 io.papermc.paper.configuration.PaperConfigurations)
ref net.minecraft.server.Services
  <init>(Lcom/mojang/authlib/minecraft/MinecraftSessionService;Lcom/mojang/authlib/yggdrasil/ServicesKeySet;Lcom/mojang/authlib/GameProfileRepository;Lnet/minecraft/server/players/UserNameToIdResolver;Lnet/minecraft/server/players/ProfileResolver;Lnet/minecraft/server/Services$PaperServices;)V
ref net.minecraft.server.Services$PaperServices
  <init>
ref io.papermc.paper.profile.PaperFilledProfileCache
ref net.minecraft.server.players.ProfileResolver
  fetchByName
  fetchById
  fetchByNameOrId
# 명령 저장소(2026-12-18): MinecraftServer.commandStorage 가 서버 명령 저장소에 잇는 하위 클래스(NmsCommandStorage)
ref net.minecraft.world.level.storage.CommandStorage
  <init>
  get
  set
  keys
# 잠 상태·플레이어 지도(2026-12-18): ServerLevel.sleepStatus 는 서버 잠 상태 보기(NmsSleepStatus), ChunkMap.playerMap 은 접속자 사본.
ref net.minecraft.server.players.SleepStatus
  <init>
  areEnoughSleeping
  areEnoughDeepSleeping
  sleepersNeeded
  removeAllSleepers
  amountSleeping
  update
ref net.minecraft.server.level.PlayerMap
  <init>
  addPlayer
  getAllPlayers
  ignored
# PackResources#getMetadataSection 의 인자(2026-12-23)
ref net.minecraft.server.packs.metadata.MetadataSectionType
  <init>
  name()Ljava/lang/String;
  codec()Lcom/mojang/serialization/Codec;
# 프로파일러 결과(2026-12-23): MinecraftServer 의 /debug·/perf 메서드가 돌려준다
ref net.minecraft.util.profiling.ProfileResults
ref net.minecraft.util.profiling.ResultField
  compareTo(Lnet/minecraft/util/profiling/ResultField;)I
ref net.minecraft.util.profiling.EmptyProfileResults
  EMPTY
ref net.minecraft.server.network.ServerTextFilter
# 프로파일러(1.21.2 부터 서버 필드 대신 정적 get, 2026-12-25)
class net.minecraft.util.profiling.Profiler
  get -> @hand read=any
ref net.minecraft.world.level.block.entity.FuelValues
  vanillaBurnTimes(Lnet/minecraft/core/HolderLookup$Provider;Lnet/minecraft/world/flag/FeatureFlagSet;)Lnet/minecraft/world/level/block/entity/FuelValues;
  burnDuration(Lnet/minecraft/world/item/ItemStack;)I
  fuelItems()Ljava/util/SequencedSet;
# 디버그 구독(1.21.9): MinecraftServer.debugSubscribers 가 빈 목록을 준다(Paper 몸통 그대로)
ref net.minecraft.util.debug.ServerDebugSubscribers
  <init>
ref net.minecraft.util.debug.DebugSubscription
ref net.minecraft.util.debug.DebugSubscription$Update
ref net.minecraft.util.debug.DebugSubscription$Event
