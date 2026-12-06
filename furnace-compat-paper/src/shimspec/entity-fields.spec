# 서버 엔티티 클래스의 같은 이름 원시형 필드로 잇는 필드 리다이렉트(=> server, 2026-12-05 몸통 복사 잇기).
# 고른 기준: Paper 최상위 엔티티 클래스의 원시형 인스턴스 필드 가운데 서버 org.domi.furnace.server.entity 의 같은 이름 클래스(서버 Entity 하위)가
# 같은 이름·같은 형식으로 선언한 것. 값은 서버 엔티티의 그 필드(주인 스레드, 월드 밖은 재생 상태), 쓰기는 바닐라 대입처럼 값만. final 은 읽기 전용.
# 다른 명세 파일에 class 줄이 있는 클래스는 그 블록에 적는다(같은 클래스 두 번 금지).
class net.minecraft.world.entity.AgeableMob  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  ageLocked:Z => server read=owner write
  age:I => server read=owner write
  forcedAge:I => server read=owner write
class net.minecraft.world.entity.projectile.Projectile  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  hasBeenShot:Z => server read=owner write
  leftOwner:Z => server read=owner write
  hitCancelled:Z => server read=owner write
  ownerUUID:Ljava/util/UUID; => server read=owner
class net.minecraft.world.entity.projectile.AbstractHurtingProjectile  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  accelerationPower:D => server read=owner write
class net.minecraft.world.entity.monster.SpellcasterIllager  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  spellCastingTickCount:I => server read=owner write
class net.minecraft.world.entity.projectile.AbstractArrow  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  shakeTime:I => server read=owner write
  inGround:Z => server read=owner write
  inGroundTime:I => server read=owner write
  life:I => server read=owner write
class net.minecraft.world.entity.projectile.SpectralArrow  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  duration:I => server read=owner write
class net.minecraft.world.entity.npc.Villager  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  updateMerchantTimer:I => server read=owner write
  lastRestockGameTime:J => server read=owner write
  lastGossipDecayTime:J => server read=owner write
  assignProfessionWhenSpawned:Z => server read=owner write
  foodLevel:I => server read=owner write
  lastGossipTime:J => server read=owner write
  numberOfRestocksToday:I => server read=owner write
  villagerXp:I => server read=owner write
class net.minecraft.world.entity.vehicle.MinecartTNT  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  fuse:I => server read=owner write
class net.minecraft.world.entity.projectile.windcharge.WindCharge  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  noDeflectTicks:I => server read=owner write
class net.minecraft.world.entity.animal.AbstractSchoolingFish  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  schoolSize:I => server read=owner write
class net.minecraft.world.entity.vehicle.MinecartFurnace  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  zPush:D => server read=owner write
  fuel:I => server read=owner write
  xPush:D => server read=owner write
class net.minecraft.world.entity.projectile.ThrownTrident  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  dealtDamage:Z => server read=owner write
class net.minecraft.world.entity.projectile.LargeFireball  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  explosionPower:I => server read=owner write
class net.minecraft.world.entity.monster.hoglin.Hoglin  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  cannotBeHunted:Z => server read=owner write
  attackAnimationRemainingTicks:I => server read=owner write
  timeInOverworld:I => server read=owner write
class net.minecraft.world.entity.animal.frog.Tadpole  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  age:I => server read=owner write
class net.minecraft.world.entity.animal.allay.Allay  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  duplicationCooldown:J => server read=owner write
class net.minecraft.world.entity.animal.Bee  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  rollAmount:F => server read=owner write
  timeSinceSting:I => server read=owner write
  numCropsGrownSincePollination:I => server read=owner write
  remainingCooldownBeforeLocatingNewFlower:I => server read=owner write
  remainingCooldownBeforeLocatingNewHive:I => server read=owner write
  rollAmountO:F => server read=owner write
  stayOutOfHiveCountdown:I => server read=owner write
  ticksWithoutNectarSinceExitingHive:I => server read=owner write
  underWaterTicks:I => server read=owner write
class net.minecraft.world.entity.vehicle.Boat  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  landFriction:F => server read=owner write
  deltaRotation:F => server read=owner write
  invFriction:F => server read=owner write
  lastYd:D => server read=owner write
  outOfControlTicks:F => server read=owner write
  waterLevel:D => server read=owner write
class net.minecraft.world.entity.projectile.EvokerFangs  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  warmupDelayTicks:I => server read=owner write
class net.minecraft.world.entity.monster.Zoglin  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  attackAnimationRemainingTicks:I => server read=owner write
class net.minecraft.world.entity.monster.piglin.Piglin  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  cannotHunt:Z => server read=owner write
class net.minecraft.world.entity.monster.Ravager  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  stunnedTick:I => server read=owner write
  attackTick:I => server read=owner write
