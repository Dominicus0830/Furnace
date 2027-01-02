# 서버 엔티티 클래스의 같은 이름 원시형 필드로 잇는 필드 리다이렉트(=> server, 2026-12-05 몸통 복사 잇기).
# 고른 기준: Paper 최상위 엔티티 클래스의 원시형 인스턴스 필드 가운데 서버 org.domi.furnace.server.entity 의 같은 이름 클래스(서버 Entity 하위)가
# 같은 이름·같은 형식으로 선언한 것. 값은 서버 엔티티의 그 필드(주인 스레드, 월드 밖은 재생 상태), 쓰기는 바닐라 대입처럼 값만. final 은 읽기 전용.
# 다른 명세 파일에 class 줄이 있는 클래스는 그 블록에 적는다(같은 클래스 두 번 금지).
class net.minecraft.world.entity.AgeableMob  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  age:I => server read=owner write
  forcedAge:I => server read=owner write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  forcedAgeTimer:I => server read=owner write
  ageLocked => org.domi.furnace.compat.nms.NmsEntityFields.ageableMobAgeLocked read=owner write
class net.minecraft.world.entity.projectile.Projectile  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  hasBeenShot:Z => server read=owner write
  leftOwner:Z => server read=owner write
  hitCancelled:Z => server read=owner write
  ownerUUID:Ljava/util/UUID; => server read=owner
  cachedOwner => org.domi.furnace.compat.nms.NmsEntityFields.cachedOwner read=owner write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  lastDeflectedBy => org.domi.furnace.compat.nms.NmsEntityServerFields.projectileLastDeflectedBy read=owner write
class net.minecraft.world.entity.projectile.AbstractHurtingProjectile  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  accelerationPower:D => server read=owner write
  isIncendiary => org.domi.furnace.compat.nms.NmsEntityFields.abstractHurtingProjectileIsIncendiary read=owner write
  bukkitYield => org.domi.furnace.compat.nms.NmsEntityFields.abstractHurtingProjectileBukkitYield read=owner write
class net.minecraft.world.entity.monster.SpellcasterIllager  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  spellCastingTickCount:I => server read=owner write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 열거형 — 서버 상수 이름으로 오감, 12-06)
  currentSpell:Lnet/minecraft/world/entity/monster/SpellcasterIllager$IllagerSpell; => server read=owner write
class net.minecraft.world.entity.projectile.AbstractArrow  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  piercingIgnoreEntityIds => org.domi.furnace.compat.nms.NmsMobValueFields.piercingIgnoreEntityIds read=owner write
  piercedAndKilledEntities => org.domi.furnace.compat.nms.NmsMobValueFields.piercedAndKilledEntities read=owner write
  soundEvent => org.domi.furnace.compat.nms.NmsEntityCommonFields.soundEvent read=owner write
  shakeTime:I => server read=owner write
  lastState => org.domi.furnace.compat.nms.NmsEntityFields.abstractArrowLastState read=owner write
  inGroundTime:I => server read=owner write
  pickupItemStack => org.domi.furnace.compat.nms.NmsEntityFields.pickupItemStack read=owner write
  firedFromWeapon => org.domi.furnace.compat.nms.NmsEntityFields.firedFromWeapon read=owner write
  life:I => server read=owner write
  pickup => org.domi.furnace.compat.nms.NmsEntityFields.pickup read=owner write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  baseDamage:D => server read=owner write
class net.minecraft.world.entity.projectile.SpectralArrow  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  duration:I => server read=owner write
class net.minecraft.world.entity.npc.Villager  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  updateMerchantTimer:I => server read=owner write
  lastRestockGameTime:J => server read=owner write
  lastGossipDecayTime:J => server read=owner write
  gossips => org.domi.furnace.compat.nms.NmsEntityFields.gossips read=owner
  assignProfessionWhenSpawned:Z => server read=owner write
  foodLevel:I => server read=owner write
  lastGossipTime:J => server read=owner write
  numberOfRestocksToday:I => server read=owner write
  villagerXp:I => server read=owner write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  lastRestockCheckDayTime:J => server read=owner write
  chasing:Z => client
  lastTradedPlayer => org.domi.furnace.compat.nms.NmsEntityServerFields.villagerLastTradedPlayer read=owner write
  increaseProfessionLevelOnUpdate => org.domi.furnace.compat.nms.NmsEntityServerFields.villagerIncreaseProfessionLevelOnUpdate read=owner write
class net.minecraft.world.entity.vehicle.MinecartTNT  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  explosionSpeedFactor:F => server read=owner write
  explosionPowerBase:F => server read=owner write
  isIncendiary:Z => server read=owner write
  fuse:I => server read=owner write
# 화면에서만 도는 값(바닐라 서버도 늘 0)
class net.minecraft.world.entity.vehicle.Minecart  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  rotationOffset:F => client
  playerRotationOffset:F => client
class net.minecraft.world.entity.projectile.ThrownEnderpearl  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  ticketTimer:J => server read=owner write
class net.minecraft.world.entity.projectile.windcharge.WindCharge  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  noDeflectTicks:I => server read=owner write
class net.minecraft.world.entity.animal.AbstractSchoolingFish  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  schoolSize:I => server read=owner write
  leader => org.domi.furnace.compat.nms.NmsEntityServerFields.abstractSchoolingFishLeader read=owner write
class net.minecraft.world.entity.vehicle.MinecartFurnace  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  fuel:I => server read=owner write
  push => org.domi.furnace.compat.nms.NmsEntityFields.minecartFurnacePush read=owner write   # 서버는 x·z 두 수로 든다
class net.minecraft.world.entity.projectile.ThrownTrident  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  dealtDamage:Z => server read=owner write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  clientSideReturnTridentTickCount:I => server read=owner write
class net.minecraft.world.entity.projectile.LargeFireball  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  explosionPower:I => server read=owner write
class net.minecraft.world.entity.monster.hoglin.Hoglin  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  cannotBeHunted:Z => server read=owner write
  attackAnimationRemainingTicks:I => server read=owner write
  timeInOverworld:I => server read=owner write
class net.minecraft.world.entity.animal.frog.Tadpole  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  age:I => server read=owner write
  ageLocked => org.domi.furnace.compat.nms.NmsEntityFields.tadpoleAgeLocked read=owner write
class net.minecraft.world.entity.animal.allay.Allay  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  inventory => org.domi.furnace.compat.nms.NmsEntityCommonFields.inventory read=owner
  duplicationCooldown:J => server read=owner write
  # 진동 자료(서버 값에 묶인 보기)·사용자·듣개(12-22, NmsEntityVibrations)
  vibrationData => org.domi.furnace.compat.nms.NmsEntityVibrations.data read=any write
  vibrationUser => org.domi.furnace.compat.nms.NmsEntityVibrations.allayUser read=any
  dynamicVibrationListener => org.domi.furnace.compat.nms.NmsEntityVibrations.listener read=any
  dynamicJukeboxListener => org.domi.furnace.compat.nms.NmsEntityVibrations.jukeboxListener read=any
  forceDancing => org.domi.furnace.compat.nms.NmsEntityFields.allayForceDancing read=owner write
  holdingItemAnimationTicks:F => client
  holdingItemAnimationTicks0:F => client
  dancingAnimationTicks:F => client
  spinningAnimationTicks:F => client
  spinningAnimationTicks0:F => client
  jukeboxPos => org.domi.furnace.compat.nms.NmsEntityServerFields.allayJukeboxPos read=owner write
class net.minecraft.world.entity.animal.Bee  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  beePollinateGoal => org.domi.furnace.compat.nms.NmsMobGoalFields.beePollinateGoal read=owner write
  goToHiveGoal => org.domi.furnace.compat.nms.NmsMobGoalFields.beeGoToHiveGoal read=owner write
  goToKnownFlowerGoal => org.domi.furnace.compat.nms.NmsMobGoalFields.beeGoToKnownFlowerGoal read=owner write
  setRolling(Z)V -> @hand write
  hivePos => org.domi.furnace.compat.nms.NmsEntityFields.hivePos read=owner write
  savedFlowerPos => org.domi.furnace.compat.nms.NmsEntityFields.savedFlowerPos read=owner write
  rollAmount:F => server read=owner write
  timeSinceSting:I => server read=owner write
  numCropsGrownSincePollination:I => server read=owner write
  remainingCooldownBeforeLocatingNewFlower:I => server read=owner write
  remainingCooldownBeforeLocatingNewHive:I => server read=owner write
  rollAmountO:F => server read=owner write
  stayOutOfHiveCountdown:I => server read=owner write
  ticksWithoutNectarSinceExitingHive:I => server read=owner write
  underWaterTicks:I => server read=owner write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  persistentAngerTarget:Ljava/util/UUID; => server read=owner write
