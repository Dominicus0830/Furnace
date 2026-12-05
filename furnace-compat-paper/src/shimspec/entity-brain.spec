# 몹 두뇌(2026-12-05): 월드에 있는 몹의 LivingEntity.brain·getBrain 은 서버 두뇌에 잇는 손 하위 클래스(NmsLinkedBrain) — 기억·활동은 서버 값,
# 플러그인이 넣은 행동(BehaviorControl)은 서버 두뇌가 바닐라 순서로 돌린다(ForeignBehavior). 두뇌 없는 엔티티(서버 Mob 아님)와 플레이어는 바닐라 빈 두뇌(껍데기 Brain 그대로).
# 하위 클래스가 껍데기의 진짜 생성자를 부르고 같은 서술자로 덮어쓰므로 덮는 멤버를 전부 적는다.
ref net.minecraft.world.entity.ai.Brain
  <init>
  hasMemoryValue
  checkMemory
  getMemory
  getMemoryInternal
  setMemory(Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;Ljava/lang/Object;)V
  setMemory(Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;Ljava/util/Optional;)V
  setMemoryWithExpiry
  eraseMemory
  getTimeUntilExpiry
  isMemoryValue
  getMemories
  clearMemories
  isActive
  getActiveActivities
  getActiveNonCoreActivity
  setActiveActivityIfPossible
  setActiveActivityToFirstValid
  useDefaultActivity
  setDefaultActivity
  setCoreActivities
  updateActivityFromSchedule
  getSchedule
  setSchedule
  addActivity(Lnet/minecraft/world/entity/schedule/Activity;ILcom/google/common/collect/ImmutableList;)V
  addActivity(Lnet/minecraft/world/entity/schedule/Activity;Lcom/google/common/collect/ImmutableList;)V
  addActivityAndRemoveMemoriesWhenStopped
  addActivityAndRemoveMemoryWhenStopped
  addActivityWithConditions
  tick
  stopAll
  getRunningBehaviors
  removeAllBehaviors
  copyWithoutBehaviors
  serializeStart
  codec(Ljava/util/Collection;Ljava/util/Collection;)Lcom/mojang/serialization/Codec;
ref net.minecraft.world.entity.ai.Brain$MemoryValue
ref net.minecraft.world.entity.ai.memory.MemoryModuleType
ref net.minecraft.world.entity.ai.memory.MemoryStatus
  REGISTERED
  VALUE_PRESENT
  VALUE_ABSENT
ref net.minecraft.world.entity.ai.sensing.SensorType
ref net.minecraft.world.entity.ai.sensing.Sensor
  isEntityTargetable
  isEntityAttackable
  isEntityAttackableIgnoringLineOfSight
ref net.minecraft.world.entity.ai.behavior.BehaviorControl
  getStatus
  tryStart
  tickOrStop
  doStop
  debugString
ref net.minecraft.world.entity.ai.behavior.Behavior$Status
  STOPPED
  RUNNING
ref net.minecraft.world.entity.schedule.Activity
  getName
ref net.minecraft.world.entity.schedule.Schedule
  <init>
  getActivityAt
ref net.minecraft.world.entity.schedule.ScheduleBuilder
  <init>
  changeActivityAt
  build
# 기억 값 모양(서버 값 ↔ NMS 값)
ref net.minecraft.world.entity.ai.behavior.PositionTracker
  currentBlockPosition
  currentPosition
ref net.minecraft.world.entity.ai.behavior.EntityTracker
  <init>
  getEntity
ref net.minecraft.world.entity.ai.behavior.BlockPosTracker
  <init>(Lnet/minecraft/core/BlockPos;)V
  <init>(Lnet/minecraft/world/phys/Vec3;)V
ref net.minecraft.world.entity.ai.memory.WalkTarget
  <init>(Lnet/minecraft/world/entity/ai/behavior/PositionTracker;FI)V
  getTarget
  getSpeedModifier
  getCloseEnoughDist
