# 엔티티 사슬(T-232, 2026-11-23). 엔티티 객체는 종류 표(kind-classes-<판>.txt 의 E 줄)대로 그 종류의 바닐라 클래스로 만들고
# (NmsEntityKinds), 사슬 위 클래스(Mob·Animal·HangingEntity…)와 인터페이스의 선언은 생성기가 잠금 파일에서 만든다.
# 몸통이 있는 클래스는 손 조각(src/shims/java)이다. 사슬 맨 위 Entity 조각이 생성기 전용 생성자로 재료(Bukkit 객체·아직 월드에 없는 엔티티)를 받는다.
#
# 검사 종류(T-232 시운전 판정, compat-shim-entity-chain-t232 기록 2장): 손 몸통은 아래처럼 적어 잠금 파일이 바닐라 모양(접근·final·서술자)을 묶고
# read=owner·write 는 몸통 첫 호출이 NmsEntityOwner 검사인지 빌드 시험이 본다. 몸통이 Bukkit API 를 거치는 멤버(체력·속성·손 아이템, 월드 엔티티 moveTo,
# Player 의 게임 모드·프로필 읽기)는 그 API 의 스레드 규칙(주인에게 넘기기)을 따르므로 여기 적지 않는다 — 소유 검사를 앞에 두면 동작이 바뀐다.
import org.domi.furnace.compat.nms.NmsEntityOps
import org.domi.furnace.compat.nms.NmsEntityFields
class net.minecraft.world.entity.Entity  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  # >>> 엔티티 데이터 칸 상수(tools/compat/entity-data-spec.py 가 만든다 — 손으로 고치지 않는다)
  DATA_POSE = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.Entity.class, "DATA_POSE")
  DATA_SHARED_FLAGS_ID = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.Entity.class, "DATA_SHARED_FLAGS_ID")
  # <<< 엔티티 데이터 칸 상수
  # 상자 수레·상자 보트의 Paper 전리품 기록(1.20.1 은 Entity 의 칸, 그 밖의 엔티티는 null)
  lootableData => org.domi.furnace.compat.nms.NmsLootables.entity read=any write
  maxUpStep:F => server read=owner write
  # Paper 의 마지막 이동 기록(2026-12-27): 서버 Entity.move 가 적는다
  moveStartX:D => server read=owner write
  moveStartY:D => server read=owner write
  moveStartZ:D => server read=owner write
  moveVector:Lnet/minecraft/world/phys/Vec3; => org.domi.furnace.compat.nms.NmsEntityFields.moveVector read=owner
  collidingWithWorldBorder:Z => org.domi.furnace.compat.nms.NmsEntityFields.collidingWithWorldBorder read=owner write
  levelCallback => org.domi.furnace.compat.nms.NmsLevelCallback.of read=owner
  setLevelCallback -> @hand write
  setLevel -> @hand write
  tickEndPortal -> @hand write
  retireScheduler -> @hand read=any
  hardCollides:Z => org.domi.furnace.compat.nms.NmsEntitySections.isHardColliding read=any
  isLegacyTrackingEntity:Z => client
  addedToWorldStack:Ljava/lang/Throwable; => client
  # 렌더 거리 배율(static, 서버는 읽지 않는다 — 바닐라 clinit 의 1.0)
  viewScale = 1.0D
  # 건축 막기 표지(서버 엔티티는 아직 읽지 않는다 — 껍데기 자기 칸, 수레 생성자가 쓴다, 2026-12-21)
  blocksBuilding => org.domi.furnace.compat.nms.NmsPaperEntityValues.entityBlocksBuilding read=owner write
  tags => org.domi.furnace.compat.nms.NmsEntityTags.tags read=owner
  persist => org.domi.furnace.compat.nms.NmsEntityFields.entityPersist read=owner write
  activatedTick => org.domi.furnace.compat.nms.NmsEntityFields.entityActivatedTick read=owner write
  isTemporarilyActive:Z => org.domi.furnace.compat.nms.NmsEntityFields.entityTemporarilyActive read=owner write
  # Spigot 활성 범위·보이는 거리의 종류(1.20.1 은 org.spigotmc 의 열거형, 2026-12-26)
  activationType => org.spigotmc.ActivationRange.initializeEntityActivationType read=any
  defaultActivationState:Z => org.domi.furnace.compat.nms.NmsEntityFields.entityDefaultActivationState read=any
  trackingRangeType:Lorg/spigotmc/TrackingRange$TrackingRangeType; => org.spigotmc.TrackingRange.getTrackingRangeType read=any
  # moonrise 추적기·청크 칸(2026-12-22): 추적기는 ChunkMap.entityMap 의 것, 칸은 지금 자리에서 센다. 쓰기는 서버 몫이라 잇지 않는다
  tracker => org.domi.furnace.compat.nms.NmsEntitySections.trackedEntity read=owner
  sectionX:I => org.domi.furnace.compat.nms.NmsEntitySections.sectionX read=owner
  sectionY:I => org.domi.furnace.compat.nms.NmsEntitySections.sectionY read=owner
  sectionZ:I => org.domi.furnace.compat.nms.NmsEntitySections.sectionZ read=owner
  chunkStatus => org.domi.furnace.compat.nms.NmsEntitySections.chunkStatus read=owner
  updatingSectionStatus:Z => org.domi.furnace.compat.nms.NmsEntitySections.updatingSectionStatus read=any
  valid => org.domi.furnace.compat.nms.NmsEntityFields.valid read=any write
  dimensions => org.domi.furnace.compat.nms.NmsEntityFields.dimensions read=owner write
  mainSupportingBlockPos => org.domi.furnace.compat.nms.NmsEntityFields.mainSupportingBlockPos read=owner write
  fluidHeight => org.domi.furnace.compat.nms.NmsEntityFields.fluidHeight read=owner write
  eyeHeight => org.domi.furnace.compat.nms.NmsEntityFields.eyeHeight read=owner write
  feetBlockState => org.domi.furnace.compat.nms.NmsEntityFields.inBlockState read=owner write
  maxAirTicks => org.domi.furnace.compat.nms.NmsEntityFields.maxAirTicks read=owner write
  invulnerableTime => org.domi.furnace.compat.nms.NmsEntityFields.invulnerableTime read=owner write
  lastLavaContact => org.domi.furnace.compat.nms.NmsEntityFields.lastLavaContact read=owner write
  removalReason => org.domi.furnace.compat.nms.NmsEntityFields.entityRemovalReason read=owner write
  # 플러그인이 만든 플레이어(인형)가 상속한 필드로 데이터 칸을 쓴다(2026-12-27) — getEntityData() 와 같은 객체
  entityData => org.domi.furnace.compat.nms.NmsEntityFields.entityData read=any
  fluidOnEyes => org.domi.furnace.compat.nms.NmsEntityFields.fluidOnEyes read=owner
  collisionLoadChunks => org.domi.furnace.compat.nms.NmsEntityFields.collisionLoadChunks read=any write
  generation => org.domi.furnace.compat.nms.NmsEntityFields.generation read=any write
  id => org.domi.furnace.compat.nms.NmsEntityFields.id read=owner
  projectileSource => org.domi.furnace.compat.nms.NmsEntityFields.projectileSource read=any write
  # 모든 엔티티가 함께 드는 값(2026-12-22, NmsEntityCommonFields)
  bb => org.domi.furnace.compat.nms.NmsEntityCommonFields.bb read=owner write
  spawnReason => org.domi.furnace.compat.nms.NmsEntityCommonFields.spawnReason read=owner write
  origin => org.domi.furnace.compat.nms.NmsEntityCommonFields.origin read=owner write
  originWorld => org.domi.furnace.compat.nms.NmsEntityCommonFields.originWorld read=owner write
  visibleByDefault => org.domi.furnace.compat.nms.NmsEntityCommonFields.visibleByDefault read=owner write
  packetPositionCodec => org.domi.furnace.compat.nms.NmsEntityCommonFields.packetPositionCodec read=any
  setId(I)V -> @hand write
  pistonDeltas => org.domi.furnace.compat.nms.NmsEntityCommonFields.pistonDeltas read=owner
  spawnedViaMobSpawner:Z => server read=owner write
  fromNetherPortal:Z => server read=owner write
  yo:D => server read=owner write
  zo:D => server read=owner write
  lastCrystalSoundPlayTick:I => server read=owner write
  wasInPowderSnow:Z => server read=owner write
  wasTouchingWater:Z => server read=owner write
  # 주인 스레드면 지금 값, 아니면 핸들을 만든 때 값(ChunkInternals#entityPlaceNow), 아직 월드에 없으면 기록한 값
  getUUID -> @hand read=snapshot
  getStringUUID -> @hand read=snapshot
  getId -> @hand read=snapshot
  getX() -> @hand read=snapshot
  getY() -> @hand read=snapshot
  getZ() -> @hand read=snapshot
  getYRot -> @hand read=snapshot
  getXRot -> @hand read=snapshot
  getYHeadRot -> @hand read=snapshot
  getBukkitYaw -> @hand read=snapshot
  position() -> @hand read=snapshot
  blockPosition() -> @hand read=snapshot
  chunkPosition() -> @hand read=snapshot
  getBlockX -> @hand read=snapshot
  getBlockY -> @hand read=snapshot
  getBlockZ -> @hand read=snapshot
  isRemoved -> @hand read=snapshot
  isAlive -> @hand read=snapshot
  # 바뀌지 않는 값
  getType -> @hand read=any
  level() -> @hand read=any
  getServer -> @hand read=any
  damageSources -> @hand read=any
  getBukkitEntity -> @hand read=any
  isSpectator -> @hand pure
  # 주인 스레드에서 지금 모습을 읽는다(틱 스레드가 아니면 주인 region 에 맡겨 기다린다)
  isCrouching -> @hand read=owner
  isSwimming -> @hand read=owner
  isInvisible -> @hand read=owner
  hasPermissions -> @hand read=owner
  getBbWidth -> @hand read=owner
  getBbHeight -> @hand read=owner
  getEyeHeight() -> @hand read=owner
  getVehicle -> @hand read=owner
  isPassenger -> @hand read=owner
  hasPassenger(Ljava/util/function/Predicate;) -> @hand read=owner
  getSelfAndPassengers -> @hand read=owner
  getIndirectPassengers -> @hand read=owner
  save -> @hand read=owner
  saveAsPassenger(Lnet/minecraft/nbt/CompoundTag;)Z -> @hand read=owner
  saveWithoutId(Lnet/minecraft/nbt/CompoundTag;)Lnet/minecraft/nbt/CompoundTag; -> @hand read=owner
  # 주인 스레드에서 바꾼다
  discard() -> @hand write
  remove(Lnet/minecraft/world/entity/Entity$RemovalReason;)V -> @hand write
  setPosRaw(DDD)V -> @hand write
  setPosRaw(DDDZ)V -> @hand write
  teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDLjava/util/Set;FF)Z -> @hand write
  # 다른 레벨로 옮기기·지움 표시(2026-12-22, docs/compat/entity-dimension-2026-12-22.md)
  changeDimension -> @hand write
  setRemoved(Lnet/minecraft/world/entity/Entity$RemovalReason;)V -> @hand write
  setYHeadRot -> @hand write
  # 자세(Paper setPose: 고정 자세·같은 자세 무시, EntityPoseChangeEvent). fixedPose 는 서버 같은 이름 필드
  setPose(Lnet/minecraft/world/entity/Pose;)V -> @hand write
  fixedPose:Z => server read=owner write
  startRiding(Lnet/minecraft/world/entity/Entity;)Z -> @hand write
  startRiding(Lnet/minecraft/world/entity/Entity;Z)Z -> @hand write
  stopRiding() -> @hand write
  # 탑승 끊기(2026-12-22): 서버의 같은 조작 — 하위 재선언(LivingEntity·Player·ServerPlayer)은 서버 가상 호출이 맡는다
  stopRiding(Z)V -> @hand write
  removeVehicle()V -> @hand write
  stuckSpeedMultiplier:Lnet/minecraft/world/phys/Vec3; => org.domi.furnace.compat.nms.NmsEntityFields.stuckSpeedMultiplier read=owner write
  ejectPassengers -> @hand write
  load -> @hand write
  # 종류마다 재정의한 가상 메서드: 맨 위 몸통 하나가 서버 엔티티의 같은 가상 메서드를 부른다(하위 shim 은 다시 선언하지 않는다, 2026-12-22)
  baseTick -> @hand write
  absMoveTo(DDDFF)V -> @hand write
  setUUID -> @hand write
  # 단순 설정(월드의 엔티티는 주인 스레드에서 서버가, 아직 월드에 없는 엔티티는 기록해 넣을 때 재생)
  setPos(DDD)V -> @hand write
  setPos(Lnet/minecraft/world/phys/Vec3;)V -> @hand write
  setRot -> @hand write
  setYRot -> @hand write
  setXRot -> @hand write
  teleportTo(DDD)V -> @hand write
  setInvisible -> @hand write
  setGlowingTag -> @hand write
  setSharedFlagOnFire -> @hand write
  setSilent -> @hand write
  onGround()Z -> @hand read=owner
  setOnGround -> @hand write
  setCustomNameVisible -> @hand write
  setCustomName -> @hand write
  setTicksFrozen -> @hand write
  # 필드 리다이렉트·속도(PR E1): 서버 엔티티의 바닐라 필드, 월드 밖은 재생 상태. 접속한 플레이어는 아직 UnsupportedNmsCall(E2).
  hurtMarked => NmsEntityFields.hurtMarked read=owner write
  getDeltaMovement -> @hand read=owner
  setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V -> @hand write
  setDeltaMovement(DDD)V -> @hand write
  addDeltaMovement -> @hand write
  getTicksRequiredToFreeze -> @hand pure
  # 엔티티 난수: 서버 엔티티 난수 그대로(사본 아님), 검사는 호출마다(12-05)
  random => NmsEntityFields.random read=any
  type:Lnet/minecraft/world/entity/EntityType; => NmsEntityFields.type read=any
  vehicle:Lnet/minecraft/world/entity/Entity; => NmsEntityFields.vehicle read=owner
  passengers:Lcom/google/common/collect/ImmutableList; => NmsEntityFields.passengers read=owner write
  # 서버 같은 이름 원시형 필드(=> server, 몸통 복사 잇기 12-05)
  activatedImmunityTick:J => server read=owner write
  boardingCooldown:I => server read=owner write
  crystalSoundIntensity:F => server read=owner write
  fallDistance:F => server read=owner write
  firstTick:Z => server read=owner write
  flyDist:F => server read=owner write
  hasImpulse:Z => server read=owner write
  horizontalCollision:Z => server read=owner write
  isInPowderSnow:Z => server read=owner write
  moveDist:F => server read=owner write
  noPhysics:Z => server read=owner write
  onGround:Z => server read=owner write
  onGroundNoBlocks:Z => server read=owner write
  pistonDeltasGameTime:J => server read=owner write
  portalCooldown:I => server read=owner write
  # 머무는 포털의 상태(서버 PortalProcessor 하나)
  isInsidePortal:Z => org.domi.furnace.compat.nms.NmsPortalFields.inside read=owner write
  portalTime:I => org.domi.furnace.compat.nms.NmsPortalFields.time read=owner write
  portalEntrancePos:Lnet/minecraft/core/BlockPos; => org.domi.furnace.compat.nms.NmsPortalFields.entrance read=owner write
  tickCount:I => server read=owner write
  # 순간이동하면 속도를 지우는 Paper 규칙의 스위치(12-22)
  preserveMotion => org.domi.furnace.compat.nms.NmsEntityServerFields.entityPreserveMotion read=owner write
  noCulling:Z => org.domi.furnace.compat.nms.NmsEntityFields.noCulling read=any write
  verticalCollision:Z => server read=owner write
  xRotO:F => server read=owner write
  xo:D => server read=owner write
  yRot:F => server read=owner write
  yRotO:F => server read=owner write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  hasGlowingTag:Z => server read=owner write
  invulnerable:Z => server read=owner write
  wasEyeInWater:Z => server read=owner write
  xOld => org.domi.furnace.compat.nms.NmsEntityServerFields.entityXOld read=owner write
  yOld => org.domi.furnace.compat.nms.NmsEntityServerFields.entityYOld read=owner write
  zOld => org.domi.furnace.compat.nms.NmsEntityServerFields.entityZOld read=owner write
  numCollisions => org.domi.furnace.compat.nms.NmsEntityServerFields.entityNumCollisions read=owner write
  # 피해 이벤트가 취소됐나 — 폭발이 밀지 말지 본다(12-23)
  lastDamageCancelled:Z => org.domi.furnace.compat.nms.NmsEntityServerFields.entityLastDamageCancelled read=owner write
  persistentInvisibility => org.domi.furnace.compat.nms.NmsEntityServerFields.entityPersistentInvisibility read=owner write
  verticalCollisionBelow => org.domi.furnace.compat.nms.NmsEntityServerFields.entityVerticalCollisionBelow read=owner write
  walkDist => org.domi.furnace.compat.nms.NmsEntityServerFields.entityWalkDist read=owner write
  wasOnFire => org.domi.furnace.compat.nms.NmsEntityServerFields.entityWasOnFire read=owner write
  hasVisualFire => org.domi.furnace.compat.nms.NmsEntityServerFields.entityHasVisualFire read=owner write
  freezeLocked => org.domi.furnace.compat.nms.NmsEntityServerFields.entityFreezeLocked read=owner write
  xRot => org.domi.furnace.compat.nms.NmsEntityServerFields.entityXRot read=owner write