class net.minecraft.world.entity.vehicle.AbstractBoat  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  dropItem:Ljava/util/function/Supplier; => org.domi.furnace.compat.nms.NmsEntityFields.boatDropItem read=owner
  landFriction:F => server=Boat read=owner write
  deltaRotation:F => server=Boat read=owner write
  invFriction:F => server=Boat read=owner write
  lastYd:D => server=Boat read=owner write
  outOfControlTicks:F => server=Boat read=owner write
  waterLevel:D => server=Boat read=owner write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  bubbleColumnDirectionIsDown:Z => server=Boat read=owner write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 열거형 — 서버 상수 이름으로 오감, 12-06)
  leashData:Lnet/minecraft/world/entity/Leashable$LeashData; => org.domi.furnace.compat.nms.NmsLeashes.data read=owner write
  oldStatus:Lnet/minecraft/world/entity/vehicle/AbstractBoat$Status; => server=Boat read=owner write
  status:Lnet/minecraft/world/entity/vehicle/AbstractBoat$Status; => server=Boat read=owner write
  lerpSteps:I => client
  lerpX:D => client
  lerpY:D => client
  lerpZ:D => client
  lerpYRot:D => client
  lerpXRot:D => client
  inputLeft:Z => client
  inputRight:Z => client
  inputUp:Z => client
  inputDown:Z => client
  # 노 돌아간 각도(서버 배열 그대로 — 바닐라 final, 2026-12-22)
  paddlePositions => org.domi.furnace.compat.nms.NmsEntityFields.boatPaddlePositions read=owner
  bubbleMultiplier:F => client
  bubbleAngle:F => client
  bubbleAngleO:F => client
  isAboveBubbleColumn => org.domi.furnace.compat.nms.NmsEntityServerFields.boatIsAboveBubbleColumn read=owner write
class net.minecraft.world.entity.projectile.EvokerFangs  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  warmupDelayTicks:I => server read=owner write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  ownerUUID:Ljava/util/UUID; => server read=owner write
  sentSpikeEvent:Z => server read=owner write
  clientSideAttackStarted:Z => client
  owner => org.domi.furnace.compat.nms.NmsEntityServerFields.evokerFangsOwner read=owner write
  lifeTicks => org.domi.furnace.compat.nms.NmsEntityServerFields.evokerFangsLifeTicks read=owner write
class net.minecraft.world.entity.monster.Zoglin  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  attackAnimationRemainingTicks:I => server read=owner write
class net.minecraft.world.entity.monster.piglin.Piglin  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  cannotHunt:Z => server read=owner write
  # 가방·물물교환 화폐·좋아하는 아이템(12-22): 서버 피글린의 칸·집합에 묶인 보기
  inventory => org.domi.furnace.compat.nms.NmsEntityFields.inventory read=owner
  allowedBarterItems => org.domi.furnace.compat.nms.NmsEntityFields.piglinAllowedBarterItems read=owner write
  interestItems => org.domi.furnace.compat.nms.NmsEntityFields.piglinInterestItems read=owner write
class net.minecraft.world.entity.monster.creaking.Creaking  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  attackAnimationRemainingTicks:I => server read=owner write
  attackAnimationState => client = new net.minecraft.world.entity.AnimationState()
  invulnerabilityAnimationState => client = new net.minecraft.world.entity.AnimationState()
  deathAnimationState => client = new net.minecraft.world.entity.AnimationState()
  invulnerabilityAnimationRemainingTicks:I => server read=owner write
  playerStuckCounter:I => server read=owner write
  eyesGlowing:Z => client
  nextFlickerTime:I => client
class net.minecraft.world.entity.monster.Ravager  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  stunnedTick:I => server read=owner write
  attackTick:I => server read=owner write
class net.minecraft.world.entity.animal.horse.SkeletonHorse  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  isTrap:Z => server read=owner write
  trapTime:I => server read=owner write
  skeletonTrapGoal => org.domi.furnace.compat.nms.NmsEntityServerFields.skeletonHorseSkeletonTrapGoal read=owner
class net.minecraft.world.entity.animal.horse.AbstractHorse  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  # 말의 칸(서버 말의 칸에 묶인 NmsEntityContainer, 2026-12-17)
  inventory => org.domi.furnace.compat.nms.NmsEntityFields.inventory read=owner write
  sprintCounter:I => server read=owner write
  tailCounter:I => server read=owner write
  standAnim:F => server read=owner write
  allowStandSliding:Z => server read=owner write
  canGallop:Z => server read=owner write
  gallopSoundCounter:I => server read=owner write
  mouthCounter:I => server read=owner write
  standAnimO:F => server read=owner write
  standCounter:I => server read=owner write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  eatingCounter:I => server read=owner write
  temper:I => server read=owner write
  maxDomestication => org.domi.furnace.compat.nms.NmsEntityFields.abstractHorseMaxDomestication read=owner write
  # 말(2026-12-22): 주인·먹기/입 동작 정도는 서버 값, 뛰기 예약·뛰는 중은 바닐라 서버가 쓰지 않는 클라이언트 쪽 값
  owner => org.domi.furnace.compat.nms.NmsEntityFields.abstractHorseOwner read=owner write
  eatAnim:F => server read=owner write
  eatAnimO:F => server read=owner write
  mouthAnim:F => server read=owner write
  mouthAnimO:F => server read=owner write
  playerJumpPendingScale:F => client
  isJumping:Z => client
  bodyArmorAccess => org.domi.furnace.compat.nms.NmsEntityFields.abstractHorseBodyArmorAccess read=any
class net.minecraft.world.entity.animal.wolf.Wolf  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  interestedAngle:F => server read=owner write
  interestedAngleO:F => server read=owner write
  shakeAnim:F => server read=owner write
  isShaking:Z => server read=owner write
  isWet:Z => server read=owner write
  shakeAnimO:F => server read=owner write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  persistentAngerTarget:Ljava/util/UUID; => server read=owner write
class net.minecraft.world.entity.animal.Turtle  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  layEggCounter:I => server read=owner write
class net.minecraft.world.entity.animal.Rabbit  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  jumpTicks:I => server read=owner write
  jumpDelayTicks:I => server read=owner write
  jumpDuration:I => server read=owner write
  moreCarrotTicks:I => server read=owner write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  wasOnGround:Z => server read=owner write
class net.minecraft.world.entity.animal.Pufferfish  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  inflateCounter:I => server read=owner write
  deflateTimer => org.domi.furnace.compat.nms.NmsEntityFields.pufferfishDeflateTimer read=owner write
class net.minecraft.world.entity.animal.Panda  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  lookAtPlayerGoal => org.domi.furnace.compat.nms.NmsMobGoalFields.pandaLookAtPlayerGoal read=owner write
  rollDelta => org.domi.furnace.compat.nms.NmsMobValueFields.rollDelta read=owner write
  onBackAmountO:F => server read=owner write
  rollAmountO:F => server read=owner write
  rollCounter:I => server read=owner write
  didBite:Z => server read=owner write
  gotBamboo:Z => server read=owner write
  onBackAmount:F => server read=owner write
  rollAmount:F => server read=owner write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  sitAmountO:F => server read=owner write
  sitAmount => org.domi.furnace.compat.nms.NmsEntityServerFields.pandaSitAmount read=owner write
class net.minecraft.world.entity.OminousItemSpawner  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  spawnItemAfterTicks:J => server read=owner write
class net.minecraft.world.entity.ExperienceOrb  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  age:I => server read=owner write
  count:I => server read=owner write
  health:I => server read=owner write
  value => org.domi.furnace.compat.nms.NmsEntityFields.experienceOrbValue read=owner write
  sourceEntityId => org.domi.furnace.compat.nms.NmsEntityFields.sourceEntityId read=owner write
  triggerEntityId => org.domi.furnace.compat.nms.NmsEntityFields.experienceOrbTriggerEntityId read=owner write
  spawnReason => org.domi.furnace.compat.nms.NmsEntityFields.experienceOrbSpawnReason read=owner write
  followingPlayer => org.domi.furnace.compat.nms.NmsEntityServerFields.experienceOrbFollowingPlayer read=owner write
