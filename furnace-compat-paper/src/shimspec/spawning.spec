# 월드 전체를 훑는 Paper 값(2026-12-23): 단계별 청크 목록, 청크마다의 가까운 플레이어, 자연 스폰 셈(NmsSpawning)
ref ca.spottedleaf.moonrise.common.list.ReferenceList
  <init>()V
  add
  size
  contains
  iterator
# shimtry ref ca.spottedleaf.moonrise.common.list.IBlockDataList
# shimtry   <init>()V
# shimtry   add(ILnet/minecraft/world/level/block/state/BlockState;)J
# shimtry   size()I
ref ca.spottedleaf.moonrise.common.misc.NearbyPlayers
  <init>(Lnet/minecraft/server/level/ServerLevel;)V
  addPlayer
ref net.minecraft.world.level.NaturalSpawner
  createState(ILjava/lang/Iterable;Lnet/minecraft/world/level/NaturalSpawner$ChunkGetter;Lnet/minecraft/world/level/LocalMobCapCalculator;Z)Lnet/minecraft/world/level/NaturalSpawner$SpawnState;
ref net.minecraft.world.level.NaturalSpawner$ChunkGetter
  query
ref net.minecraft.world.level.NaturalSpawner$SpawnState
  getSpawnableChunkCount
  getMobCategoryCounts
ref net.minecraft.world.level.LocalMobCapCalculator
