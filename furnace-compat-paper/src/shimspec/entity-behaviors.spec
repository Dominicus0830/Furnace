# 몹 두뇌 행동(2026-12-16, 설계 docs/compat/bound-mob-ai-views-2026-12-16.md 3장): 서버 행동과 단순 이름이 같은 바닐라 행동 클래스.
# 두뇌 보기(NmsLinkedBrain)가 서버 행동마다 이 클래스 객체를 생성자 없이 만들어 묶는다(NmsBoundCalls.bind). BehaviorControl 메서드는 -> @bound
# (묶였으면 서버 행동이 돌린다, 아니면 Paper 몸통 — Behavior·GateBehavior·DoNothing 에서 final 이라 하위 클래스로 덮을 수 없다).
# 필드 줄은 => bound — 증명기 wide(tools/runner/proof/FieldProof.java) 통과 줄(OneShot 은 바닐라가 추상이라 보기를 못 만들어 뺐다. 공개 아닌 열거형 CrossbowAttack.crossbowState·ShootTongue.state 는
# 접근자 서술자에 그 형식을 못 써서 뺐다).
ref net.minecraft.world.entity.ai.behavior.Behavior
  getStatus()Lnet/minecraft/world/entity/ai/behavior/Behavior$Status; -> @bound
  tryStart(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;J)Z -> @bound
  tickOrStop(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;J)V -> @bound
  doStop(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;J)V -> @bound
  debugString()Ljava/lang/String; -> @bound
  maxDuration:I => bound port
  minDuration:I => bound port
  status:Lnet/minecraft/world/entity/ai/behavior/Behavior$Status; => bound port write
ref net.minecraft.world.entity.ai.behavior.GateBehavior
  getStatus()Lnet/minecraft/world/entity/ai/behavior/Behavior$Status; -> @bound
  tryStart(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;J)Z -> @bound
  tickOrStop(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;J)V -> @bound
  doStop(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;J)V -> @bound
  debugString()Ljava/lang/String; -> @bound
  orderPolicy:Lnet/minecraft/world/entity/ai/behavior/GateBehavior$OrderPolicy; => bound port
  runningPolicy:Lnet/minecraft/world/entity/ai/behavior/GateBehavior$RunningPolicy; => bound port
  status:Lnet/minecraft/world/entity/ai/behavior/Behavior$Status; => bound port write
ref net.minecraft.world.entity.ai.behavior.DoNothing
  getStatus()Lnet/minecraft/world/entity/ai/behavior/Behavior$Status; -> @bound
  tryStart(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;J)Z -> @bound
  tickOrStop(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;J)V -> @bound
  doStop(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;J)V -> @bound
  debugString()Ljava/lang/String; -> @bound
  endTimestamp:J => bound port write
  maxDuration:I => bound port
  minDuration:I => bound port
  status:Lnet/minecraft/world/entity/ai/behavior/Behavior$Status; => bound port write
ref net.minecraft.world.entity.ai.behavior.AnimalMakeLove
  closeEnoughDistance:I => bound port
  spawnChildAtTime:J => bound port write
  speedModifier:F => bound port
ref net.minecraft.world.entity.ai.behavior.AnimalPanic
  speedMultiplier:F => bound port
ref net.minecraft.world.entity.ai.behavior.CelebrateVillagersSurvivedRaid
ref net.minecraft.world.entity.ai.behavior.CountDownCooldownTicks
ref net.minecraft.world.entity.ai.behavior.Croak
  croakCounter:I => bound port write
ref net.minecraft.world.entity.ai.behavior.CrossbowAttack
  attackDelay:I => bound port write
ref net.minecraft.world.entity.ai.behavior.FollowTemptation
ref net.minecraft.world.entity.ai.behavior.GiveGiftToHero
  giftGivenDuringThisRun:Z => bound port write
  timeSinceStart:J => bound port write
  timeUntilNextGift:I => bound port write
ref net.minecraft.world.entity.ai.behavior.GoAndGiveItemsToTarget
  speedModifier:F => bound port
ref net.minecraft.world.entity.ai.behavior.GoToPotentialJobSite
  speedModifier:F => bound port
ref net.minecraft.world.entity.ai.behavior.HarvestFarmland
  nextOkStartTime:J => bound port write
  timeWorkedSoFar:I => bound port write
ref net.minecraft.world.entity.ai.behavior.JumpOnBed
  remainingCooldownUntilNextJump:I => bound port write
  remainingJumps:I => bound port write
  remainingTimeToReachBed:I => bound port write
  speedModifier:F => bound port
ref net.minecraft.world.entity.ai.behavior.LongJumpMidJump
ref net.minecraft.world.entity.ai.behavior.LongJumpToPreferredBlock
  currentlyWantingPreferredOnes:Z => bound port write
  preferredBlocksChance:F => bound port
ref net.minecraft.world.entity.ai.behavior.LongJumpToRandomPos
  findJumpTries:I => bound port write
  maxLongJumpHeight:I => bound port
  maxLongJumpWidth:I => bound port
  prepareJumpStart:J => bound port write
ref net.minecraft.world.entity.ai.behavior.LookAndFollowTradingPlayerSink
  speedModifier:F => bound port
ref net.minecraft.world.entity.ai.behavior.LookAtTargetSink
ref net.minecraft.world.entity.ai.behavior.MoveToTargetSink
  remainingCooldown:I => bound port write
  speedModifier:F => bound port write
ref net.minecraft.world.entity.animal.axolotl.PlayDead
ref net.minecraft.world.entity.ai.behavior.PrepareRamNearestTarget
  maxRamDistance:I => bound port
  minRamDistance:I => bound port
  ramPrepareTime:I => bound port
  walkSpeed:F => bound port
ref net.minecraft.world.entity.ai.behavior.RamTarget
  speed:F => bound port
ref net.minecraft.world.entity.ai.behavior.RandomLookAround
  maxYaw:F => bound port
  minPitch:F => bound port
  pitchRange:F => bound port
ref net.minecraft.world.entity.ai.behavior.RunOne
ref net.minecraft.world.entity.animal.frog.ShootTongue
  calculatePathCounter:I => bound port write
  eatAnimationTimer:I => bound port write
ref net.minecraft.world.entity.ai.behavior.ShowTradesToPlayer
  cycleCounter:I => bound port write
  displayIndex:I => bound port write
  lookTime:I => bound port write
ref net.minecraft.world.entity.ai.behavior.SleepInBed
  nextOkStartTime:J => bound port write
ref net.minecraft.world.entity.ai.behavior.Swim
  chance:F => bound port
ref net.minecraft.world.entity.ai.behavior.TradeWithVillager
ref net.minecraft.world.entity.ai.behavior.UseBonemeal
  lastBonemealingSession:J => bound port write
  nextWorkCycleTime:J => bound port write
  timeWorkedSoFar:I => bound port write
ref net.minecraft.world.entity.ai.behavior.VillagerMakeLove
  birthTimestamp:J => bound port write
ref net.minecraft.world.entity.ai.behavior.VillagerPanicTrigger
ref net.minecraft.world.entity.ai.behavior.WorkAtPoi
  lastCheck:J => bound port write
ref net.minecraft.world.entity.ai.behavior.GateBehavior$OrderPolicy
ref net.minecraft.world.entity.ai.behavior.GateBehavior$RunningPolicy
