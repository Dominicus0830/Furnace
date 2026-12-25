# 몹 목표(몹 목표 설계 M1, 2026-11-24 — 공유 설계 furnace/designs/mob-goals-shim-design-2026-11-24.md). 선택기·감싼 목표·목표 shim 은 서버 몹의 선택기를
# 보는 손 조각이고(주인 스레드 규칙은 NmsGoals 가 몹 기준으로 건다 — 목표는 엔티티가 아니라 owner= 를 쓰지 않고 read=any 로 적는다),
# 바닐라 목표 클래스는 멤버 없는 class 줄(instanceof·상속 사슬용 — 서버 목표를 그 클래스의 객체로 보인다, 생성기 전용 생성자로 만든다).
import org.domi.furnace.compat.nms.NmsGoals
# 목표가 자기 필드로 갖는 형식(2026-12-22, goal-own 줄) — Paper 껍데기가 이긴다
ref net.minecraft.world.entity.ai.targeting.TargetingConditions
class net.minecraft.world.entity.ai.goal.Goal
  <init> -> @hand
  canUse -> @each(NmsGoals.canUse) read=any
  canContinueToUse -> @hand read=any
  isInterruptable -> @hand read=any
  start -> @hand read=any
  stop -> @hand read=any
  requiresUpdateEveryTick -> @hand read=any
  tick -> @hand read=any
  setFlags -> @hand read=any
  getFlags -> @hand read=any
  adjustedTickDelay -> @hand read=any
  reducedTickDelay -> @hand pure
  toString -> @hand pure
# Paper 순서(UNKNOWN_BEHAVIOR 가 0 — Paper 1.21.1 jar 의 정적 초기화 순서)
class net.minecraft.world.entity.ai.goal.Goal$Flag
  UNKNOWN_BEHAVIOR
  MOVE
  LOOK
  JUMP
  TARGET
class net.minecraft.world.entity.ai.goal.WrappedGoal
  <init> -> @hand
  canUse -> @hand read=any
  canContinueToUse -> @hand read=any
  isInterruptable -> @hand read=any
  start -> @hand read=any
  stop -> @hand read=any
  requiresUpdateEveryTick -> @hand read=any
  adjustedTickDelay -> @hand read=any
  tick -> @hand read=any
  setFlags -> @hand read=any
  getFlags -> @hand read=any
  canBeReplacedBy -> @hand read=any
  getGoal -> @hand read=any
  getPriority -> @hand read=any
  isRunning() -> @hand read=any
  equals -> @hand read=any
  hashCode -> @hand read=any
class net.minecraft.world.entity.ai.goal.GoalSelector
  addGoal -> @hand read=any
  removeGoal -> @hand read=any
  removeAllGoals -> @hand read=any
  getAvailableGoals -> @hand read=any
  tick -> @hand read=any
  tickRunningGoals -> @hand read=any
  disableControlFlag -> @hand read=any
  enableControlFlag -> @hand read=any
  setControlFlag -> @hand read=any
  inactiveTick -> @hand read=any
  hasTasks -> @hand read=any
  <init> -> @hand
class net.minecraft.world.entity.ai.goal.AvoidEntityGoal
  maxDist:F => goal port
  sprintSpeedModifier:D => goal port
  mob:Lnet/minecraft/world/entity/PathfinderMob; => goal-own port
  walkSpeedModifier:D => goal-own port
  toAvoid:Lnet/minecraft/world/entity/LivingEntity; => goal-own port write
  path:Lnet/minecraft/world/level/pathfinder/Path; => goal-own port write
  pathNav:Lnet/minecraft/world/entity/ai/navigation/PathNavigation; => goal-own port
  avoidClass:Ljava/lang/Class; => goal-own port
  avoidPredicate:Ljava/util/function/Predicate; => goal-own port
  predicateOnAvoidEntity:Ljava/util/function/Predicate; => goal-own port
  avoidEntityTargeting:Lnet/minecraft/world/entity/ai/targeting/TargetingConditions; => goal-own port
  <init>(Lnet/minecraft/world/entity/PathfinderMob;Ljava/lang/Class;FDD)V -> @hand
  <init>(Lnet/minecraft/world/entity/PathfinderMob;Ljava/lang/Class;FDDLjava/util/function/Predicate;)V -> @hand
  <init>(Lnet/minecraft/world/entity/PathfinderMob;Ljava/lang/Class;Ljava/util/function/Predicate;FDDLjava/util/function/Predicate;)V -> @hand
