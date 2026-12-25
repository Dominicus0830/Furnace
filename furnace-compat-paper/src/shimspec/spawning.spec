# 월드 전체를 훑는 Paper 값(2026-12-23): 단계별 청크 목록, 청크마다의 가까운 플레이어, 자연 스폰 셈(NmsSpawning)
ref ca.spottedleaf.moonrise.common.list.ReferenceList
  <init>()V
  add
  size
  contains
  iterator
ref ca.spottedleaf.moonrise.common.list.ShortList
  <init>()V
  add
  size()I
ref ca.spottedleaf.moonrise.common.misc.NearbyPlayers
  <init>(Lnet/minecraft/server/level/ServerLevel;)V
  addPlayer
  getChunk(II)Lca/spottedleaf/moonrise/common/misc/NearbyPlayers$TrackedChunk;
ref ca.spottedleaf.moonrise.common.misc.NearbyPlayers$TrackedChunk
# 청크마다의 덤 자료(1.21.3): 참조 수와 가까운 플레이어 표
ref ca.spottedleaf.moonrise.patches.chunk_system.level.chunk.ChunkData
  <init>()V
  increaseRef
  decreaseRef
  nearbyPlayers
ref net.minecraft.world.level.NaturalSpawner
  createState(ILjava/lang/Iterable;Lnet/minecraft/world/level/NaturalSpawner$ChunkGetter;Lnet/minecraft/world/level/LocalMobCapCalculator;Z)Lnet/minecraft/world/level/NaturalSpawner$SpawnState;
ref net.minecraft.world.level.NaturalSpawner$ChunkGetter
  query
ref net.minecraft.world.level.NaturalSpawner$SpawnState
  getSpawnableChunkCount
  getMobCategoryCounts
ref net.minecraft.world.level.LocalMobCapCalculator