# 최근 피해 기록(NmsLinkedCombatTracker 가 상속한다)
ref net.minecraft.world.damagesource.CombatTracker
  <init>(Lnet/minecraft/world/entity/LivingEntity;)V
  recordDamage
  getDeathMessage
  getCombatDuration
  recheckStatus
class net.minecraft.world.entity.LivingEntity  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  # >>> 엔티티 데이터 칸 상수(tools/compat/entity-data-spec.py 가 만든다 — 손으로 고치지 않는다)
  DATA_ARROW_COUNT_ID = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.LivingEntity.class, "DATA_ARROW_COUNT_ID")
  DATA_HEALTH_ID = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.LivingEntity.class, "DATA_HEALTH_ID")
  DATA_LIVING_ENTITY_FLAGS = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.LivingEntity.class, "DATA_LIVING_ENTITY_FLAGS")
  # <<< 엔티티 데이터 칸 상수
  # 1.20.1 은 이 칸이 LivingEntity 에 있다
  forceDrops:Z => org.domi.furnace.compat.nms.NmsEntityFields.forceDrops read=any write
  lastClimbablePos => org.domi.furnace.compat.nms.NmsEntityFields.lastClimbablePos read=owner write
  activeEffects:Ljava/util/Map; => org.domi.furnace.compat.nms.NmsMobEffectOps.activeEffects read=any   # 걸린 효과의 읽기 전용 보기(2026-12-23, GSit)
  frictionState => org.domi.furnace.compat.nms.NmsEntityFields.frictionState read=owner write
  useItem => org.domi.furnace.compat.nms.NmsEntityFields.useItem read=owner write
  shieldBlockingDelay => org.domi.furnace.compat.nms.NmsEntityFields.shieldBlockingDelay read=owner write
  discardFriction => org.domi.furnace.compat.nms.NmsEntityFields.livingEntityDiscardFriction read=owner write
  eatStartTime:J => org.domi.furnace.compat.nms.NmsEntityFields.eatStartTime read=owner write
  totalEatTimeTicks:I => org.domi.furnace.compat.nms.NmsEntityFields.totalEatTimeTicks read=owner write
  useItemRemaining => org.domi.furnace.compat.nms.NmsEntityFields.useItemRemaining read=owner write
  yya:F => server read=owner write
  swingingArm => org.domi.furnace.compat.nms.NmsEntityFields.swingingArm read=owner write
  drops => org.domi.furnace.compat.nms.NmsEntityFields.drops read=any write
  # 죽음 처리 한 번 안에서만 쓰는 Paper 쪽 값(서버의 죽음 처리는 제 것을 쓴다)
  expToDrop:I => client
  silentDeath:Z => client
  clearEquipmentSlots => org.domi.furnace.compat.nms.NmsEntityFields.clearEquipmentSlots read=any write
  clearedEquipmentSlots => org.domi.furnace.compat.nms.NmsEntityFields.clearedEquipmentSlots read=any write
  swingTime:I => server read=owner write
  attackStrengthTicker:I => org.domi.furnace.compat.nms.NmsEntityFields.attackStrengthTicker read=owner write
  # 걷기 애니메이션(서버 생물의 WalkAnimationState 에 묶인 보기 NmsLinkedWalkAnimation, 2026-12-19)
  walkAnimation => org.domi.furnace.compat.nms.NmsEntityFields.walkAnimation read=owner
  calculateEntityAnimation(Z)V -> @hand write
  updateWalkAnimation(F)V -> @hand write
  # 몹 두뇌(2026-12-05, entity-brain.spec): 몹은 서버 두뇌에 잇는 보기, 아니면 바닐라 빈 두뇌
  brain => NmsEntityFields.brain read=owner
  getBrain -> @hand read=owner
  getLastHurtByMob -> @hand read=owner
  aiStep -> @hand write
  jumpFromGround -> @hand write
  die(Lnet/minecraft/world/damagesource/DamageSource;)V -> @hand write
  tickEffects -> @hand write
  removeEffectNoUpdate(Lnet/minecraft/world/effect/MobEffect;)Lnet/minecraft/world/effect/MobEffectInstance; -> @hand write
  effectsDirty => org.domi.furnace.compat.nms.NmsEntityCommonFields.effectsDirty read=owner write
  combatTracker => org.domi.furnace.compat.nms.NmsLinkedCombatTracker.of read=owner
  lastHandItemStacks => org.domi.furnace.compat.nms.NmsEntityCommonFields.lastHandItemStacks read=owner
  lastArmorItemStacks => org.domi.furnace.compat.nms.NmsEntityCommonFields.lastArmorItemStacks read=owner
  autoSpinAttackTicks => org.domi.furnace.compat.nms.NmsEntityCommonFields.autoSpinAttackTicks read=owner write
  oAttackAnim:F => server read=owner write
  swimAmount => org.domi.furnace.compat.nms.NmsEntityServerFields.livingEntitySwimAmount read=owner write
  swimAmountO:F => server read=owner write
  fallFlyTicks => org.domi.furnace.compat.nms.NmsEntityServerFields.livingEntityFallFlyTicks read=owner write
  isAlive -> @hand read=snapshot
  isFallFlying -> @hand read=owner
  isUsingItem -> @hand read=owner
  getUsedItemHand -> @hand read=owner
  startUsingItem(Lnet/minecraft/world/InteractionHand;)V -> @hand write
  startUsingItem(Lnet/minecraft/world/InteractionHand;Z)V -> @hand write
  stopUsingItem -> @hand write
  animateHurt -> @hand write
  hurtTime => NmsEntityFields.hurtTime read=owner write
  hurtDuration => NmsEntityFields.hurtDuration read=owner write
  # 서버 같은 이름 원시형 필드(=> server, 몸통 복사 잇기 12-05)
  absorptionAmount:F => server read=owner write
  attackAnim:F => server read=owner write
  collides:Z => server read=owner write
  collidableExemptions:Ljava/util/Set; => org.domi.furnace.compat.nms.NmsEntityCopies.collidableExemptions read=owner   # Bukkit getCollidableExemptions 와 같은 살아 있는 보기
  dead:Z => server read=owner write
  deathTime:I => server read=owner write
  isTickingEffects:Z => server read=owner write
  jumping:Z => server read=owner write
  lastHurtByMobTimestamp:I => server read=owner write
  lastHurtByPlayerTime:I => server read=owner write
  lastHurtMobTimestamp:I => server read=owner write
  speed:F => server read=owner write
  swinging:Z => server read=owner write
  xxa:F => server read=owner write
  yBodyRot:F => server read=owner write
  yBodyRotO:F => server read=owner write
  yHeadRot:F => server read=owner write
  yHeadRotO:F => server read=owner write
  zza:F => server read=owner write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  noJumpDelay:I => server read=owner write
  # 클라이언트에서만 바뀌는 칸(자기 필드 — entity-client.spec 머리말): 서버에서는 Paper 도 늘 처음 값
  lerpSteps:I => client
  lerpX:D => client
  lerpY:D => client
  lerpZ:D => client
  lerpYRot:D => client
  lerpXRot:D => client
  lyHeadRot:D => client
  lerpHeadSteps:I => client
  deathScore:I => client
  lastHurtByPlayer => org.domi.furnace.compat.nms.NmsEntityServerFields.livingEntityLastHurtByPlayer read=owner write
  lastHurtByMob => org.domi.furnace.compat.nms.NmsEntityServerFields.livingEntityLastHurtByMob read=owner write
  lastDamageStamp => org.domi.furnace.compat.nms.NmsEntityServerFields.livingEntityLastDamageStamp read=owner write
  skipDropExperience => org.domi.furnace.compat.nms.NmsEntityServerFields.livingEntitySkipDropExperience read=owner write
  # 12-22: 마지막 피해 원인
  lastDamageSource => org.domi.furnace.compat.nms.NmsEntityServerFields.livingEntityLastDamageSource read=owner write