class net.minecraft.world.entity.ai.goal.BegGoal
  lookDistance:F => goal port
  lookTime:I => goal port write
  wolf:Lnet/minecraft/world/entity/animal/Wolf; => goal-own port
  player:Lnet/minecraft/world/entity/player/Player; => goal-own port write
  level:Lnet/minecraft/server/level/ServerLevel; => goal-own port
  begTargeting:Lnet/minecraft/world/entity/ai/targeting/TargetingConditions; => goal-own port
class net.minecraft.world.entity.ai.goal.BreakDoorGoal
  breakTime:I => goal port write
  doorBreakTime:I => goal port write
  lastBreakProgress:I => goal port write
  validDifficulties:Ljava/util/function/Predicate; => goal-own port
class net.minecraft.world.entity.ai.goal.BreathAirGoal
  mob:Lnet/minecraft/world/entity/PathfinderMob; => goal-own port
  <init> -> @hand
class net.minecraft.world.entity.ai.goal.BreedGoal
  loveTime:I => goal port write
  speedModifier:D => goal port
  animal:Lnet/minecraft/world/entity/animal/Animal; => goal-own port
  partnerClass:Ljava/lang/Class; => goal-own port
  level:Lnet/minecraft/server/level/ServerLevel; => goal-own port
  partner:Lnet/minecraft/world/entity/animal/Animal; => goal-own port write
  <init>(Lnet/minecraft/world/entity/animal/Animal;D)V -> @hand
  <init>(Lnet/minecraft/world/entity/animal/Animal;DLjava/lang/Class;)V -> @hand
class net.minecraft.world.entity.ai.goal.CatLieOnBedGoal
  cat:Lnet/minecraft/world/entity/animal/Cat; => goal-own port
class net.minecraft.world.entity.ai.goal.CatSitOnBlockGoal
  cat:Lnet/minecraft/world/entity/animal/Cat; => goal-own port
class net.minecraft.world.entity.ai.goal.ClimbOnTopOfPowderSnowGoal
  mob:Lnet/minecraft/world/entity/Mob; => goal-own port
  level:Lnet/minecraft/world/level/Level; => goal-own port
class net.minecraft.world.entity.ai.goal.DolphinJumpGoal
  dolphin:Lnet/minecraft/world/entity/animal/Dolphin; => goal-own port
  interval:I => goal-own port
  breached:Z => goal-own port write
class net.minecraft.world.entity.ai.goal.DoorInteractGoal
  doorOpenDirX:F => goal port write
  doorOpenDirZ:F => goal port write
  hasDoor:Z => goal port write
  passed:Z => goal port write
  mob:Lnet/minecraft/world/entity/Mob; => goal-own port write
  doorPos:Lnet/minecraft/core/BlockPos; => goal-own port write
class net.minecraft.world.entity.animal.horse.SkeletonTrapGoal
class net.minecraft.world.entity.ai.goal.EatBlockGoal
  eatAnimationTick:I => goal port write
  mob:Lnet/minecraft/world/entity/Mob; => goal-own port
  level:Lnet/minecraft/world/level/Level; => goal-own port
class net.minecraft.world.entity.ai.goal.FleeSunGoal
  speedModifier:D => goal port
  wantedX:D => goal port write
  wantedY:D => goal port write
  wantedZ:D => goal port write
  mob:Lnet/minecraft/world/entity/PathfinderMob; => goal-own port
  level:Lnet/minecraft/world/level/Level; => goal-own port
  <init> -> @hand