class net.minecraft.world.entity.animal.horse.SkeletonHorse  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  isTrap:Z => server read=owner write
  trapTime:I => server read=owner write
class net.minecraft.world.entity.animal.horse.AbstractHorse  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  sprintCounter:I => server read=owner write
  tailCounter:I => server read=owner write
  standAnim:F => server read=owner write
  allowStandSliding:Z => server read=owner write
  canGallop:Z => server read=owner write
  gallopSoundCounter:I => server read=owner write
  mouthCounter:I => server read=owner write
  standAnimO:F => server read=owner write
  standCounter:I => server read=owner write
class net.minecraft.world.entity.animal.Wolf  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  shakeAnim:F => server read=owner write
  isShaking:Z => server read=owner write
  isWet:Z => server read=owner write
  shakeAnimO:F => server read=owner write
class net.minecraft.world.entity.animal.Turtle  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  layEggCounter:I => server read=owner write
class net.minecraft.world.entity.animal.Rabbit  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  jumpTicks:I => server read=owner write
  jumpDelayTicks:I => server read=owner write
  jumpDuration:I => server read=owner write
  moreCarrotTicks:I => server read=owner write
class net.minecraft.world.entity.animal.Pufferfish  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  deflateTimer:I => server read=owner write
  inflateCounter:I => server read=owner write
class net.minecraft.world.entity.animal.Panda  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  onBackAmountO:F => server read=owner write
  rollAmountO:F => server read=owner write
  rollCounter:I => server read=owner write
  didBite:Z => server read=owner write
  gotBamboo:Z => server read=owner write
  onBackAmount:F => server read=owner write
  rollAmount:F => server read=owner write
class net.minecraft.world.entity.OminousItemSpawner  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  spawnItemAfterTicks:J => server read=owner write
class net.minecraft.world.entity.ExperienceOrb  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  value:I => server read=owner write
  age:I => server read=owner write
  count:I => server read=owner write
  health:I => server read=owner write
class net.minecraft.world.entity.projectile.EyeOfEnder  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  tz:D => server read=owner write
  tx:D => server read=owner write
class net.minecraft.world.entity.monster.ZombifiedPiglin  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  playFirstAngerSoundIn:I => server read=owner write
  remainingPersistentAngerTime:I => server read=owner write
  ticksUntilNextAlert:I => server read=owner write
class net.minecraft.world.entity.monster.Vindicator  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  isJohnny:Z => server read=owner write
class net.minecraft.world.entity.monster.Ghast  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  explosionPower:I => server read=owner write
class net.minecraft.world.entity.monster.Endermite  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  life:I => server read=owner write
class net.minecraft.world.entity.monster.Drowned  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  searchingForLand:Z => server read=owner write
class net.minecraft.world.entity.monster.Creeper  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  oldSwell:I => server read=owner write
  explosionRadius:I => server read=owner write
  maxSwell:I => server read=owner write
  swell:I => server read=owner write
class net.minecraft.world.entity.animal.PolarBear  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  remainingPersistentAngerTime:I => server read=owner write
  warningSoundTicks:I => server read=owner write
class net.minecraft.world.entity.animal.horse.TraderLlama  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  despawnDelay:I => server read=owner write
class net.minecraft.world.entity.animal.armadillo.Armadillo  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  inStateTicks:J => server read=owner write
  scuteTime:I => server read=owner write
class net.minecraft.world.entity.animal.Chicken  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  eggTime:I => server read=owner write
class net.minecraft.world.entity.vehicle.MinecartHopper  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  enabled:Z => server read=owner write
class net.minecraft.world.entity.projectile.ShulkerBullet  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  flightSteps:I => server read=owner write
class net.minecraft.world.entity.boss.wither.WitherBoss  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  destroyBlocksTick:I => server read=owner write
class net.minecraft.world.entity.boss.enderdragon.EndCrystal  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  time:I => server read=owner write
class net.minecraft.world.entity.animal.TropicalFish  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  isSchool:Z => server read=owner write
class net.minecraft.world.entity.animal.Squid  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  tentacleMovement:F => server read=owner write
class net.minecraft.world.entity.LightningBolt  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  visualOnly:Z => server read=owner write
class net.minecraft.world.entity.monster.Blaze  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  nextHeightOffsetChangeTick:I => server read=owner write
class net.minecraft.world.entity.animal.Animal  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  loveCause:Ljava/util/UUID; => server read=owner write
class net.minecraft.world.entity.animal.horse.Llama  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  didSpit:Z => server read=owner write
