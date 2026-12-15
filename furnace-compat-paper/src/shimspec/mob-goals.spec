# 몹 목표(몹 목표 설계 M1, 2026-11-24 — 공유 설계 furnace/designs/mob-goals-shim-design-2026-11-24.md). 선택기·감싼 목표·목표 shim 은 서버 몹의 선택기를
# 보는 손 조각이고(주인 스레드 규칙은 NmsGoals 가 몹 기준으로 건다 — 목표는 엔티티가 아니라 owner= 를 쓰지 않고 read=any 로 적는다),
# 바닐라 목표 클래스는 멤버 없는 class 줄(instanceof·상속 사슬용 — 서버 목표를 그 클래스의 객체로 보인다, 생성기 전용 생성자로 만든다).
import org.domi.furnace.compat.nms.NmsGoals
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
# 바닐라 목표 클래스(서명표에서 — ai/goal·ai/goal/target 의 바깥 클래스 전부, 열거형 BoatGoals 빼고)
class net.minecraft.world.entity.ai.goal.AvoidEntityGoal
  <init>(Lnet/minecraft/world/entity/PathfinderMob;Ljava/lang/Class;FDD)V -> @hand
  <init>(Lnet/minecraft/world/entity/PathfinderMob;Ljava/lang/Class;FDDLjava/util/function/Predicate;)V -> @hand
  <init>(Lnet/minecraft/world/entity/PathfinderMob;Ljava/lang/Class;Ljava/util/function/Predicate;FDDLjava/util/function/Predicate;)V -> @hand
class net.minecraft.world.entity.ai.goal.BegGoal
  wolf:Lnet/minecraft/world/entity/animal/Wolf; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.BreakDoorGoal
class net.minecraft.world.entity.ai.goal.BreathAirGoal
  mob:Lnet/minecraft/world/entity/PathfinderMob; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
  <init> -> @hand
class net.minecraft.world.entity.ai.goal.BreedGoal
  animal:Lnet/minecraft/world/entity/animal/Animal; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
  <init>(Lnet/minecraft/world/entity/animal/Animal;D)V -> @hand
  <init>(Lnet/minecraft/world/entity/animal/Animal;DLjava/lang/Class;)V -> @hand
class net.minecraft.world.entity.ai.goal.CatLieOnBedGoal
  cat:Lnet/minecraft/world/entity/animal/Cat; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.CatSitOnBlockGoal
  cat:Lnet/minecraft/world/entity/animal/Cat; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.ClimbOnTopOfPowderSnowGoal
  mob:Lnet/minecraft/world/entity/Mob; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.DolphinJumpGoal
  dolphin:Lnet/minecraft/world/entity/animal/Dolphin; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.DoorInteractGoal
class net.minecraft.world.entity.ai.goal.EatBlockGoal
  mob:Lnet/minecraft/world/entity/Mob; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.FleeSunGoal
  mob:Lnet/minecraft/world/entity/PathfinderMob; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
  <init> -> @hand
class net.minecraft.world.entity.ai.goal.FloatGoal
  <init> -> @hand
class net.minecraft.world.entity.ai.goal.FollowBoatGoal
  mob:Lnet/minecraft/world/entity/PathfinderMob; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.FollowFlockLeaderGoal
  mob:Lnet/minecraft/world/entity/animal/AbstractSchoolingFish; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.FollowMobGoal
  mob:Lnet/minecraft/world/entity/Mob; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.FollowOwnerGoal
  tamable:Lnet/minecraft/world/entity/TamableAnimal; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.FollowParentGoal
  <init> -> @hand
class net.minecraft.world.entity.ai.goal.GolemRandomStrollInVillageGoal
class net.minecraft.world.entity.ai.goal.InteractGoal
class net.minecraft.world.entity.ai.goal.JumpGoal
class net.minecraft.world.entity.ai.goal.LandOnOwnersShoulderGoal
  entity:Lnet/minecraft/world/entity/animal/ShoulderRidingEntity; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.LeapAtTargetGoal
  <init> -> @hand
class net.minecraft.world.entity.ai.goal.LlamaFollowCaravanGoal
  llama:Lnet/minecraft/world/entity/animal/horse/Llama; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.LookAtPlayerGoal
  mob:Lnet/minecraft/world/entity/Mob; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
  <init>(Lnet/minecraft/world/entity/Mob;Ljava/lang/Class;F)V -> @hand
  <init>(Lnet/minecraft/world/entity/Mob;Ljava/lang/Class;FF)V -> @hand
  <init>(Lnet/minecraft/world/entity/Mob;Ljava/lang/Class;FFZ)V -> @hand
class net.minecraft.world.entity.ai.goal.LookAtTradingPlayerGoal
  villager:Lnet/minecraft/world/entity/npc/AbstractVillager; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.MeleeAttackGoal
  mob:Lnet/minecraft/world/entity/PathfinderMob; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
  <init> -> @hand
class net.minecraft.world.entity.ai.goal.MoveBackToVillageGoal
class net.minecraft.world.entity.ai.goal.MoveThroughVillageGoal
class net.minecraft.world.entity.ai.goal.MoveToBlockGoal
  mob:Lnet/minecraft/world/entity/PathfinderMob; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal
  <init> -> @hand
class net.minecraft.world.entity.ai.goal.MoveTowardsTargetGoal
  <init> -> @hand
class net.minecraft.world.entity.ai.goal.OcelotAttackGoal
  mob:Lnet/minecraft/world/entity/Mob; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.OfferFlowerGoal
  golem:Lnet/minecraft/world/entity/animal/IronGolem; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.OpenDoorGoal
  <init> -> @hand