ref net.minecraft.world.level.entity.EntityInLevelCallback
  onMove
  onRemove
class net.minecraft.world.entity.player.Player  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  # >>> 엔티티 데이터 칸 상수(tools/compat/entity-data-spec.py 가 만든다 — 손으로 고치지 않는다)
  DATA_PLAYER_MAIN_HAND = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.player.Player.class, "DATA_PLAYER_MAIN_HAND")
  DATA_PLAYER_MODE_CUSTOMISATION = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.player.Player.class, "DATA_PLAYER_MODE_CUSTOMISATION")
  DATA_SHOULDER_LEFT = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.player.Player.class, "DATA_SHOULDER_LEFT")
  DATA_SHOULDER_RIGHT = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.player.Player.class, "DATA_SHOULDER_RIGHT")
  # <<< 엔티티 데이터 칸 상수
  # 망토 자리(2026-12-27): 서버 플레이어가 틱마다 계산한다
  xCloak:D => server read=owner write
  yCloak:D => server read=owner write
  zCloak:D => server read=owner write
  xCloakO:D => server read=owner write
  yCloakO:D => server read=owner write
  zCloakO:D => server read=owner write
  fishing => org.domi.furnace.compat.nms.NmsMobValueFields.fishing read=owner write
  # 바닐라 정적 상수(플러그인 하위 클래스가 getDefaultDimensions 에서 쓴다 — GSit): Player 의 서 있는 몸 크기·눈 높이·탈것 붙임 자리. 값은 바닐라 클래스 초기화와 같다
  STANDING_DIMENSIONS = org.domi.furnace.compat.nms.NmsEntityFields.standingDimensions()
  containerMenu => org.domi.furnace.compat.nms.NmsEntityFields.containerMenu read=any write
  affectsSpawning => org.domi.furnace.compat.nms.NmsEntityFields.affectsSpawning read=owner write
  experienceLevel => org.domi.furnace.compat.nms.NmsEntityFields.experienceLevel read=owner write
  totalExperience => org.domi.furnace.compat.nms.NmsEntityFields.totalExperience read=owner write
  sleepCounter => org.domi.furnace.compat.nms.NmsEntityFields.sleepCounter read=owner write
  experienceProgress => org.domi.furnace.compat.nms.NmsEntityFields.experienceProgress read=owner write
  inventoryMenu => org.domi.furnace.compat.nms.NmsEntityFields.inventoryMenu read=any
  abilities:Lnet/minecraft/world/entity/player/Abilities; => NmsEntityFields.abilities read=any
  cooldowns => org.domi.furnace.compat.nms.NmsEntityFields.cooldowns read=any
  isSwimming -> @hand read=owner
  # 서버 플레이어 값(2026-12-22): 서버의 PlayerNamedFields 표
  lastLevelUpTime:I => org.domi.furnace.compat.nms.NmsEntityFields.lastLevelUpTime read=owner write
  enchantmentSeed:I => org.domi.furnace.compat.nms.NmsEntityFields.enchantmentSeed read=owner write
  # 어깨의 몹(2026-12-22): 접속한 플레이어의 칸 보기는 틱마다 새로 떠지므로 서버의 지금 값을 바로 읽고 쓴다
  getShoulderEntityLeft -> org.domi.furnace.compat.nms.NmsPlayerState.shoulderEntityLeft read=owner
  getShoulderEntityRight -> org.domi.furnace.compat.nms.NmsPlayerState.shoulderEntityRight read=owner
  setShoulderEntityLeft -> org.domi.furnace.compat.nms.NmsPlayerState.shoulderEntityLeft write
  setShoulderEntityRight -> org.domi.furnace.compat.nms.NmsPlayerState.shoulderEntityRight write
  timeEntitySatOnShoulder:J => org.domi.furnace.compat.nms.NmsEntityFields.timeEntitySatOnShoulder read=owner write
  hurtDir:F => org.domi.furnace.compat.nms.NmsEntityFields.hurtDir read=owner write
  fauxSleeping:Z => org.domi.furnace.compat.nms.NmsEntityFields.fauxSleeping read=owner write
  takeXpDelay:I => org.domi.furnace.compat.nms.NmsEntityFields.takeXpDelay read=owner write
  lastDeathLocation:Ljava/util/Optional; => org.domi.furnace.compat.nms.NmsEntityFields.lastDeathLocation read=owner write
  wasUnderwater:Z => org.domi.furnace.compat.nms.NmsEntityFields.wasUnderwater read=owner write
  reducedDebugInfo:Z => org.domi.furnace.compat.nms.NmsEntityFields.reducedDebugInfo read=owner write
  flyingFallDamage:Lnet/kyori/adventure/util/TriState; => org.domi.furnace.compat.nms.NmsEntityFields.flyingFallDamage read=owner write
