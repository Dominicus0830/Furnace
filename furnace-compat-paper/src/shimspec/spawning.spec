# 월드 전체를 훑는 Paper 값(2026-12-23): 단계별 청크 목록, 청크마다의 가까운 플레이어, 자연 스폰 셈(NmsSpawning)
ref com.destroystokyo.paper.util.maplist.ReferenceList
  <init>()V
  add
  size
  contains
  iterator
ref com.destroystokyo.paper.util.maplist.IBlockDataList
  <init>()V
  add(ILnet/minecraft/world/level/block/state/BlockState;)J
  size()I
ref net.minecraft.world.level.NaturalSpawner
  createState(ILjava/lang/Iterable;Lnet/minecraft/world/level/NaturalSpawner$ChunkGetter;Lnet/minecraft/world/level/LocalMobCapCalculator;Z)Lnet/minecraft/world/level/NaturalSpawner$SpawnState;
ref net.minecraft.world.level.NaturalSpawner$ChunkGetter
  query
ref net.minecraft.world.level.NaturalSpawner$SpawnState
  getSpawnableChunkCount
  getMobCategoryCounts
ref net.minecraft.world.level.LocalMobCapCalculator
# 무작위 틱에 쓰는 난수(ServerLevel.randomTickRandom)
ref io.papermc.paper.util.math.ThreadUnsafeRandom
  <init>(J)V
# 청크마다 가까운 플레이어 표(NmsPlayerAreaMaps)
ref com.destroystokyo.paper.util.misc.AreaMap
  getObjectsInRange(Lnet/minecraft/world/level/ChunkPos;)Lcom/destroystokyo/paper/util/misc/PooledLinkedHashSets$PooledObjectLinkedOpenHashSet;
  add(Ljava/lang/Object;III)Z
ref com.destroystokyo.paper.util.misc.PlayerAreaMap
  <init>(Lcom/destroystokyo/paper/util/misc/PooledLinkedHashSets;)V
ref com.destroystokyo.paper.util.misc.PooledLinkedHashSets
  <init>
ref com.destroystokyo.paper.util.misc.PooledLinkedHashSets$PooledObjectLinkedOpenHashSet
  <init>(Ljava/lang/Object;)V