class net.minecraft.world.entity.ai.goal.FloatGoal
  mob:Lnet/minecraft/world/entity/Mob; => goal-own port
  <init> -> @hand
class net.minecraft.world.entity.ai.goal.FollowBoatGoal
  mob:Lnet/minecraft/world/entity/PathfinderMob; => goal-own port
  timeToRecalcPath:I => goal-own port write
  following:Lnet/minecraft/world/entity/player/Player; => goal-own port write
class net.minecraft.world.entity.ai.goal.FollowFlockLeaderGoal
  nextStartTick:I => goal port write
  timeToRecalcPath:I => goal port write
  mob:Lnet/minecraft/world/entity/animal/AbstractSchoolingFish; => goal-own port
class net.minecraft.world.entity.ai.goal.FollowMobGoal
  areaSize:F => goal port
  oldWaterCost:F => goal port write
  speedModifier:D => goal port
  stopDistance:F => goal port
  timeToRecalcPath:I => goal port write
  mob:Lnet/minecraft/world/entity/Mob; => goal-own port
  followPredicate:Ljava/util/function/Predicate; => goal-own port
  followingMob:Lnet/minecraft/world/entity/Mob; => goal-own port write
  navigation:Lnet/minecraft/world/entity/ai/navigation/PathNavigation; => goal-own port
class net.minecraft.world.entity.ai.goal.FollowOwnerGoal
  oldWaterCost:F => goal port write
  speedModifier:D => goal port
  startDistance:F => goal port
  stopDistance:F => goal port
  timeToRecalcPath:I => goal port write
  tamable:Lnet/minecraft/world/entity/TamableAnimal; => goal-own port
  owner:Lnet/minecraft/world/entity/LivingEntity; => goal-own port write
  navigation:Lnet/minecraft/world/entity/ai/navigation/PathNavigation; => goal-own port
class net.minecraft.world.entity.ai.goal.FollowParentGoal
  speedModifier:D => goal port
  timeToRecalcPath:I => goal port write
  animal:Lnet/minecraft/world/entity/animal/Animal; => goal-own port
  parent:Lnet/minecraft/world/entity/animal/Animal; => goal-own port write
  <init> -> @hand
class net.minecraft.world.entity.ai.goal.GolemRandomStrollInVillageGoal
class net.minecraft.world.entity.ai.goal.InteractGoal
class net.minecraft.world.entity.ai.goal.JumpGoal
class net.minecraft.world.entity.ai.goal.LandOnOwnersShoulderGoal
  entity:Lnet/minecraft/world/entity/animal/ShoulderRidingEntity; => goal-own port
  owner:Lnet/minecraft/server/level/ServerPlayer; => goal-own port write
  isSittingOnShoulder:Z => goal-own port write
class net.minecraft.world.entity.ai.goal.LeapAtTargetGoal
  yd:F => goal port
  mob:Lnet/minecraft/world/entity/Mob; => goal-own port
  target:Lnet/minecraft/world/entity/LivingEntity; => goal-own port write
  <init> -> @hand
class net.minecraft.world.entity.ai.goal.LlamaFollowCaravanGoal
  distCheckCounter:I => goal port write
  speedModifier:D => goal port write
  llama:Lnet/minecraft/world/entity/animal/horse/Llama; => goal-own port
class net.minecraft.world.entity.ai.goal.LookAtPlayerGoal
  lookDistance:F => goal port
  lookTime:I => goal port write
  onlyHorizontal:Z => goal port
  probability:F => goal port
  mob:Lnet/minecraft/world/entity/Mob; => goal-own port
  lookAt:Lnet/minecraft/world/entity/Entity; => goal-own port write
  lookAtType:Ljava/lang/Class; => goal-own port
  lookAtContext:Lnet/minecraft/world/entity/ai/targeting/TargetingConditions; => goal-own port
  <init>(Lnet/minecraft/world/entity/Mob;Ljava/lang/Class;F)V -> @hand
  <init>(Lnet/minecraft/world/entity/Mob;Ljava/lang/Class;FF)V -> @hand
  <init>(Lnet/minecraft/world/entity/Mob;Ljava/lang/Class;FFZ)V -> @hand