class net.minecraft.world.entity.item.ItemEntity  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  lastTick:I => org.domi.furnace.compat.nms.NmsEntityCommonFields.lastTick read=any write
  changeDimension -> org.domi.furnace.compat.nms.NmsEntityOps.changeDimension write
  age:I => server read=owner write
  health:I => server read=owner write
  getItem -> @hand read=snapshot
  # 서버 같은 이름 원시형 필드(=> server, 몸통 복사 잇기 12-05)
  bobOffs:F => server read=owner write-final
  frictionState => org.domi.furnace.compat.nms.NmsEntityFields.itemFriction read=owner write
  pickupDelay:I => server read=owner write
  canMobPickup => org.domi.furnace.compat.nms.NmsEntityFields.itemEntityCanMobPickup read=owner write
  despawnRate:I => server read=owner write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  target:Ljava/util/UUID; => server read=owner write
  thrower => org.domi.furnace.compat.nms.NmsEntityFields.thrower read=owner write
# 담는 탈것(상자 배·상자/깔때기 수레): 손 shim Clearable 의 추상 메서드를 바닐라처럼 이 둘이 갖는다
import org.domi.furnace.compat.nms.NmsEntityOps
class net.minecraft.world.entity.vehicle.AbstractMinecartContainer  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  clearContent -> NmsEntityOps.clearContent write
  # 1.20.1 Paper 는 lootableData 필드가 Entity 에 있고 getLootableData 가 그것을 준다 — 서버 용기에 묶은 보기로
  getLootableData()Lcom/destroystokyo/paper/loottable/PaperLootableInventoryData; -> org.domi.furnace.compat.nms.NmsLootables.entity read=any
  # 서버 같은 이름 원시형 필드(=> server, 몸통 복사 잇기 12-05)
  lootTableSeed:J => server read=owner write
  # 칸 목록(전리품 표를 풀지 않는 날것)·표·한 칸 최대 개수·보는 사람(2026-12-22)
  itemStacks => org.domi.furnace.compat.nms.NmsEntityItems.items read=owner write
  lootTable => org.domi.furnace.compat.nms.NmsEntityItems.lootTable read=owner write
  maxStack => org.domi.furnace.compat.nms.NmsEntityServerFields.abstractMinecartContainerMaxStack read=owner write
  transaction => org.domi.furnace.compat.nms.NmsEntityItems.viewers read=owner write
