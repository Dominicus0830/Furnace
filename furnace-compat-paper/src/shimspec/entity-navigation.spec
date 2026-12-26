# 몹 길찾기(2026-12-05): 월드에 있는 몹의 Mob.navigation·getNavigation 은 서버 몹 길찾기에 잇는 손 하위 클래스(NmsLinkedNavigation) — 서버 길찾기 종류와 같은
# 바닐라 클래스를 잇고 공개 메서드를 전부 서버 길찾기로 넘긴다. 하위 클래스가 껍데기의 진짜 생성자(Paper 몸통)를 부르고 같은 서술자로 덮어쓰므로 덮는 멤버를 전부 적는다.
ref net.minecraft.world.entity.ai.navigation.PathNavigation
  # 필드(2026-12-16, => bound — 묶인 보기는 서버 길찾기의 같은 이름 필드, new 로 만든 것은 제 필드). 증명기 wide(tools/runner/proof/FieldProof.java) 통과 줄
  hasDelayedRecomputation:Z => bound port write
  isStuck:Z => bound port write
  lastStuckCheck:I => bound port write
  lastTimeoutCheck:J => bound port write
  maxDistanceToWaypoint:F => bound port write
  maxVisitedNodesMultiplier:F => bound port write
  speedModifier:D => bound port write
  tick:I => bound port write
  timeLastRecompute:J => bound port write
  timeoutLimit:D => bound port write
  timeoutTimer:J => bound port write
  resetMaxVisitedNodesMultiplier
  setMaxVisitedNodesMultiplier
  getTargetPos
  setSpeedModifier
  recomputePath
  createPath(Ljava/util/stream/Stream;I)Lnet/minecraft/world/level/pathfinder/Path;
  createPath(Ljava/util/Set;I)Lnet/minecraft/world/level/pathfinder/Path;
  createPath(Lnet/minecraft/core/BlockPos;I)Lnet/minecraft/world/level/pathfinder/Path;
  createPath(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/Entity;I)Lnet/minecraft/world/level/pathfinder/Path;
  createPath(Lnet/minecraft/core/BlockPos;II)Lnet/minecraft/world/level/pathfinder/Path;
  createPath(Lnet/minecraft/world/entity/Entity;I)Lnet/minecraft/world/level/pathfinder/Path;
  moveTo(DDDD)Z
  moveTo(DDDID)Z
  moveTo(Lnet/minecraft/world/entity/Entity;D)Z
  moveTo(Lnet/minecraft/world/level/pathfinder/Path;D)Z
  getPath
  tick()V
  isDone
  isInProgress
  stop
  isStableDestination
  setCanFloat
  canFloat
  shouldRecomputePath
  getMaxDistanceToWaypoint
  isStuck()Z
  getNodeEvaluator
ref net.minecraft.world.level.pathfinder.NodeEvaluator
  setCanOpenDoors
  setCanPassDoors
  setCanFloat
  canOpenDoors()Z
  canPassDoors()Z
ref net.minecraft.world.entity.ai.navigation.GroundPathNavigation
  avoidSun:Z => bound port write
  <init>
  createPath(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/Entity;I)Lnet/minecraft/world/level/pathfinder/Path;
  createPath(Lnet/minecraft/world/entity/Entity;I)Lnet/minecraft/world/level/pathfinder/Path;
  setCanOpenDoors
  setAvoidSun
  setCanWalkOverFences
ref net.minecraft.world.entity.ai.navigation.WallClimberNavigation
  <init>
  createPath(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/Entity;I)Lnet/minecraft/world/level/pathfinder/Path;
  createPath(Lnet/minecraft/world/entity/Entity;I)Lnet/minecraft/world/level/pathfinder/Path;
  moveTo(Lnet/minecraft/world/entity/Entity;D)Z
  tick()V
ref net.minecraft.world.entity.ai.navigation.FlyingPathNavigation
  <init>
  createPath(Lnet/minecraft/world/entity/Entity;I)Lnet/minecraft/world/level/pathfinder/Path;
  tick()V
  setCanOpenDoors
  isStableDestination
ref net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation
  allowBreaching:Z => bound port write
  <init>
  isStableDestination
ref net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation
  <init>
  isStableDestination
  setCanFloat
ref net.minecraft.world.level.pathfinder.Path
  <init>(Ljava/util/List;Lnet/minecraft/core/BlockPos;Z)V
  getNodeCount
  getNode
  getTarget
  canReach
  getNextNodeIndex
  setNextNodeIndex
ref net.minecraft.world.level.pathfinder.Node
  <init>(III)V