class net.minecraft.world.entity.ai.goal.LookAtTradingPlayerGoal
  villager:Lnet/minecraft/world/entity/npc/AbstractVillager; => goal-own port
class net.minecraft.world.entity.ai.goal.MeleeAttackGoal
  followingTargetEvenIfNotSeen:Z => goal port
  lastCanUseCheck:J => goal port write
  pathedTargetX:D => goal port write
  pathedTargetY:D => goal port write
  pathedTargetZ:D => goal port write
  speedModifier:D => goal port
  ticksUntilNextAttack:I => goal port write
  ticksUntilNextPathRecalculation:I => goal port write
  mob:Lnet/minecraft/world/entity/PathfinderMob; => goal-own port
  path:Lnet/minecraft/world/level/pathfinder/Path; => goal-own port write
  attackInterval:I => goal-own port
  <init> -> @hand
class net.minecraft.world.entity.ai.goal.MoveBackToVillageGoal
class net.minecraft.world.entity.ai.goal.MoveThroughVillageGoal
  distanceToPoi:I => goal port
  onlyAtNight:Z => goal port
  speedModifier:D => goal port
  mob:Lnet/minecraft/world/entity/PathfinderMob; => goal-own port
  path:Lnet/minecraft/world/level/pathfinder/Path; => goal-own port write
  poiPos:Lnet/minecraft/core/BlockPos; => goal-own port write
  visited:Ljava/util/List; => goal-own port
  canDealWithDoors:Ljava/util/function/BooleanSupplier; => goal-own port
class net.minecraft.world.entity.ai.goal.MoveToBlockGoal
  maxStayTicks:I => goal port write
  reachedTarget:Z => goal port write
  searchRange:I => goal port
  speedModifier:D => goal port
  tryTicks:I => goal port write
  verticalSearchRange:I => goal port
  verticalSearchStart:I => goal port write
  mob:Lnet/minecraft/world/entity/PathfinderMob; => goal-own port
  nextStartTick:I => goal-own port write
  blockPos:Lnet/minecraft/core/BlockPos; => goal-own port write
class net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal
  speedModifier:D => goal port
  wantedX:D => goal port write
  wantedY:D => goal port write
  wantedZ:D => goal port write
  mob:Lnet/minecraft/world/entity/PathfinderMob; => goal-own port
  <init> -> @hand
class net.minecraft.world.entity.ai.goal.MoveTowardsTargetGoal
  speedModifier:D => goal port
  wantedX:D => goal port write
  wantedY:D => goal port write
  wantedZ:D => goal port write
  within:F => goal port
  mob:Lnet/minecraft/world/entity/PathfinderMob; => goal-own port
  target:Lnet/minecraft/world/entity/LivingEntity; => goal-own port write
  <init> -> @hand
class net.minecraft.world.entity.ai.goal.OcelotAttackGoal
  attackTime:I => goal port write
  mob:Lnet/minecraft/world/entity/Mob; => goal-own port
  target:Lnet/minecraft/world/entity/LivingEntity; => goal-own port write
class net.minecraft.world.entity.ai.goal.OfferFlowerGoal
  golem:Lnet/minecraft/world/entity/animal/IronGolem; => goal-own port
  villager:Lnet/minecraft/world/entity/npc/Villager; => goal-own port write
  tick:I => goal-own port write
class net.minecraft.world.entity.ai.goal.OpenDoorGoal
  closeDoor:Z => goal port
  forgetTime:I => goal port write
  <init> -> @hand