class net.minecraft.world.entity.ai.goal.PanicGoal
  mob:Lnet/minecraft/world/entity/PathfinderMob; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
  <init>(Lnet/minecraft/world/entity/PathfinderMob;D)V -> @hand
  <init>(Lnet/minecraft/world/entity/PathfinderMob;DLjava/util/function/Function;)V -> @hand
  <init>(Lnet/minecraft/world/entity/PathfinderMob;DLnet/minecraft/tags/TagKey;)V -> @hand
class net.minecraft.world.entity.ai.goal.PathfindToRaidGoal
  mob:Lnet/minecraft/world/entity/raid/Raider; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.RandomLookAroundGoal
  <init> -> @hand
class net.minecraft.world.entity.ai.goal.RandomStandGoal
  horse:Lnet/minecraft/world/entity/animal/horse/AbstractHorse; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.RandomStrollGoal
  mob:Lnet/minecraft/world/entity/PathfinderMob; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
  <init>(Lnet/minecraft/world/entity/PathfinderMob;D)V -> @hand
  <init>(Lnet/minecraft/world/entity/PathfinderMob;DI)V -> @hand
  <init>(Lnet/minecraft/world/entity/PathfinderMob;DIZ)V -> @hand
class net.minecraft.world.entity.ai.goal.RandomSwimmingGoal
  <init> -> @hand
class net.minecraft.world.entity.ai.goal.RangedAttackGoal
class net.minecraft.world.entity.ai.goal.RangedBowAttackGoal
  mob:Lnet/minecraft/world/entity/monster/Monster; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.RangedCrossbowAttackGoal
  mob:Lnet/minecraft/world/entity/monster/Monster; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.RemoveBlockGoal
class net.minecraft.world.entity.ai.goal.RestrictSunGoal
  <init> -> @hand
class net.minecraft.world.entity.ai.goal.RunAroundLikeCrazyGoal
  horse:Lnet/minecraft/world/entity/animal/horse/AbstractHorse; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal
  mob:Lnet/minecraft/world/entity/TamableAnimal; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.StrollThroughVillageGoal
  mob:Lnet/minecraft/world/entity/PathfinderMob; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.SwellGoal
  creeper:Lnet/minecraft/world/entity/monster/Creeper; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.TemptGoal
  mob:Lnet/minecraft/world/entity/PathfinderMob; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
  <init> -> @hand
class net.minecraft.world.entity.ai.goal.TradeWithPlayerGoal
  mob:Lnet/minecraft/world/entity/npc/AbstractVillager; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.TryFindWaterGoal
  mob:Lnet/minecraft/world/entity/PathfinderMob; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.UseItemGoal
  mob:Lnet/minecraft/world/entity/Mob; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal
  <init> -> @hand
class net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal
  <init>(Lnet/minecraft/world/entity/PathfinderMob;D)V -> @hand
  <init>(Lnet/minecraft/world/entity/PathfinderMob;DF)V -> @hand
class net.minecraft.world.entity.ai.goal.ZombieAttackGoal
  zombie:Lnet/minecraft/world/entity/monster/Zombie; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.target.DefendVillageTargetGoal
class net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal
  <init> -> @hand
class net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal
  <init>(Lnet/minecraft/world/entity/Mob;Ljava/lang/Class;IZZLjava/util/function/Predicate;)V -> @hand
  <init>(Lnet/minecraft/world/entity/Mob;Ljava/lang/Class;Z)V -> @hand
  <init>(Lnet/minecraft/world/entity/Mob;Ljava/lang/Class;ZLjava/util/function/Predicate;)V -> @hand
  <init>(Lnet/minecraft/world/entity/Mob;Ljava/lang/Class;ZZ)V -> @hand
class net.minecraft.world.entity.ai.goal.target.NearestAttackableWitchTargetGoal
class net.minecraft.world.entity.ai.goal.target.NearestHealableRaiderTargetGoal
class net.minecraft.world.entity.ai.goal.target.NonTameRandomTargetGoal
  tamableMob:Lnet/minecraft/world/entity/TamableAnimal; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal
  tameAnimal:Lnet/minecraft/world/entity/TamableAnimal; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal
  tameAnimal:Lnet/minecraft/world/entity/TamableAnimal; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.target.ResetUniversalAngerTargetGoal
  mob:Lnet/minecraft/world/entity/Mob; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
class net.minecraft.world.entity.ai.goal.target.TargetGoal
  mob:Lnet/minecraft/world/entity/Mob; => org.domi.furnace.compat.nms.NmsGoals.ownerMob read=any
# 몹: 두 선택기 필드(플러그인이 바로 읽는다 — 생성기 전용 생성자에서 채운다)와 AI 끄기
class net.minecraft.world.entity.Mob  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  goalSelector = @hand
  targetSelector = @hand
  isNoAi -> @hand read=owner
  setNoAi -> @hand write
  # 길찾기(entity-navigation.spec): 서버 몹 길찾기에 잇는 보기
  navigation => org.domi.furnace.compat.nms.NmsEntityFields.navigation read=owner
  getNavigation -> @hand read=owner
  # 공격 대상(서버 몹의 target — 월드 밖 몹은 setTarget 이 UnsupportedNmsCall)
  getTarget -> @hand read=owner
  setTarget(Lnet/minecraft/world/entity/LivingEntity;)V -> @hand write
  setTarget(Lnet/minecraft/world/entity/LivingEntity;Lorg/bukkit/event/entity/EntityTargetEvent$TargetReason;Z)Z -> @hand write
  # 서버 같은 이름 원시형 필드(=> server, 몸통 복사 잇기 12-05)
  ambientSoundTime:I => server read=owner write
  persistenceRequired:Z => server read=owner write
  xpReward:I => server read=owner write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  restrictRadius:F => server read=owner write