class net.minecraft.world.entity.projectile.EyeOfEnder  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  tz:D => server read=owner write
  tx:D => server read=owner write
  life => org.domi.furnace.compat.nms.NmsEntityServerFields.eyeOfEnderLife read=owner write
  surviveAfterDeath => org.domi.furnace.compat.nms.NmsEntityServerFields.eyeOfEnderSurviveAfterDeath read=owner write
  ty:D => server read=owner write
class net.minecraft.world.entity.monster.ZombifiedPiglin  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  playFirstAngerSoundIn:I => server read=owner write
  remainingPersistentAngerTime:I => server read=owner write
  ticksUntilNextAlert:I => server read=owner write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  persistentAngerTarget:Ljava/util/UUID; => server read=owner write
  pathfinderGoalHurtByTarget => org.domi.furnace.compat.nms.NmsEntityServerFields.zombifiedPiglinPathfinderGoalHurtByTarget read=owner write
class net.minecraft.world.entity.monster.Vindicator  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  isJohnny:Z => server read=owner write
class net.minecraft.world.entity.monster.Ghast  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  explosionPower:I => server read=owner write
class net.minecraft.world.entity.monster.Endermite  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  life:I => server read=owner write
class net.minecraft.world.entity.monster.Drowned  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  searchingForLand:Z => server read=owner write
  waterNavigation => org.domi.furnace.compat.nms.NmsEntityFields.drownedWaterNavigation read=any
  groundNavigation => org.domi.furnace.compat.nms.NmsEntityFields.drownedGroundNavigation read=any
class net.minecraft.world.entity.monster.Creeper  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  entityIgniter => org.domi.furnace.compat.nms.NmsMobValueFields.entityIgniter read=owner write
  oldSwell:I => server read=owner write
  explosionRadius:I => server read=owner write
  maxSwell:I => server read=owner write
  swell:I => server read=owner write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  droppedSkulls:I => server read=owner write
class net.minecraft.world.entity.animal.PolarBear  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  remainingPersistentAngerTime:I => server read=owner write
  warningSoundTicks:I => server read=owner write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  persistentAngerTarget:Ljava/util/UUID; => server read=owner write
  clientSideStandAnimation:F => client
  clientSideStandAnimationO:F => client
class net.minecraft.world.entity.animal.horse.TraderLlama  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  despawnDelay:I => server read=owner write
class net.minecraft.world.entity.animal.armadillo.Armadillo  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  inStateTicks:J => server read=owner write
  scuteTime:I => server read=owner write
  rollOutAnimationState => client = new net.minecraft.world.entity.AnimationState()
  rollUpAnimationState => client = new net.minecraft.world.entity.AnimationState()
  peekAnimationState => client = new net.minecraft.world.entity.AnimationState()
  peekReceivedClient:Z => client
class net.minecraft.world.entity.animal.Chicken  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  flap => org.domi.furnace.compat.nms.NmsEntityServerFields.chickenFlap read=owner write
  oFlap:F => server read=owner write
  flapSpeed => org.domi.furnace.compat.nms.NmsEntityServerFields.chickenFlapSpeed read=owner write
  oFlapSpeed:F => server read=owner write
  flapping => org.domi.furnace.compat.nms.NmsEntityServerFields.chickenFlapping read=owner write
  nextFlap:F => server read=owner write
  eggTime:I => server read=owner write
class net.minecraft.world.entity.vehicle.MinecartHopper  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  enabled:Z => server read=owner write
class net.minecraft.world.entity.projectile.ShulkerBullet  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  flightSteps:I => server read=owner write
  finalTarget => org.domi.furnace.compat.nms.NmsEntityServerFields.shulkerBulletFinalTarget read=owner write
  targetDeltaX => org.domi.furnace.compat.nms.NmsEntityServerFields.shulkerBulletTargetDeltaX read=owner write
  targetDeltaY => org.domi.furnace.compat.nms.NmsEntityServerFields.shulkerBulletTargetDeltaY read=owner write
  targetDeltaZ => org.domi.furnace.compat.nms.NmsEntityServerFields.shulkerBulletTargetDeltaZ read=owner write
  currentMoveDirection => org.domi.furnace.compat.nms.NmsEntityServerFields.shulkerBulletCurrentMoveDirection read=owner write