class net.minecraft.world.entity.ai.goal.PanicGoal
  isRunning:Z => goal port write
  speedModifier:D => goal port
  mob:Lnet/minecraft/world/entity/PathfinderMob; => goal-own port
  posX:D => goal-own port write
  posY:D => goal-own port write
  posZ:D => goal-own port write
  panicCausingDamageTypes:Ljava/util/function/Function; => goal-own port
  <init>(Lnet/minecraft/world/entity/PathfinderMob;D)V -> @hand
  <init>(Lnet/minecraft/world/entity/PathfinderMob;DLjava/util/function/Function;)V -> @hand
  <init>(Lnet/minecraft/world/entity/PathfinderMob;DLnet/minecraft/tags/TagKey;)V -> @hand
class net.minecraft.world.entity.ai.goal.PathfindToRaidGoal
  mob:Lnet/minecraft/world/entity/raid/Raider; => goal-own port
  recruitmentTick:I => goal-own port write
class net.minecraft.world.entity.ai.goal.RandomLookAroundGoal
  lookTime:I => goal port write
  relX:D => goal port write
  relZ:D => goal port write
  mob:Lnet/minecraft/world/entity/Mob; => goal-own port
  <init> -> @hand
class net.minecraft.world.entity.ai.goal.RandomStandGoal
  nextStand:I => goal port write
  horse:Lnet/minecraft/world/entity/animal/horse/AbstractHorse; => goal-own port
class net.minecraft.world.entity.ai.goal.RandomStrollGoal
  checkNoActionTime:Z => goal port
  forceTrigger:Z => goal port write
  interval:I => goal port write
  speedModifier:D => goal port
  wantedX:D => goal port write
  wantedY:D => goal port write
  wantedZ:D => goal port write
  mob:Lnet/minecraft/world/entity/PathfinderMob; => goal-own port
  <init>(Lnet/minecraft/world/entity/PathfinderMob;D)V -> @hand
  <init>(Lnet/minecraft/world/entity/PathfinderMob;DI)V -> @hand
  <init>(Lnet/minecraft/world/entity/PathfinderMob;DIZ)V -> @hand
class net.minecraft.world.entity.ai.goal.RandomSwimmingGoal
  <init> -> @hand
class net.minecraft.world.entity.ai.goal.RangedAttackGoal
  attackIntervalMin:I => goal port
  attackRadius:F => goal port
  attackRadiusSqr:F => goal port
  attackTime:I => goal port write
  seeTime:I => goal port write
  speedModifier:D => goal port
  mob:Lnet/minecraft/world/entity/Mob; => goal-own port
  rangedAttackMob:Lnet/minecraft/world/entity/monster/RangedAttackMob; => goal-own port
  target:Lnet/minecraft/world/entity/LivingEntity; => goal-own port write
  attackIntervalMax:I => goal-own port
class net.minecraft.world.entity.ai.goal.RangedBowAttackGoal
  attackIntervalMin:I => goal port write
  attackRadiusSqr:F => goal port
  attackTime:I => goal port write
  seeTime:I => goal port write
  speedModifier:D => goal port
  strafingBackwards:Z => goal port write
  strafingClockwise:Z => goal port write
  strafingTime:I => goal port write
  mob:Lnet/minecraft/world/entity/monster/Monster; => goal-own port
class net.minecraft.world.entity.ai.goal.RangedCrossbowAttackGoal
  attackDelay:I => goal port write
  attackRadiusSqr:F => goal port
  seeTime:I => goal port write
  speedModifier:D => goal port
  updatePathDelay:I => goal port write
  mob:Lnet/minecraft/world/entity/monster/Monster; => goal-own port
class net.minecraft.world.entity.ai.goal.RemoveBlockGoal
  ticksSinceReachedGoal:I => goal port write
  blockToRemove:Lnet/minecraft/world/level/block/Block; => goal-own port
  removerMob:Lnet/minecraft/world/entity/Mob; => goal-own port
class net.minecraft.world.entity.ai.goal.RestrictSunGoal
  mob:Lnet/minecraft/world/entity/PathfinderMob; => goal-own port
  <init> -> @hand