class net.minecraft.world.entity.vehicle.ChestBoat  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  clearContent -> NmsEntityOps.clearContent write
  # 1.20.1 Paper 는 lootableData 필드가 Entity 에 있고 getLootableData 가 그것을 준다 — 서버 용기에 묶은 보기로
  getLootableData()Lcom/destroystokyo/paper/loottable/PaperLootableInventoryData; -> org.domi.furnace.compat.nms.NmsLootables.entity read=any
  # 서버 같은 이름 원시형 필드(=> server, 몸통 복사 잇기 12-05)
  lootTableSeed:J => server read=owner write
  # 칸 목록(전리품 표를 풀지 않는 날것)·표·한 칸 최대 개수·보는 사람(2026-12-22)
  itemStacks => org.domi.furnace.compat.nms.NmsEntityItems.items read=owner write
  lootTable => org.domi.furnace.compat.nms.NmsEntityItems.lootTable read=owner write
  maxStack => org.domi.furnace.compat.nms.NmsEntityServerFields.chestBoatMaxStack read=owner write
  transaction => org.domi.furnace.compat.nms.NmsEntityItems.viewers read=owner write
# 걸이 엔티티(Axiom 이 소환·조작 때 돌린다): 방향·돌림. 월드 밖 엔티티는 조각이 태그대로 들고 조작을 기록한다
class net.minecraft.world.entity.decoration.HangingEntity  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  pos => org.domi.furnace.compat.nms.NmsEntityFields.attachedPos read=owner write
  getDirection -> @hand read=owner
  rotate -> @hand write
  direction => org.domi.furnace.compat.nms.NmsEntityServerFields.hangingEntityDirection read=owner write