class net.minecraft.world.entity.boss.wither.WitherBoss  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  destroyBlocksTick:I => server read=owner write
  canPortal => org.domi.furnace.compat.nms.NmsEntityFields.witherBossCanPortal read=owner write
  bossEvent:Lnet/minecraft/server/level/ServerBossEvent; => org.domi.furnace.compat.nms.NmsLiveBossEvent.wither read=owner
  xRotHeads:[F => org.domi.furnace.compat.nms.NmsEntityFields.witherBossXRotHeads read=owner   # 서버 배열 그 자체
  yRotHeads:[F => org.domi.furnace.compat.nms.NmsEntityFields.witherBossYRotHeads read=owner   # 서버 배열 그 자체
  xRotOHeads:[F => org.domi.furnace.compat.nms.NmsEntityFields.witherBossXRotOHeads read=owner   # 서버 배열 그 자체
  yRotOHeads:[F => org.domi.furnace.compat.nms.NmsEntityFields.witherBossYRotOHeads read=owner   # 서버 배열 그 자체
class net.minecraft.world.entity.boss.enderdragon.EndCrystal  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  time:I => server read=owner write
  generatedByDragonFight:Z => org.domi.furnace.compat.nms.NmsEntityServerFields.endCrystalGeneratedByDragonFight read=owner write
class net.minecraft.world.entity.animal.TropicalFish  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  isSchool:Z => server read=owner write
class net.minecraft.world.entity.animal.Squid  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  xBodyRot:F => server read=owner write
  xBodyRotO:F => server read=owner write
  tentacleMovement:F => server read=owner write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  rotateSpeed:F => server read=owner write
  speed:F => server read=owner write
  tentacleSpeed:F => server read=owner write
  movementVector => org.domi.furnace.compat.nms.NmsEntityFields.squidMovementVector read=owner write   # 서버는 tx·ty·tz
class net.minecraft.world.entity.LightningBolt  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  hitEntities => org.domi.furnace.compat.nms.NmsMobValueFields.hitEntities read=owner
  isEffect => org.domi.furnace.compat.nms.NmsMobValueFields.isEffect read=owner write
  visualOnly:Z => server read=owner write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  blocksSetOnFire:I => server read=owner write
  flashes:I => server read=owner write
  life:I => server read=owner write
  seed:J => server read=owner write
  cause => org.domi.furnace.compat.nms.NmsEntityServerFields.lightningBoltCause read=owner write
class net.minecraft.world.entity.monster.Blaze  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  nextHeightOffsetChangeTick:I => server read=owner write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  allowedHeightOffset:F => server read=owner write
class net.minecraft.world.entity.animal.Animal  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  loveCause:Ljava/util/UUID; => server read=owner write
  breedItem => org.domi.furnace.compat.nms.NmsEntityFields.breedItem read=owner write
  # 번식(서버 동물의 번식 그대로 — 새끼·EntityBreedEvent·쿨다운·경험치, 2026-12-19)
  spawnChildFromBreeding(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/animal/Animal;)V -> @hand write
  finalizeSpawnChildFromBreeding(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/animal/Animal;Lnet/minecraft/world/entity/AgeableMob;)V -> @hand write
  finalizeSpawnChildFromBreeding(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/animal/Animal;Lnet/minecraft/world/entity/AgeableMob;I)V -> @hand write
class net.minecraft.world.entity.animal.horse.AbstractChestedHorse  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  babyDimensions => org.domi.furnace.compat.nms.NmsEntityFields.babyDimensions pure
class net.minecraft.world.entity.animal.horse.Llama  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  didSpit => org.domi.furnace.compat.nms.NmsEntityFields.llamaDidSpit read=owner write
  caravanHead => org.domi.furnace.compat.nms.NmsEntityServerFields.llamaCaravanHead read=owner write
  caravanTail => org.domi.furnace.compat.nms.NmsEntityServerFields.llamaCaravanTail read=owner write
class net.minecraft.world.entity.animal.IronGolem  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  # >>> 엔티티 데이터 칸 상수(tools/compat/entity-data-spec.py 가 만든다 — 손으로 고치지 않는다)
  DATA_FLAGS_ID = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.animal.IronGolem.class, "DATA_FLAGS_ID")
  # <<< 엔티티 데이터 칸 상수
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  persistentAngerTarget:Ljava/util/UUID; => server read=owner write
  remainingPersistentAngerTime:I => server read=owner write
  offerFlowerTick => org.domi.furnace.compat.nms.NmsEntityFields.ironGolemOfferFlowerTick read=owner write
  attackAnimationTick => org.domi.furnace.compat.nms.NmsEntityFields.ironGolemAttackAnimationTick read=owner write
class net.minecraft.world.entity.animal.MushroomCow  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  stewEffects => org.domi.furnace.compat.nms.NmsMobValueFields.stewEffects read=owner write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  lastLightningBoltUUID:Ljava/util/UUID; => server=Mooshroom read=owner write
class net.minecraft.world.entity.boss.enderdragon.EnderDragon  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  # >>> 엔티티 데이터 칸 상수(tools/compat/entity-data-spec.py 가 만든다 — 손으로 고치지 않는다)
  DATA_PHASE = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.boss.enderdragon.EnderDragon.class, "DATA_PHASE")
  # <<< 엔티티 데이터 칸 상수
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  getPhaseManager -> @hand read=owner
  # 부위 여덟(머리·목·몸통·꼬리 셋·날개 둘) — 서버 부위에 묶인 EnderDragonPart, 같은 배열 객체
  getSubEntities -> @hand read=owner
  subEntities:[Lnet/minecraft/world/entity/boss/EnderDragonPart; => org.domi.furnace.compat.nms.NmsEntityFields.enderDragonSubEntities read=owner
  head:Lnet/minecraft/world/entity/boss/EnderDragonPart; => org.domi.furnace.compat.nms.NmsEntityFields.enderDragonHead read=owner
  neck:Lnet/minecraft/world/entity/boss/EnderDragonPart; => org.domi.furnace.compat.nms.NmsEntityFields.enderDragonNeck read=owner
  body:Lnet/minecraft/world/entity/boss/EnderDragonPart; => org.domi.furnace.compat.nms.NmsEntityFields.enderDragonBody read=owner
  tail1:Lnet/minecraft/world/entity/boss/EnderDragonPart; => org.domi.furnace.compat.nms.NmsEntityFields.enderDragonTail1 read=owner
  tail2:Lnet/minecraft/world/entity/boss/EnderDragonPart; => org.domi.furnace.compat.nms.NmsEntityFields.enderDragonTail2 read=owner
  tail3:Lnet/minecraft/world/entity/boss/EnderDragonPart; => org.domi.furnace.compat.nms.NmsEntityFields.enderDragonTail3 read=owner
  wing1:Lnet/minecraft/world/entity/boss/EnderDragonPart; => org.domi.furnace.compat.nms.NmsEntityFields.enderDragonWing1 read=owner
  wing2:Lnet/minecraft/world/entity/boss/EnderDragonPart; => org.domi.furnace.compat.nms.NmsEntityFields.enderDragonWing2 read=owner
  flightHistory => org.domi.furnace.compat.nms.NmsDragonFlight.of read=owner   # 서버 비행 기록의 보기
  dragonFight:Lnet/minecraft/world/level/dimension/end/EndDragonFight; => org.domi.furnace.compat.nms.NmsDragonFight.ofDragon read=owner write
  # 길 노드와 벽: 서버 드래곤의 같은 메서드
  findClosestNode()I -> @hand write
  findClosestNode(DDD)I -> @hand write
  findPath -> @hand write
  checkWalls -> @hand write
  dragonDeathTime:I => server read=owner write
  flapTime:F => server read=owner write
  inWall:Z => server read=owner write
  oFlapTime:F => server read=owner write
  yRotA => org.domi.furnace.compat.nms.NmsEntityFields.enderDragonYRotA read=owner write
  sittingDamageReceived => org.domi.furnace.compat.nms.NmsEntityFields.enderDragonSittingDamageReceived read=owner write
  fightOrigin => org.domi.furnace.compat.nms.NmsEntityServerFields.enderDragonFightOrigin read=owner write
  podium => org.domi.furnace.compat.nms.NmsEntityServerFields.enderDragonPodium read=owner write
  nearestCrystal => org.domi.furnace.compat.nms.NmsEntityServerFields.enderDragonNearestCrystal read=owner write
# 드래곤 단계 표(EnderDragonPhase 손 몸통)가 단계 클래스를 이름으로 든다 — 단계 객체의 몸통은 전체 껍데기에서
ref net.minecraft.world.entity.boss.enderdragon.phases.DragonPhaseInstance
  getPhase
  isSitting
  doServerTick
  getFlySpeed
  getTurnSpeed
  getFlyTargetLocation
  onHurt
ref net.minecraft.world.entity.boss.enderdragon.phases.DragonHoldingPatternPhase
  <init>(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;)V
ref net.minecraft.world.entity.boss.enderdragon.phases.DragonStrafePlayerPhase
  <init>(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;)V
  setTarget
ref net.minecraft.world.entity.boss.enderdragon.phases.DragonLandingApproachPhase
  <init>(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;)V
ref net.minecraft.world.entity.boss.enderdragon.phases.DragonLandingPhase
  <init>(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;)V
ref net.minecraft.world.entity.boss.enderdragon.phases.DragonTakeoffPhase
  <init>(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;)V
ref net.minecraft.world.entity.boss.enderdragon.phases.DragonSittingFlamingPhase
  <init>(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;)V
  resetFlameCount
ref net.minecraft.world.entity.boss.enderdragon.phases.DragonSittingScanningPhase
  <init>(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;)V
ref net.minecraft.world.entity.boss.enderdragon.phases.DragonSittingAttackingPhase
  <init>(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;)V
ref net.minecraft.world.entity.boss.enderdragon.phases.DragonChargePlayerPhase
  <init>(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;)V
  setTarget
ref net.minecraft.world.entity.boss.enderdragon.phases.DragonDeathPhase
  <init>(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;)V
ref net.minecraft.world.entity.boss.enderdragon.phases.DragonHoverPhase
  <init>(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;)V
# 단계 관리자(EnderDragon.getPhaseManager 가 돌려준다 — 서버 단계에 묶인 손 몸통, 단계 객체는 NmsLinkedPhase)
class net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhaseManager
ref net.minecraft.world.entity.boss.enderdragon.phases.AbstractDragonPhaseInstance
  <init>(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;)V
  doServerTick
  begin
  end
  getFlySpeed
  getTurnSpeed
  getFlyTargetLocation
  onHurt
ref net.minecraft.world.entity.boss.enderdragon.phases.AbstractDragonSittingPhase
  <init>(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;)V
class net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase
class net.minecraft.world.entity.item.FallingBlockEntity  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  # >>> 엔티티 데이터 칸 상수(tools/compat/entity-data-spec.py 가 만든다 — 손으로 고치지 않는다)
  DATA_START_POS = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.item.FallingBlockEntity.class, "DATA_START_POS")
  # <<< 엔티티 데이터 칸 상수
  teleport -> org.domi.furnace.compat.nms.NmsEntityOps.teleport write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  cancelDrop:Z => server read=owner write
  dropItem:Z => server read=owner write
  fallDamageMax:I => server read=owner write
  fallDamagePerDistance:F => server read=owner write
  hurtEntities:Z => server read=owner write
  forceTickAfterTeleportToDuplicate => org.domi.furnace.compat.nms.NmsEntityFields.fallingBlockEntityForceTickAfterTeleportToDuplicate read=owner write
  blockState => org.domi.furnace.compat.nms.NmsEntityFields.fallingBlockEntityBlockState read=owner write
class net.minecraft.world.entity.monster.EnderMan  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  lastStareSound:I => server=Enderman read=owner write
  persistentAngerTarget:Ljava/util/UUID; => server=Enderman read=owner write
  remainingPersistentAngerTime:I => server=Enderman read=owner write
  targetChangeTime:I => server=Enderman read=owner write
class net.minecraft.world.entity.monster.Shulker  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  # >>> 엔티티 데이터 칸 상수(tools/compat/entity-data-spec.py 가 만든다 — 손으로 고치지 않는다)
  DATA_ATTACH_FACE_ID = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.monster.Shulker.class, "DATA_ATTACH_FACE_ID")
  DATA_COLOR_ID = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.monster.Shulker.class, "DATA_COLOR_ID")
  DATA_PEEK_ID = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.monster.Shulker.class, "DATA_PEEK_ID")
  # <<< 엔티티 데이터 칸 상수
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  currentPeekAmount:F => server read=owner write
  currentPeekAmountO:F => server read=owner write
  clientOldAttachPosition => client
  clientSideTeleportInterpolation:I => client