class net.minecraft.world.entity.ai.goal.RunAroundLikeCrazyGoal
  posX:D => goal port write
  posY:D => goal port write
  posZ:D => goal port write
  speedModifier:D => goal port
  horse:Lnet/minecraft/world/entity/animal/horse/AbstractHorse; => goal-own port
class net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal
  mob:Lnet/minecraft/world/entity/TamableAnimal; => goal-own port
class net.minecraft.world.entity.ai.goal.StrollThroughVillageGoal
  interval:I => goal port
  mob:Lnet/minecraft/world/entity/PathfinderMob; => goal-own port
  wantedPos:Lnet/minecraft/core/BlockPos; => goal-own port write
class net.minecraft.world.entity.ai.goal.SwellGoal
  creeper:Lnet/minecraft/world/entity/monster/Creeper; => goal-own port
  target:Lnet/minecraft/world/entity/LivingEntity; => goal-own port write
class net.minecraft.world.entity.ai.goal.TemptGoal
  calmDown:I => goal port write
  canScare:Z => goal port
  isRunning:Z => goal port write
  pRotX:D => goal port write
  pRotY:D => goal port write
  px:D => goal port write
  py:D => goal port write
  pz:D => goal port write
  speedModifier:D => goal port
  mob:Lnet/minecraft/world/entity/PathfinderMob; => goal-own port
  targetingConditions:Lnet/minecraft/world/entity/ai/targeting/TargetingConditions; => goal-own port
  player:Lnet/minecraft/world/entity/LivingEntity; => goal-own port write
  items:Ljava/util/function/Predicate; => goal-own port
  <init> -> @hand
class net.minecraft.world.entity.ai.goal.TradeWithPlayerGoal
  mob:Lnet/minecraft/world/entity/npc/AbstractVillager; => goal-own port
class net.minecraft.world.entity.ai.goal.TryFindWaterGoal
  mob:Lnet/minecraft/world/entity/PathfinderMob; => goal-own port
class net.minecraft.world.entity.ai.goal.UseItemGoal
  mob:Lnet/minecraft/world/entity/Mob; => goal-own port
  item:Lnet/minecraft/world/item/ItemStack; => goal-own port
  canUseSelector:Ljava/util/function/Predicate; => goal-own port
  finishUsingSound:Lnet/minecraft/sounds/SoundEvent; => goal-own port
class net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal
  <init> -> @hand
class net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal
  probability:F => goal port
  <init>(Lnet/minecraft/world/entity/PathfinderMob;D)V -> @hand
  <init>(Lnet/minecraft/world/entity/PathfinderMob;DF)V -> @hand
class net.minecraft.world.entity.ai.goal.ZombieAttackGoal
  raiseArmTicks:I => goal port write
  zombie:Lnet/minecraft/world/entity/monster/Zombie; => goal-own port
class net.minecraft.world.entity.ai.goal.target.DefendVillageTargetGoal
  golem:Lnet/minecraft/world/entity/animal/IronGolem; => goal-own port
  potentialTarget:Lnet/minecraft/world/entity/LivingEntity; => goal-own port write
  attackTargeting:Lnet/minecraft/world/entity/ai/targeting/TargetingConditions; => goal-own port