class net.minecraft.world.entity.decoration.ItemFrame  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  # >>> 엔티티 데이터 칸 상수(tools/compat/entity-data-spec.py 가 만든다 — 손으로 고치지 않는다)
  DATA_ITEM = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.decoration.ItemFrame.class, "DATA_ITEM")
  DATA_ROTATION = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.decoration.ItemFrame.class, "DATA_ROTATION")
  # <<< 엔티티 데이터 칸 상수
  cachedMapId => org.domi.furnace.compat.nms.NmsEntityCommonFields.cachedMapId read=owner write
  getRotation -> @hand read=owner
  setRotation(I)V -> @hand write
  # 서버 같은 이름 원시형 필드(=> server, 몸통 복사 잇기 12-05)
  dropChance:F => server read=owner write
  fixed:Z => server read=owner write
# 돌림(걸이 엔티티 rotate 의 인자). 패킷 생성기가 빈 열거형으로 채우던 것을 명세로 옮겼다
class net.minecraft.world.level.block.Rotation
  NONE
  CLOCKWISE_90
  CLOCKWISE_180
  COUNTERCLOCKWISE_90
# 뒤집기(구조물). symbol() 은 손 조각
class net.minecraft.world.level.block.Mirror
  NONE
  LEFT_RIGHT
  FRONT_BACK
  symbol()Lnet/minecraft/network/chat/Component; -> @hand pure