class net.minecraft.world.entity.monster.Skeleton  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  # >>> 엔티티 데이터 칸 상수(tools/compat/entity-data-spec.py 가 만든다 — 손으로 고치지 않는다)
  DATA_STRAY_CONVERSION_ID = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.monster.Skeleton.class, "DATA_STRAY_CONVERSION_ID")
  # <<< 엔티티 데이터 칸 상수
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  inPowderSnowTime:I => server read=owner write
  conversionTime => org.domi.furnace.compat.nms.NmsEntityFields.skeletonConversionTime read=owner write
class net.minecraft.world.entity.monster.Slime  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  targetSquish:F => client
  setSize(IZ)V -> @hand write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  wasOnGround:Z => server read=owner write
  canWander:Z => server read=owner write
class net.minecraft.world.entity.monster.Vex  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  # >>> 엔티티 데이터 칸 상수(tools/compat/entity-data-spec.py 가 만든다 — 손으로 고치지 않는다)
  DATA_FLAGS_ID = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.monster.Vex.class, "DATA_FLAGS_ID")
  # <<< 엔티티 데이터 칸 상수
  restoreFrom -> org.domi.furnace.compat.nms.NmsEntityOps.restoreVex write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  hasLimitedLife:Z => server read=owner write
  limitedLifeTicks:I => server read=owner write
  boundOrigin => org.domi.furnace.compat.nms.NmsEntityServerFields.vexBoundOrigin read=owner write
class net.minecraft.world.entity.monster.Zombie  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  # >>> 엔티티 데이터 칸 상수(tools/compat/entity-data-spec.py 가 만든다 — 손으로 고치지 않는다)
  DATA_DROWNED_CONVERSION_ID = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.monster.Zombie.class, "DATA_DROWNED_CONVERSION_ID")
  # <<< 엔티티 데이터 칸 상수
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  inWaterTime:I => server read=owner write
  conversionTime:I => server read=owner write
  shouldBurnInDay:Z => server read=owner write
  SPEED_MODIFIER_BABY_ID = net.minecraft.resources.ResourceLocation.withDefaultNamespace("baby")
  # Paper 생성자가 만드는 값 그대로(서버 setBaby 도 0.5 배수 더하기)
  babyModifier:Lnet/minecraft/world/entity/ai/attributes/AttributeModifier; => client = new net.minecraft.world.entity.ai.attributes.AttributeModifier(SPEED_MODIFIER_BABY_ID, 0.5, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE)
  canBreakDoors => org.domi.furnace.compat.nms.NmsEntityServerFields.zombieCanBreakDoors read=owner write
  breakDoorGoal => org.domi.furnace.compat.nms.NmsEntityServerFields.zombieBreakDoorGoal read=owner
class net.minecraft.world.entity.monster.ZombieVillager  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  # >>> 엔티티 데이터 칸 상수(tools/compat/entity-data-spec.py 가 만든다 — 손으로 고치지 않는다)
  DATA_CONVERTING_ID = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.monster.ZombieVillager.class, "DATA_CONVERTING_ID")
  # <<< 엔티티 데이터 칸 상수
  tradeOffers => org.domi.furnace.compat.nms.NmsMobValueFields.tradeOffers read=owner write
  gossips => org.domi.furnace.compat.nms.NmsMobValueFields.gossips read=owner write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  villagerXp:I => server read=owner write
  conversionStarter => org.domi.furnace.compat.nms.NmsEntityServerFields.zombieVillagerConversionStarter read=owner write
  villagerConversionTime => org.domi.furnace.compat.nms.NmsEntityServerFields.zombieVillagerVillagerConversionTime read=owner write
class net.minecraft.world.entity.projectile.FireworkRocketEntity  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  # >>> 엔티티 데이터 칸 상수(tools/compat/entity-data-spec.py 가 만든다 — 손으로 고치지 않는다)
  DATA_ATTACHED_TO_TARGET = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.projectile.FireworkRocketEntity.class, "DATA_ATTACHED_TO_TARGET")
  DATA_ID_FIREWORKS_ITEM = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.projectile.FireworkRocketEntity.class, "DATA_ID_FIREWORKS_ITEM")
  DATA_SHOT_AT_ANGLE = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.projectile.FireworkRocketEntity.class, "DATA_SHOT_AT_ANGLE")
  # <<< 엔티티 데이터 칸 상수
  spawningEntity => org.domi.furnace.compat.nms.NmsMobValueFields.spawningEntity read=owner write
  life => org.domi.furnace.compat.nms.NmsEntityFields.fireworkRocketEntityLife read=owner write
  attachedToEntity => org.domi.furnace.compat.nms.NmsEntityFields.fireworkRocketEntityAttachedToEntity read=owner write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  lifetime:I => server read=owner write
class net.minecraft.world.entity.projectile.FishingHook  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  # >>> 엔티티 데이터 칸 상수(tools/compat/entity-data-spec.py 가 만든다 — 손으로 고치지 않는다)
  DATA_HOOKED_ENTITY = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.projectile.FishingHook.class, "DATA_HOOKED_ENTITY")
  # <<< 엔티티 데이터 칸 상수
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  biting:Z => server read=owner write
  fishAngle:F => server read=owner write
  life:I => server read=owner write
  nibble:I => server read=owner write
  openWater:Z => server read=owner write
  outOfWaterTime:I => server read=owner write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 열거형 — 서버 상수 이름으로 오감, 12-06)
  currentState:Lnet/minecraft/world/entity/projectile/FishingHook$FishHookState; => server read=owner write
  applyLure => org.domi.furnace.compat.nms.NmsEntityFields.fishingHookApplyLure read=owner write
  luck:I => server read=owner write-final
  lureSpeed => org.domi.furnace.compat.nms.NmsEntityFields.fishingHookLureSpeed read=owner write-final
  syncronizedRandom => client = net.minecraft.util.RandomSource.create()
  maxLureAngle => org.domi.furnace.compat.nms.NmsEntityFields.fishingHookMaxLureAngle read=owner write
  maxLureTime => org.domi.furnace.compat.nms.NmsEntityFields.fishingHookMaxLureTime read=owner write
  maxWaitTime => org.domi.furnace.compat.nms.NmsEntityFields.fishingHookMaxWaitTime read=owner write
  minLureAngle => org.domi.furnace.compat.nms.NmsEntityFields.fishingHookMinLureAngle read=owner write
  minLureTime => org.domi.furnace.compat.nms.NmsEntityFields.fishingHookMinLureTime read=owner write
  minWaitTime => org.domi.furnace.compat.nms.NmsEntityFields.fishingHookMinWaitTime read=owner write
  rainInfluenced => org.domi.furnace.compat.nms.NmsEntityFields.fishingHookRainInfluenced read=owner write
  skyInfluenced => org.domi.furnace.compat.nms.NmsEntityFields.fishingHookSkyInfluenced read=owner write
  timeUntilHooked => org.domi.furnace.compat.nms.NmsEntityFields.fishingHookTimeUntilHooked read=owner write
  timeUntilLured => org.domi.furnace.compat.nms.NmsEntityFields.fishingHookTimeUntilLured read=owner write
  hookedIn => org.domi.furnace.compat.nms.NmsEntityFields.fishingHookHookedIn read=owner write