class net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal
  alertSameType:Z => goal port write
  timestamp:I => goal port write
  toIgnoreDamage:[Ljava/lang/Class; => goal-own port
  toIgnoreAlert:[Ljava/lang/Class; => goal-own port write
  <init> -> @hand
class net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal
  randomInterval:I => goal port
  targetType:Ljava/lang/Class; => goal-own port
  target:Lnet/minecraft/world/entity/LivingEntity; => goal-own port write
  targetConditions:Lnet/minecraft/world/entity/ai/targeting/TargetingConditions; => goal-own port write
  <init>(Lnet/minecraft/world/entity/Mob;Ljava/lang/Class;IZZLnet/minecraft/world/entity/ai/targeting/TargetingConditions$Selector;)V -> @hand
  <init>(Lnet/minecraft/world/entity/Mob;Ljava/lang/Class;Z)V -> @hand
  <init>(Lnet/minecraft/world/entity/Mob;Ljava/lang/Class;ZLnet/minecraft/world/entity/ai/targeting/TargetingConditions$Selector;)V -> @hand
  <init>(Lnet/minecraft/world/entity/Mob;Ljava/lang/Class;ZZ)V -> @hand
class net.minecraft.world.entity.ai.goal.target.NearestAttackableWitchTargetGoal
  canAttack:Z => goal-own port write
class net.minecraft.world.entity.ai.goal.target.NearestHealableRaiderTargetGoal
  cooldown:I => goal-own port write
class net.minecraft.world.entity.ai.goal.target.NonTameRandomTargetGoal
  tamableMob:Lnet/minecraft/world/entity/TamableAnimal; => goal-own port
class net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal
  timestamp:I => goal port write
  tameAnimal:Lnet/minecraft/world/entity/TamableAnimal; => goal-own port
  ownerLastHurtBy:Lnet/minecraft/world/entity/LivingEntity; => goal-own port write
class net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal
  timestamp:I => goal port write
  tameAnimal:Lnet/minecraft/world/entity/TamableAnimal; => goal-own port
  ownerLastHurt:Lnet/minecraft/world/entity/LivingEntity; => goal-own port write
class net.minecraft.world.entity.ai.goal.target.ResetUniversalAngerTargetGoal
  alertOthersOfSameType:Z => goal port
  lastHurtByPlayerTimestamp:I => goal port write
  mob:Lnet/minecraft/world/entity/Mob; => goal-own port
class net.minecraft.world.entity.ai.goal.target.TargetGoal
  mustReach:Z => goal port
  mustSee:Z => goal port
  reachCache:I => goal port write
  reachCacheTime:I => goal port write
  unseenMemoryTicks:I => goal port write
  unseenTicks:I => goal port write
  mob:Lnet/minecraft/world/entity/Mob; => goal-own port
  targetMob:Lnet/minecraft/world/entity/LivingEntity; => goal-own port write
# 몹: 두 선택기 필드(플러그인이 바로 읽는다 — 생성기 전용 생성자에서 채운다)와 AI 끄기
class net.minecraft.world.entity.Mob  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  lootTable => org.domi.furnace.compat.nms.NmsMobValueFields.lootTable read=owner write
  leashData:Lnet/minecraft/world/entity/Leashable$LeashData; => org.domi.furnace.compat.nms.NmsLeashes.data read=owner write
  lootTableSeed => org.domi.furnace.compat.nms.NmsMobValueFields.lootTableSeed read=owner write
  goalSelector = @hand
  targetSelector = @hand
  goalFloat => org.domi.furnace.compat.nms.NmsEntityFields.goalFloat port write
  isNoAi -> @hand read=owner
  setNoAi -> @hand write
  customServerAiStep -> @hand write
  dropLeash(ZZ)V -> @hand write
  # 길찾기(entity-navigation.spec): 서버 몹 길찾기에 잇는 보기
  navigation => org.domi.furnace.compat.nms.NmsEntityFields.navigation read=owner write
  getNavigation -> @hand read=owner
  # 제어(entity-controls.spec, 2026-12-16): 서버 몹 제어에 묶인 보기
  moveControl => org.domi.furnace.compat.nms.NmsEntityFields.moveControl read=owner
  lookControl => org.domi.furnace.compat.nms.NmsEntityFields.lookControl read=owner
  jumpControl => org.domi.furnace.compat.nms.NmsEntityFields.jumpControl read=owner
  bodyRotationControl => org.domi.furnace.compat.nms.NmsEntityFields.bodyRotationControl read=owner
  getMoveControl -> @hand read=owner
  # 장비 목록(2026-12-18): 서버 몹의 장비 칸에 묶인 목록(final — 읽기만)
  handItems => org.domi.furnace.compat.nms.NmsEntityFields.handItems read=any
  armorItems => org.domi.furnace.compat.nms.NmsEntityFields.armorItems read=any
  handDropChances => org.domi.furnace.compat.nms.NmsEntityFields.handDropChances read=owner
  armorDropChances => org.domi.furnace.compat.nms.NmsEntityFields.armorDropChances read=owner
  bodyArmorItem => org.domi.furnace.compat.nms.NmsEntityFields.bodyArmorItem read=any write
  bodyArmorDropChance:F => org.domi.furnace.compat.nms.NmsEntityFields.bodyArmorDropChance read=owner write
  getLookControl -> @hand read=owner
  getJumpControl -> @hand read=owner
  # 공격 대상(서버 몹의 target — 월드 밖 몹은 setTarget 이 UnsupportedNmsCall)
  # 길 종류별 비용(Mob.pathfindingMalus 는 private — 두 접근자가 서버 몹의 표를 읽고 쓴다, 2026-12-17)
  getPathfindingMalus -> @hand read=owner
  setPathfindingMalus -> @hand write
  getSensing -> @hand read=owner
  getTarget -> @hand read=owner
  setTarget(Lnet/minecraft/world/entity/LivingEntity;)V -> @hand write
  setTarget(Lnet/minecraft/world/entity/LivingEntity;Lorg/bukkit/event/entity/EntityTargetEvent$TargetReason;Z)Z -> @hand write
  # 서버 같은 이름 원시형 필드(=> server, 몸통 복사 잇기 12-05)
  ambientSoundTime:I => server read=owner write
  persistenceRequired:Z => server read=owner write
  xpReward:I => server read=owner write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  restrictRadius:F => server read=owner write
  aware => org.domi.furnace.compat.nms.NmsEntityFields.mobAware read=owner write
  restrictCenter => org.domi.furnace.compat.nms.NmsEntityServerFields.mobRestrictCenter read=owner write

# 감각(Mob.getSensing 이 돌려준다 — 생성자·필드는 Paper 몸통, 보기는 NmsLinkedSensing)
ref net.minecraft.world.entity.ai.sensing.Sensing
  <init>(Lnet/minecraft/world/entity/Mob;)V
  tick
  hasLineOfSight
# 몹 안쪽 목표(2026-12-22, docs/compat/mob-own-goals-2026-12-22.md): 몹이 필드로 쥐는 목표만 제 바닐라 클래스로 보인다(서버 이름 짝은 GoalClasses.MOB_OWN)
ref net.minecraft.world.entity.monster.Phantom$AttackPhase
class net.minecraft.world.entity.animal.Bee$BaseBeeGoal
class net.minecraft.world.entity.animal.Bee$BeePollinateGoal
  successfulPollinatingTicks:I => goal-own port write
  lastSoundPlayedTick:I => goal-own port write
  pollinating:Z => goal-own port write
  pollinatingTicks:I => goal-own port write
class net.minecraft.world.entity.animal.Bee$BeeGoToHiveGoal
  travellingTicks:I => goal-own port write
  ticksStuck:I => goal-own port write
  blacklistedTargets => goal-own port
class net.minecraft.world.entity.animal.Bee$BeeGoToKnownFlowerGoal
  travellingTicks:I => goal-own port write
class net.minecraft.world.entity.animal.Panda$PandaLookAtPlayerGoal
  panda => goal-own port
class net.minecraft.world.entity.animal.Ocelot$OcelotTemptGoal
  ocelot => goal-own port
class net.minecraft.world.entity.animal.Ocelot$OcelotAvoidEntityGoal
  ocelot => goal-own port
class net.minecraft.world.entity.animal.Cat$CatAvoidEntityGoal
  cat => goal-own port
class net.minecraft.world.entity.monster.Silverfish$SilverfishWakeUpFriendsGoal
  silverfish => goal-own port
  lookForFriends:I => goal-own port write
class net.minecraft.world.entity.monster.Guardian$GuardianAttackGoal
  guardian => goal-own port
  elder:Z => goal-own port
  attackTime:I => goal-own port write
ref net.minecraft.world.entity.ai.targeting.TargetingConditions$Selector
  test