# 장비 칸(AxGraves·FancyNpcs 가 칸 번호·종류·이름으로 쓴다). 패킷 생성기가 빈 열거형으로 채우던 것을 명세로 옮겼다. 값은 Paper 1.21.1 javap(정적 초기화)
class net.minecraft.world.entity.EquipmentSlot
  MAINHAND
  OFFHAND
  FEET
  LEGS
  CHEST
  HEAD
  getType -> @hand pure
  getIndex()I -> @hand pure
  getIndex(I)I -> @hand pure
  getFilterFlag -> @hand pure
  getName -> @hand pure
  isArmor -> @hand pure
  byName -> @hand pure
# 자리를 받는 바닐라 생성자(GSit 이 앉는 자리로 만든다). (EntityType, Level) 생성자는 종류 표의 클래스마다 생성기가 붙인다(몸통 종류 FRESH, 명세에 쓰지 않음)
class net.minecraft.world.entity.decoration.ArmorStand  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  # >>> 엔티티 데이터 칸 상수(tools/compat/entity-data-spec.py 가 만든다 — 손으로 고치지 않는다)
  DATA_BODY_POSE = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.decoration.ArmorStand.class, "DATA_BODY_POSE")
  DATA_CLIENT_FLAGS = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.decoration.ArmorStand.class, "DATA_CLIENT_FLAGS")
  DATA_HEAD_POSE = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.decoration.ArmorStand.class, "DATA_HEAD_POSE")
  DATA_LEFT_ARM_POSE = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.decoration.ArmorStand.class, "DATA_LEFT_ARM_POSE")
  DATA_LEFT_LEG_POSE = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.decoration.ArmorStand.class, "DATA_LEFT_LEG_POSE")
  DATA_RIGHT_ARM_POSE = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.decoration.ArmorStand.class, "DATA_RIGHT_ARM_POSE")
  DATA_RIGHT_LEG_POSE = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.decoration.ArmorStand.class, "DATA_RIGHT_LEG_POSE")
  # <<< 엔티티 데이터 칸 상수
  <init>(Lnet/minecraft/world/level/Level;DDD)V -> @hand
  # 서버 같은 이름 원시형 필드(=> server, 몸통 복사 잇기 12-05)
  disabledSlots:I => server read=owner write
  canTick => org.domi.furnace.compat.nms.NmsEntityFields.armorStandCanTick read=owner write
  canMove => org.domi.furnace.compat.nms.NmsEntityFields.armorStandCanMove read=owner write
  lastHit => org.domi.furnace.compat.nms.NmsEntityFields.armorStandLastHit read=owner write
  # 자세·장비 목록·투명(12-22, docs/compat/entity-kind-fields-2026-12-22.md)
  headPose => org.domi.furnace.compat.nms.NmsEntityFields.armorStandHeadPose read=owner write
  bodyPose => org.domi.furnace.compat.nms.NmsEntityFields.armorStandBodyPose read=owner write
  leftArmPose => org.domi.furnace.compat.nms.NmsEntityFields.armorStandLeftArmPose read=owner write
  rightArmPose => org.domi.furnace.compat.nms.NmsEntityFields.armorStandRightArmPose read=owner write
  leftLegPose => org.domi.furnace.compat.nms.NmsEntityFields.armorStandLeftLegPose read=owner write
  rightLegPose => org.domi.furnace.compat.nms.NmsEntityFields.armorStandRightLegPose read=owner write
  handItems => org.domi.furnace.compat.nms.NmsEntityFields.armorStandHandItems read=any
  armorItems => org.domi.furnace.compat.nms.NmsEntityFields.armorStandArmorItems read=any
  noTickPoseDirty => org.domi.furnace.compat.nms.NmsEntityFields.armorStandNoTickPoseDirty read=any write
  noTickEquipmentDirty => org.domi.furnace.compat.nms.NmsEntityServerFields.armorStandNoTickEquipmentDirty read=owner write
  invisible:Z => server read=owner write
class net.minecraft.world.entity.AreaEffectCloud  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  potion => org.domi.furnace.compat.nms.NmsEntityCommonFields.cloudPotion read=owner write
  effects:Ljava/util/List; => org.domi.furnace.compat.nms.NmsEntityCommonFields.cloudEffects read=owner
  fixedColor:Z => server read=owner write
  duration:I => server read=owner write
  <init>(Lnet/minecraft/world/level/Level;DDD)V -> @hand
  # 서버 같은 이름 원시형 필드(=> server, 몸통 복사 잇기 12-05)
  durationOnUse:I => server read=owner write
  radiusPerTick:F => server read=owner write
  waitTime:I => server read=owner write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  ownerUUID:Ljava/util/UUID; => server read=owner write
  radiusOnUse:F => server read=owner write
  reapplicationDelay:I => server read=owner write
  owner => org.domi.furnace.compat.nms.NmsEntityServerFields.areaEffectCloudOwner read=owner write