class net.minecraft.world.entity.PathfinderMob  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  movingTarget => org.domi.furnace.compat.nms.NmsEntityFields.movingTarget read=owner write
class net.minecraft.world.entity.monster.PatrollingMonster  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  patrolling => org.domi.furnace.compat.nms.NmsEntityFields.patrolling read=owner write   # 서버는 Raider 가 든다(PatrollingMonster 하위는 Raider 뿐)
  patrolLeader => org.domi.furnace.compat.nms.NmsEntityFields.patrolLeader read=owner write
  patrolTarget => org.domi.furnace.compat.nms.NmsEntityFields.patrolTarget read=owner write
class net.minecraft.world.entity.raid.Raider  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  # >>> 엔티티 데이터 칸 상수(tools/compat/entity-data-spec.py 가 만든다 — 손으로 고치지 않는다)
  IS_CELEBRATING = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.raid.Raider.class, "IS_CELEBRATING")
  # <<< 엔티티 데이터 칸 상수
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  canJoinRaid:Z => server read=owner write
  raid => org.domi.furnace.compat.nms.NmsEntityFields.raid read=owner write
  ticksOutsideRaid:I => server read=owner write
  wave:I => server read=owner write
ref net.minecraft.world.entity.vehicle.MinecartBehavior
ref net.minecraft.world.entity.vehicle.OldMinecartBehavior
  <init>
ref net.minecraft.world.entity.vehicle.NewMinecartBehavior
  <init>
ref net.minecraft.world.entity.vehicle.NewMinecartBehavior$MinecartStep
  <init>
  position()
  movement()
  yRot()
  xRot()
  weight()
class net.minecraft.world.entity.vehicle.AbstractMinecart  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  behavior:Lnet/minecraft/world/entity/vehicle/MinecartBehavior; => org.domi.furnace.compat.nms.NmsEntityFields.minecartBehavior pure
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  flipped:Z => server read=owner write
  onRails:Z => server read=owner write
  # 탈선·공중 감속 계수는 서버 수레 필드(이름 접근자 — 서버에 Paper setDerailedVelocityMod 같은 쓰기 메서드 짝이 없어 필드 짝 증명이 못 한다), 보간 목표 속도는 서버에 대응이 없어 껍데기 자기 칸(2026-12-21, 수레 생성자 몸통이 쓴다)
  derailedX => org.domi.furnace.compat.nms.NmsEntityFields.abstractMinecartDerailedX read=owner write
  derailedY => org.domi.furnace.compat.nms.NmsEntityFields.abstractMinecartDerailedY read=owner write
  derailedZ => org.domi.furnace.compat.nms.NmsEntityFields.abstractMinecartDerailedZ read=owner write
  flyingX => org.domi.furnace.compat.nms.NmsEntityFields.abstractMinecartFlyingX read=owner write
  flyingY => org.domi.furnace.compat.nms.NmsEntityFields.abstractMinecartFlyingY read=owner write
  flyingZ => org.domi.furnace.compat.nms.NmsEntityFields.abstractMinecartFlyingZ read=owner write
  maxSpeed:Ljava/lang/Double; => org.domi.furnace.compat.nms.NmsEntityFields.abstractMinecartMaxSpeed read=owner write
  frictionState:Lnet/kyori/adventure/util/TriState; => org.domi.furnace.compat.nms.NmsEntityFields.minecartFrictionState read=owner write
  slowWhenEmpty => org.domi.furnace.compat.nms.NmsEntityFields.abstractMinecartSlowWhenEmpty read=owner write
class net.minecraft.world.entity.vehicle.MinecartCommandBlock  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  # >>> 엔티티 데이터 칸 상수(tools/compat/entity-data-spec.py 가 만든다 — 손으로 고치지 않는다)
  DATA_ID_COMMAND_NAME = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.vehicle.MinecartCommandBlock.class, "DATA_ID_COMMAND_NAME")
  # <<< 엔티티 데이터 칸 상수
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  lastActivated:I => server read=owner write
  # 명령 블록 상태(getCommandBlock — 수레마다 같은 보기 NmsLinkedCartCommandBlock, 서버 수레의 BaseCommandBlock 에 묶임, 2026-12-21)
  commandBlock:Lnet/minecraft/world/level/BaseCommandBlock; => org.domi.furnace.compat.nms.NmsCommandBlocks.cart read=any

# 명령 블록 상태 틀(보기 NmsLinkedCommandBlock·NmsLinkedCartCommandBlock 의 상위 — Paper 몸통을 쓰고 필드 일곱 칸만 서버 명령 블록에 묶는다, 2026-12-21)
ref net.minecraft.world.level.BaseCommandBlock
  <init>()V
  command:Ljava/lang/String; => bound port write
  customName:Lnet/minecraft/network/chat/Component; => bound port write
  lastOutput:Lnet/minecraft/network/chat/Component; => bound port write
  successCount:I => bound port write
  trackOutput:Z => bound port write
  updateLastExecution:Z => bound port write
  lastExecution:J => bound port write
  acceptsFailure
  acceptsSuccess
  createCommandSourceStack
  getBukkitSender
  getCommand
  getCustomName
  getLastOutput
  getLevel
  getName
  getPosition
  getSuccessCount
  isTrackOutput
  isValid
  load
  onUpdated
  performCommand
  save
  sendSystemMessage
  setCommand
  setCustomName
  setLastOutput
  setSuccessCount
  setTrackOutput
  shouldInformAdmins
  usedBy

# 열거형 필드 => server 의 형식(컴파일용 틀 — 실행 때는 진짜 껍데기, 12-06)
ref net.minecraft.world.entity.player.Player$BedSleepingProblem
  NOT_POSSIBLE_HERE
  NOT_POSSIBLE_NOW
  TOO_FAR_AWAY
  OBSTRUCTED
  OTHER_PROBLEM
  NOT_SAFE
  getMessage
ref net.minecraft.world.entity.monster.SpellcasterIllager$IllagerSpell
ref net.minecraft.world.entity.projectile.FishingHook$FishHookState
ref net.minecraft.world.entity.projectile.AbstractArrow$Pickup
# 끈 정보(12-22): 필드는 그 엔티티의 서버 끈(NmsLeashes)에 묶인다. delayedLeashHolderId 는 클라이언트만 쓰는 값
class net.minecraft.world.entity.Leashable
ref net.minecraft.world.entity.Leashable$LeashData
  leashHolder:Lnet/minecraft/world/entity/Entity; => bound port write
  delayedLeashInfo:Lcom/mojang/datafixers/util/Either; => bound port write
ref net.minecraft.world.entity.vehicle.AbstractBoat$Status
class net.minecraft.world.entity.item.PrimedTnt  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  teleport -> org.domi.furnace.compat.nms.NmsEntityOps.teleport write
  owner => org.domi.furnace.compat.nms.NmsEntityFields.owner read=owner write
  usedPortal:Z => org.domi.furnace.compat.nms.NmsEntityFields.tntUsedPortal read=owner write

# 워든 분노 관리(Warden.angerManagement — 서버 워든 분노 표에 묶인 보기 NmsLinkedAnger, 2026-12-17)
class net.minecraft.world.entity.monster.warden.Warden  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  angerManagement => org.domi.furnace.compat.nms.NmsEntityFields.angerManagement read=owner write
  # 진동 자료·사용자·듣개와 자세 애니메이션(12-22)
  vibrationData => org.domi.furnace.compat.nms.NmsEntityVibrations.data read=any write
  vibrationUser => org.domi.furnace.compat.nms.NmsEntityVibrations.wardenUser read=any
  dynamicGameEventListener => org.domi.furnace.compat.nms.NmsEntityVibrations.listener read=any
  emergeAnimationState => org.domi.furnace.compat.nms.NmsEntityFields.wardenEmerge read=owner
  diggingAnimationState => org.domi.furnace.compat.nms.NmsEntityFields.wardenDigging read=owner
  roarAnimationState => org.domi.furnace.compat.nms.NmsEntityFields.wardenRoar read=owner
  sniffAnimationState => org.domi.furnace.compat.nms.NmsEntityFields.wardenSniff read=owner
  attackAnimationState => client = new net.minecraft.world.entity.AnimationState()
  sonicBoomAnimationState => client = new net.minecraft.world.entity.AnimationState()
  tendrilAnimation:I => client
  tendrilAnimationO:I => client
  heartAnimation:I => client
  heartAnimationO:I => client