# 낙타 앉기·서기(FancyNpcs): 서버 낙타가 바닐라 규칙으로, 월드 밖 낙타는 기록·재생
class net.minecraft.world.entity.animal.camel.Camel  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  # >>> 엔티티 데이터 칸 상수(tools/compat/entity-data-spec.py 가 만든다 — 손으로 고치지 않는다)
  DASH = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.animal.camel.Camel.class, "DASH")
  LAST_POSE_CHANGE_TICK = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.animal.camel.Camel.class, "LAST_POSE_CHANGE_TICK")
  # <<< 엔티티 데이터 칸 상수
  sitDown -> @hand write
  standUp -> @hand write
  standUpInstantly -> @hand write
  # 서버 같은 이름 원시형 필드(=> server, 몸통 복사 잇기 12-05)
  dashCooldown:I => server read=owner write
  sitAnimationState => client = new net.minecraft.world.entity.AnimationState()
  sitPoseAnimationState => client = new net.minecraft.world.entity.AnimationState()
  sitUpAnimationState => client = new net.minecraft.world.entity.AnimationState()
  idleAnimationState => client = new net.minecraft.world.entity.AnimationState()
  dashAnimationState => client = new net.minecraft.world.entity.AnimationState()
  idleAnimationTimeout:I => client
# 염소 뿔 달기·떼기(FancyNpcs): 반응 없는 칸 두 번 쓰기
class net.minecraft.world.entity.animal.goat.Goat  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  # >>> 엔티티 데이터 칸 상수(tools/compat/entity-data-spec.py 가 만든다 — 손으로 고치지 않는다)
  DATA_HAS_LEFT_HORN = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.animal.goat.Goat.class, "DATA_HAS_LEFT_HORN")
  DATA_HAS_RIGHT_HORN = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.animal.goat.Goat.class, "DATA_HAS_RIGHT_HORN")
  # <<< 엔티티 데이터 칸 상수
  addHorns -> @hand write
  removeHorns -> @hand write
  isLoweringHead:Z => client
  lowerHeadTick:I => client
# 주인이 있는 엔티티: level() 은 Entity#level 을 다른 반환형으로 부르는 자리(바닐라는 컴파일러가 만든 다리 메서드)
class net.minecraft.world.entity.OwnableEntity
  getOwnerUUID
# 앉은 자세(FancyNpcs 는 이벤트 없는 꼴로 부른다): Paper 처럼 한 인자 꼴은 EntityToggleSitEvent 를 내고, 두 인자 꼴은 고른다. 서버 엔티티가 하고 월드 밖은 기록·재생
class net.minecraft.world.entity.TamableAnimal  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  # >>> 엔티티 데이터 칸 상수(tools/compat/entity-data-spec.py 가 만든다 — 손으로 고치지 않는다)
  DATA_FLAGS_ID = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.TamableAnimal.class, "DATA_FLAGS_ID")
  DATA_OWNERUUID_ID = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.TamableAnimal.class, "DATA_OWNERUUID_ID")
  # <<< 엔티티 데이터 칸 상수
  setInSittingPose(Z)V -> @hand write
  setInSittingPose(ZZ)V -> @hand write
  setTame(Z)V -> @hand write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-06)
  orderedToSit:Z => server read=owner write
class net.minecraft.world.entity.animal.Cat  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  avoidPlayersGoal => org.domi.furnace.compat.nms.NmsMobGoalFields.catAvoidPlayersGoal read=owner write
  lieDownAmount:F => server read=owner write
  lieDownAmountO:F => server read=owner write
  lieDownAmountTail:F => server read=owner write
  lieDownAmountOTail:F => server read=owner write
  relaxStateOneAmount:F => server read=owner write
  relaxStateOneAmountO:F => server read=owner write
  temptGoal => org.domi.furnace.compat.nms.NmsEntityServerFields.catTemptGoal read=owner write
class net.minecraft.world.entity.animal.Fox  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  # >>> 엔티티 데이터 칸 상수(tools/compat/entity-data-spec.py 가 만든다 — 손으로 고치지 않는다)
  DATA_TRUSTED_ID_0 = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.animal.Fox.class, "DATA_TRUSTED_ID_0")
  DATA_TRUSTED_ID_1 = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.animal.Fox.class, "DATA_TRUSTED_ID_1")
  # <<< 엔티티 데이터 칸 상수
  setSitting(Z)V -> @hand write
  setSitting(ZZ)V -> @hand write
  # 서버 같은 이름 원시형 필드(=> server, 몸통 복사 잇기 12-05)
  crouchAmount:F => server read=owner write
  crouchAmountO:F => server read=owner write
  interestedAngle:F => server read=owner write
  interestedAngleO:F => server read=owner write
  ticksSinceEaten:I => server read=owner write
  landTargetGoal => org.domi.furnace.compat.nms.NmsEntityServerFields.foxLandTargetGoal read=owner write
  turtleEggTargetGoal => org.domi.furnace.compat.nms.NmsEntityServerFields.foxTurtleEggTargetGoal read=owner write
  fishTargetGoal => org.domi.furnace.compat.nms.NmsEntityServerFields.foxFishTargetGoal read=owner write
# 걷기 애니메이션 상태의 상위(껍데기 WalkAnimationState 의 Paper 몸통을 쓰고 공개 메서드를 서버 생물에 묶는다)
ref net.minecraft.world.entity.WalkAnimationState
  <init>
  setSpeed
  update
  speed()F
  speed(F)F
  position()F
  position(F)F
  isMoving
ref net.minecraft.network.protocol.game.VecDeltaCodec   # Entity.packetPositionCodec
  <init>()V