# 플레이어마다 하나인 워든 경고 추적(2026-12-22): 플레이어가 준 보기는 서버 값에, 플러그인이 만든 것은 자기 필드로 돈다
ref net.minecraft.world.entity.monster.warden.WardenSpawnTracker
  <init>(III)V
  ticksSinceLastWarning:I => bound port write
  warningLevel:I => bound port write
  cooldownTicks:I => bound port write
ref net.minecraft.world.entity.monster.warden.AngerManagement
  <init>(Ljava/util/function/Predicate;Ljava/util/List;)V
  tick
  increaseAnger
  clearAnger
  getActiveAnger
  getActiveEntity
class net.minecraft.world.entity.monster.Evoker  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  wololoTarget => org.domi.furnace.compat.nms.NmsEntityFields.wololoTarget read=owner write
# 거래 상인의 거래 중인 플레이어(AbstractVillager.tradingPlayer — 서버 거래 창의 상대, 2026-12-17)
class net.minecraft.world.entity.npc.AbstractVillager  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  tradingPlayer => org.domi.furnace.compat.nms.NmsEntityFields.tradingPlayer read=owner write
  inventory => org.domi.furnace.compat.nms.NmsEntityFields.inventory read=owner
  offers => org.domi.furnace.compat.nms.NmsEntityFields.offers read=owner write
# 몹 칸 보기의 상위(껍데기 SimpleContainer 의 Paper 몸통을 쓰고 공개 메서드만 서버 칸에 묶는다)
ref net.minecraft.world.SimpleContainer
  <init>(I)V
  items:Lnet/minecraft/core/NonNullList; => bound port   # 접속한 플레이어의 엔더 상자(NmsPlayerEnderChest)는 서버 칸을 비춘 목록, 그 밖은 제 칸(2026-12-22)
  getItem
  removeAllItems
  removeItem
  removeItemType
  addItem
  canAddItem
  removeItemNoUpdate
  setItem
  isEmpty
  clearContent
  getContents
  getItems

# 거래 목록 보기(AbstractVillager.offers, 2026-12-18): 손 코드가 껍데기의 Paper 거래 값 클래스를 쓴다
ref net.minecraft.world.item.trading.MerchantOffers
  <init>()V
# 스포너 수레의 스포너(getSpawner — 수레마다 같은 보기 NmsLinkedSpawner, 서버 수레 BaseSpawner 에 묶임, 2026-12-19)
class net.minecraft.world.entity.vehicle.MinecartSpawner  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  getSpawner -> @hand read=owner
  spawner => org.domi.furnace.compat.nms.NmsEntityFields.cartSpawner read=owner
  ticker => org.domi.furnace.compat.nms.NmsEntityFields.cartSpawnerTicker read=any
ref net.minecraft.world.level.BaseSpawner
  <init>()V
  spawnDelay:I => bound port write
  minSpawnDelay:I => bound port write
  maxSpawnDelay:I => bound port write
  spawnCount:I => bound port write
  maxNearbyEntities:I => bound port write
  requiredPlayerRange:I => bound port write
  spawnRange:I => bound port write
  nextSpawnData:Lnet/minecraft/world/level/SpawnData; => bound port write
  spawnPotentials:Lnet/minecraft/util/random/SimpleWeightedRandomList; => bound port write
  setNextSpawnData
  isNearPlayer
  setEntityId
  delay
  serverTick
  broadcastEvent
  load
  save
# 돼지·스트라이더의 막대 가속 상태(public final steering — 서버 ItemBasedSteering 에 묶인 보기 NmsLinkedSteering, 2026-12-19)
class net.minecraft.world.entity.animal.Pig  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  steering => org.domi.furnace.compat.nms.NmsEntityFields.steering read=owner
class net.minecraft.world.entity.monster.Strider  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  steering => org.domi.furnace.compat.nms.NmsEntityFields.steering read=owner
  temptGoal => org.domi.furnace.compat.nms.NmsEntityServerFields.striderTemptGoal read=owner write
# 보기의 상위(껍데기 ItemBasedSteering 의 Paper 몸통을 쓰고 공개 메서드·필드를 서버에 묶는다)
ref net.minecraft.world.entity.ItemBasedSteering
  <init>(Lnet/minecraft/network/syncher/SynchedEntityData;Lnet/minecraft/network/syncher/EntityDataAccessor;Lnet/minecraft/network/syncher/EntityDataAccessor;)V
  onSynced
  boost
  tickBoost
  boostFactor
  boostTimeTotal
  setBoostTicks
  addAdditionalSaveData
  readAdditionalSaveData
  setSaddle
  hasSaddle
  boosting:Z => bound port write
  boostTime:I => bound port write
# 다른 레벨로 옮길 자리(Entity#teleport 의 인자, 2026-12-22)
ref net.minecraft.world.level.portal.TeleportTransition
  <init>(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;FFLnet/minecraft/world/level/portal/TeleportTransition$PostTeleportTransition;Lorg/bukkit/event/player/PlayerTeleportEvent$TeleportCause;)V
  <init>(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/portal/TeleportTransition$PostTeleportTransition;)V
  DO_NOTHING
  newLevel()
  position()
  deltaMovement()
  yRot()
  xRot()
  missingRespawnBlock()
  relatives()
  postTeleportTransition()
  cause()
ref net.minecraft.world.level.portal.TeleportTransition$PostTeleportTransition
  onTransition
ref net.minecraft.world.entity.PositionMoveRotation
  <init>
  position()
  deltaMovement()
  yRot()
  xRot()
# 포털 처리 상태(Entity.portalProcess — 서버 PortalProcessor 에 묶인 보기 NmsLinkedPortalProcessor 의 상위, 2026-12-21). 생성자·나머지는 Paper 몸통
ref net.minecraft.world.entity.PortalProcessor
  <init>(Lnet/minecraft/world/level/block/Portal;Lnet/minecraft/core/BlockPos;)V
  processPortalTeleportation
  hasExpired
  getEntryPosition
  updateEntryPosition
  getPortalTime
  isInsidePortalThisTick
  setAsInsidePortalThisTick
  isSamePortal
# 아이템 재사용 대기 표(Player.cooldowns — 서버 플레이어의 표에 묶인 보기 NmsLinkedItemCooldowns 의 상위, 2026-12-21)
ref net.minecraft.world.item.ItemCooldowns
  <init>()V
  isOnCooldown
  getCooldownPercent
  tick
  addCooldown(Lnet/minecraft/world/item/ItemStack;I)V
  addCooldown(Lnet/minecraft/resources/ResourceLocation;I)V
  addCooldown(Lnet/minecraft/resources/ResourceLocation;IZ)V
  getCooldownGroup
  removeCooldown
  onCooldownStarted
  onCooldownEnded
  cooldowns:Ljava/util/Map; => bound port
  tickCount:I => bound port write
ref net.minecraft.world.item.ServerItemCooldowns
  <init>(Lnet/minecraft/server/level/ServerPlayer;)V
  addCooldown(Lnet/minecraft/world/item/ItemStack;I)V
  addCooldown(Lnet/minecraft/resources/ResourceLocation;IZ)V
  onCooldownStarted
  onCooldownEnded
# 스포너의 값 클래스(Paper 코덱으로 서버 스포너 데이터와 오간다)
ref net.minecraft.world.level.SpawnData
  CODEC
  LIST_CODEC
  entityToSpawn()Lnet/minecraft/nbt/CompoundTag;
  customSpawnRules()Ljava/util/Optional;
  equipment()Ljava/util/Optional;
ref net.minecraft.world.level.SpawnData$CustomSpawnRules
ref net.minecraft.util.InclusiveRange
ref net.minecraft.world.entity.EquipmentTable
ref net.minecraft.util.random.Weight
  asInt
ref net.minecraft.util.random.WeightedEntry
  getWeight
ref net.minecraft.util.random.WeightedEntry$Wrapper
  data()Ljava/lang/Object;
ref net.minecraft.util.random.WeightedRandomList
  unwrap
  create(Ljava/util/List;)Lnet/minecraft/util/random/WeightedRandomList;
ref net.minecraft.util.random.SimpleWeightedRandomList
  empty
  single
  builder
ref net.minecraft.util.random.SimpleWeightedRandomList$Builder
  add(Ljava/lang/Object;I)Lnet/minecraft/util/random/SimpleWeightedRandomList$Builder;
  build
class net.minecraft.world.entity.animal.Parrot  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  partyParrot => org.domi.furnace.compat.nms.NmsEntityFields.parrotPartyParrot read=owner write
  flap => org.domi.furnace.compat.nms.NmsEntityServerFields.parrotFlap read=owner write
  oFlap => org.domi.furnace.compat.nms.NmsEntityServerFields.parrotOFlap read=owner write
  flapSpeed => org.domi.furnace.compat.nms.NmsEntityServerFields.parrotFlapSpeed read=owner write
  oFlapSpeed => org.domi.furnace.compat.nms.NmsEntityServerFields.parrotOFlapSpeed read=owner write
  flapping => org.domi.furnace.compat.nms.NmsEntityServerFields.parrotFlapping read=owner write
  nextFlap:F => server read=owner write
  MOB_SOUND_MAP = org.domi.furnace.compat.nms.NmsParrotSounds.map()
  jukebox => org.domi.furnace.compat.nms.NmsEntityServerFields.parrotJukebox read=owner write
class net.minecraft.world.entity.monster.Witch  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  healRaidersGoal => org.domi.furnace.compat.nms.NmsMobGoalFields.witchHealRaidersGoal read=owner write
  attackPlayersGoal => org.domi.furnace.compat.nms.NmsMobGoalFields.witchAttackPlayersGoal read=owner write
  usingTime => org.domi.furnace.compat.nms.NmsEntityFields.witchUsingTime read=owner write
class net.minecraft.world.entity.monster.Phantom  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  attackPhase => org.domi.furnace.compat.nms.NmsMobGoalFields.phantomAttackPhase read=owner write
  shouldBurnInDay:Z => server read=owner write
  anchorPoint => org.domi.furnace.compat.nms.NmsEntityServerFields.phantomAnchorPoint read=owner write
  moveTargetPoint => org.domi.furnace.compat.nms.NmsEntityServerFields.phantomMoveTargetPoint read=owner write
  spawningEntity:Ljava/util/UUID; => server read=owner write
class net.minecraft.world.entity.monster.AbstractSkeleton  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  shouldBurnInDay:Z => server read=owner write
  bowGoal => org.domi.furnace.compat.nms.NmsEntityServerFields.abstractSkeletonBowGoal read=owner
  meleeGoal => org.domi.furnace.compat.nms.NmsEntityServerFields.abstractSkeletonMeleeGoal read=owner
# 주민 소문 표 보기(NmsLinkedGossipContainer)가 상위로 삼는 Paper 클래스 — 몸통은 전체 껍데기에서
class net.minecraft.world.entity.ai.gossip.GossipType
  MAJOR_NEGATIVE
  MINOR_NEGATIVE
  MINOR_POSITIVE
  MAJOR_POSITIVE
  TRADING
ref net.minecraft.world.entity.ai.gossip.GossipContainer
  <init>()V
  gossips
  getGossipEntries
  decay
  transferFrom
  getReputation
  getCountForType
  add
  remove(Ljava/util/UUID;Lnet/minecraft/world/entity/ai/gossip/GossipType;)V
  remove(Ljava/util/UUID;Lnet/minecraft/world/entity/ai/gossip/GossipType;I)V
  remove(Lnet/minecraft/world/entity/ai/gossip/GossipType;)V
  store
  update

# 전리품 용기 다시 채우기 기록(lootableData 의 보기 NmsLinkedLootableData 의 상위 — Paper 몸통을 쓰고 세 칸만 서버 용기에 묶는다. 털어 간 플레이어 목록은 보기가 서버 조작으로 따로 보낸다, 2026-12-22)
ref com.destroystokyo.paper.loottable.PaperLootableInventoryData
  <init>()V
  lastFill:J => bound port write
  nextRefill:J => bound port write
  numRefills:I => bound port write
  canPlayerLoot
  getLastFill
  getLastLooted
  getNextRefill
  hasPlayerLooted
  loadNbt
  saveNbt
  setNextRefill
  setPlayerLootedState
  shouldClearLootTable
  shouldReplenish
ref com.destroystokyo.paper.loottable.PaperLootableInventoryData$LootTableInterface
  paperConfig
  setSeed
  hasLootTable
  getInventoryForEvent
class net.minecraft.world.entity.animal.sniffer.Sniffer  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  feelingHappyAnimationState => client = new net.minecraft.world.entity.AnimationState()
  scentingAnimationState => client = new net.minecraft.world.entity.AnimationState()
  sniffingAnimationState => client = new net.minecraft.world.entity.AnimationState()
  diggingAnimationState => client = new net.minecraft.world.entity.AnimationState()
  risingAnimationState => client = new net.minecraft.world.entity.AnimationState()
class net.minecraft.world.entity.monster.Pillager  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  inventory => org.domi.furnace.compat.nms.NmsEntityCommonFields.inventory read=owner

# 화면 보간 값·뭍에서의 시간. entity-data.spec 은 도구가 통째로 다시 쓰므로 손 줄이 있는 클래스는 여기에 둔다.
class net.minecraft.world.entity.Display  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  # >>> 엔티티 데이터 칸 상수(tools/compat/entity-data-spec.py 가 만든다 — 손으로 고치지 않는다)
  DATA_POS_ROT_INTERPOLATION_DURATION_ID = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.Display.class, "DATA_POS_ROT_INTERPOLATION_DURATION_ID")
  # <<< 엔티티 데이터 칸 상수
  interpolationStartClientTick:J => client = -2147483648L
  interpolationDuration:I => client
  lastProgress:F => client
  posRotInterpolationTarget => client
  renderState => client
  # 위치와 크기에서 늘 다시 나오는 값(12-23)
  cullingBoundingBox => org.domi.furnace.compat.nms.NmsDisplays.cullingBoundingBox read=owner write
  noCulling:Z => org.domi.furnace.compat.nms.NmsDisplays.noCulling read=owner write
class net.minecraft.world.entity.Display$TextDisplay
  # >>> 엔티티 데이터 칸 상수(tools/compat/entity-data-spec.py 가 만든다 — 손으로 고치지 않는다)
  DATA_BACKGROUND_COLOR_ID = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.Display.TextDisplay.class, "DATA_BACKGROUND_COLOR_ID")
  DATA_LINE_WIDTH_ID = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.Display.TextDisplay.class, "DATA_LINE_WIDTH_ID")
  # <<< 엔티티 데이터 칸 상수
  textRenderState:Lnet/minecraft/world/entity/Display$TextDisplay$TextRenderState; => client
  clientDisplayCache => client
class net.minecraft.world.entity.monster.piglin.AbstractPiglin owner=org.domi.furnace.compat.nms.NmsEntityOwner
  # >>> 엔티티 데이터 칸 상수(tools/compat/entity-data-spec.py 가 만든다 — 손으로 고치지 않는다)
  DATA_IMMUNE_TO_ZOMBIFICATION = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.monster.piglin.AbstractPiglin.class, "DATA_IMMUNE_TO_ZOMBIFICATION")
  # <<< 엔티티 데이터 칸 상수
  timeInOverworld => org.domi.furnace.compat.nms.NmsEntityServerFields.abstractPiglinTimeInOverworld read=owner write
class net.minecraft.world.entity.Interaction  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  # 마지막으로 때린·누른 플레이어와 시각(12-22)
  attack => org.domi.furnace.compat.nms.NmsMobValueFields.attack read=owner write
  interaction => org.domi.furnace.compat.nms.NmsMobValueFields.interaction read=owner write
class net.minecraft.world.entity.animal.ShoulderRidingEntity  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  rideCooldownCounter:I => org.domi.furnace.compat.nms.NmsMobValueFields.rideCooldownCounter read=owner write
ref net.minecraft.world.entity.Interaction$PlayerAction
# 드래곤 비행 기록(NmsDragonFlight 의 상위)
ref net.minecraft.world.entity.boss.enderdragon.DragonFlightHistory
  LENGTH
  <init>
  copyFrom
  record
  get(I)Lnet/minecraft/world/entity/boss/enderdragon/DragonFlightHistory$Sample;
ref net.minecraft.world.entity.boss.enderdragon.DragonFlightHistory$Sample
