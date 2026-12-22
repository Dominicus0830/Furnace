# 블록 엔티티 종류 계층(영역 1 손 shim 이전). 생성 파일 — tools/compat/gen-nms-block-entities.py. 머리는 잠금 파일, 몸통은 src/shims/java 조각
class net.minecraft.world.level.block.entity.BaseContainerBlockEntity
  lockKey:Lnet/minecraft/world/LockCode; => org.domi.furnace.compat.nms.NmsContainerNameLock.lockKey port write   # 서버 용기의 열쇠 글자(lock)
  name:Lnet/minecraft/network/chat/Component; => org.domi.furnace.compat.nms.NmsContainerNameLock.name port write   # 서버 용기의 이름(customName JSON)
class net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity
  lootableData:Lcom/destroystokyo/paper/loottable/PaperLootableInventoryData; => org.domi.furnace.compat.nms.NmsLootables.blockEntity port   # 다시 채우기 기록 보기(서버 용기에 묶임, 2026-12-22)
class net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-19 — 서버 load 가 Paper loadAdditional 의 짝)
  cookSpeedMultiplier:D => server=FurnaceBlockEntity port write
  # 태우기·굽기 정수(12-20): 서버 화로의 같은 이름 필드 — 서버 틱이 도우미로 나뉘어 짝 증명(FieldProof)이 안 돼 손 대상(NmsBlockEntityInts)
  litTime:I => org.domi.furnace.compat.nms.NmsBlockEntityInts.furnaceLitTime port write
  litDuration:I => org.domi.furnace.compat.nms.NmsBlockEntityInts.furnaceLitDuration port write
  cookingProgress:I => org.domi.furnace.compat.nms.NmsBlockEntityInts.furnaceCookingProgress port write
  cookingTotalTime:I => org.domi.furnace.compat.nms.NmsBlockEntityInts.furnaceCookingTotalTime port write
  dataAccess:Lnet/minecraft/world/inventory/ContainerData; => org.domi.furnace.compat.nms.NmsFurnaceData.dataAccess port   # 창 숫자 4칸 보기(위 네 필드로 읽고 씀)
  fuelCache = null   # 연료 표 늦은 캐시 — Paper 도 처음엔 null, 처음 getFuel 이 짠다
  items:Lnet/minecraft/core/NonNullList; => org.domi.furnace.compat.nms.NmsBlockItems.items port   # 칸 목록 보기(서버 용기로 읽고 씀, 읽기 전용 리다이렉트)
# 화로 창 숫자 칸(12-20): 화로 dataAccess 보기 NmsFurnaceData 가 구현한다
ref net.minecraft.world.inventory.ContainerData
  get
  set
  getCount
class net.minecraft.world.level.block.entity.BannerBlockEntity
  name:Lnet/minecraft/network/chat/Component; => org.domi.furnace.compat.nms.NmsContainerNameLock.bannerName port write   # 서버 배너의 이름(customName JSON)
class net.minecraft.world.level.block.entity.BarrelBlockEntity
  items:Lnet/minecraft/core/NonNullList; => org.domi.furnace.compat.nms.NmsBlockItems.items port   # 칸 목록 보기(서버 용기로 읽고 씀, 읽기 전용 리다이렉트)
class net.minecraft.world.level.block.entity.BeaconBlockEntity
  lastCheckY:I => org.domi.furnace.compat.nms.NmsBlockEntityValues.beaconLastCheckY port write
  effectRange:D => org.domi.furnace.compat.nms.NmsBlockEntityValues.beaconEffectRange port write
  levels:I => org.domi.furnace.compat.nms.NmsBlockEntityInts.beaconLevels port write   # 서버 블록 엔티티의 같은 이름 정수 필드
  name:Lnet/minecraft/network/chat/Component; => org.domi.furnace.compat.nms.NmsContainerNameLock.beaconName port write   # 서버 신호기의 이름(customName JSON)
  lockKey:Lnet/minecraft/world/LockCode; => org.domi.furnace.compat.nms.NmsContainerNameLock.beaconLockKey port write   # 서버 신호기의 열쇠 글자(lock)
class net.minecraft.world.level.block.entity.BedBlockEntity
class net.minecraft.world.level.block.entity.BeehiveBlockEntity
  IGNORED_BEE_TAGS = org.domi.furnace.compat.nms.NmsBeehive.ignoredBeeTags()
  # 담긴 벌·꽃 위치(12-20): 서버 벌 목록의 살아 있는 보기(원소는 서버 벌에 묶인 BeeData), 꽃 위치는 서버 값
  stored:Ljava/util/List; => org.domi.furnace.compat.nms.NmsBeehive.stored port write
  maxBees:I => org.domi.furnace.compat.nms.NmsBlockEntityInts.beehiveMaxBees port write   # Paper 추가 칸(Bukkit.MaxEntities) — 서버 벌집의 같은 이름 필드(서버 설정 메서드도 써서 짝 증명 대신 손 대상)
  savedFlowerPos:Lnet/minecraft/core/BlockPos; => org.domi.furnace.compat.nms.NmsBeehive.savedFlowerPos port write
# 담긴 벌 하나(Paper BeeData — 나가기 칸 exitTickCounter 는 Paper 추가): 서버 BeeData 에 묶인 할당 보기(NmsBeehive)
ref net.minecraft.world.level.block.entity.BeehiveBlockEntity$BeeData
  occupant:Lnet/minecraft/world/level/block/entity/BeehiveBlockEntity$Occupant; => bound port
  ticksInHive:I => bound port write
  exitTickCounter:I => bound port write
# 벌 레코드(Paper 코덱으로 서버 저장 꼴과 오간다 — NmsBeeCodecs)
ref net.minecraft.world.level.block.entity.BeehiveBlockEntity$Occupant
  CODEC
class net.minecraft.world.level.block.entity.BellBlockEntity
  ticks:I => org.domi.furnace.compat.nms.NmsBlockEntityValues.bellTicks port write
  clickDirection:Lnet/minecraft/core/Direction; => org.domi.furnace.compat.nms.NmsBlockEntityValues.bellClickDirection port write
  shaking:Z => org.domi.furnace.compat.nms.NmsBlockEntityValues.bellShaking port write
  resonating:Z => org.domi.furnace.compat.nms.NmsBlockEntityValues.bellResonating port write
  resonationTicks:I => org.domi.furnace.compat.nms.NmsBlockEntityValues.bellResonationTicks port write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-19 — 서버 load 가 Paper loadAdditional 의 짝)
  lastRingTimestamp:J => server port write
class net.minecraft.world.level.block.entity.BlastFurnaceBlockEntity
class net.minecraft.world.level.block.entity.BrewingStandBlockEntity
  brewTime:I => org.domi.furnace.compat.nms.NmsBlockEntityValues.brewingBrewTime port write
  fuel:I => org.domi.furnace.compat.nms.NmsBlockEntityValues.brewingFuel port write
  recipeBrewTime:I => org.domi.furnace.compat.nms.NmsBlockEntityValues.brewingRecipeBrewTime port write
  items:Lnet/minecraft/core/NonNullList; => org.domi.furnace.compat.nms.NmsBlockItems.items port   # 칸 목록 보기(서버 용기로 읽고 씀, 읽기 전용 리다이렉트)
class net.minecraft.world.level.block.entity.BrushableBlockEntity
  brushCount:I => org.domi.furnace.compat.nms.NmsBlockEntityValues.brushableBrushCount port write
  hitDirection:Lnet/minecraft/core/Direction; => org.domi.furnace.compat.nms.NmsBlockEntityValues.brushableHitDirection port write
  brushCountResetsAtTick:J => org.domi.furnace.compat.nms.NmsBlockEntityValues.brushableBrushCountResetsAtTick port write
  coolDownEndsAtTick:J => org.domi.furnace.compat.nms.NmsBlockEntityValues.brushableCoolDownEndsAtTick port write
  lootTableSeed:J => org.domi.furnace.compat.nms.NmsBlockEntityValues.brushableLootTableSeed port write
class net.minecraft.world.level.block.entity.SculkSensorBlockEntity
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-19 — 서버 load 가 Paper loadAdditional 의 짝)
  lastVibrationFrequency:I => server port write
  rangeOverride:Ljava/lang/Integer; => org.domi.furnace.compat.nms.NmsBlockEntityValues.sculkRangeOverride port write   # 서버 스컬크 감지체의 듣는 범위 덮어쓰기
class net.minecraft.world.level.block.entity.CalibratedSculkSensorBlockEntity
class net.minecraft.world.level.block.entity.CampfireBlockEntity
class net.minecraft.world.level.block.entity.ChestBlockEntity
  items:Lnet/minecraft/core/NonNullList; => org.domi.furnace.compat.nms.NmsBlockItems.items port   # 칸 목록 보기(서버 용기로 읽고 씀, 읽기 전용 리다이렉트)
class net.minecraft.world.level.block.entity.TrappedChestBlockEntity
class net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity
  lastInteractedSlot:I => org.domi.furnace.compat.nms.NmsBlockEntityInts.bookshelfSlot port write   # 서버 블록 엔티티의 같은 이름 정수 필드
  items:Lnet/minecraft/core/NonNullList; => org.domi.furnace.compat.nms.NmsBlockItems.items port   # 칸 목록 보기(서버 용기로 읽고 씀, 읽기 전용 리다이렉트)
class net.minecraft.world.level.block.entity.CommandBlockEntity
  auto:Z => org.domi.furnace.compat.nms.NmsBlockEntityValues.commandBlockAuto port write
  conditionMet:Z => org.domi.furnace.compat.nms.NmsBlockEntityValues.commandBlockConditionMet port write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-19 — 서버 load 가 Paper loadAdditional 의 짝)
  powered:Z => server port write
  # 명령 블록 상태(getCommandBlock — 블록 엔티티마다 같은 보기 NmsLinkedCommandBlock, 서버 명령 블록에 묶임, 2026-12-21)
  commandBlock:Lnet/minecraft/world/level/BaseCommandBlock; => org.domi.furnace.compat.nms.NmsCommandBlocks.block port
class net.minecraft.world.level.block.entity.CommandBlockEntity$Mode
  SEQUENCE
  AUTO
  REDSTONE
class net.minecraft.world.level.block.entity.ComparatorBlockEntity
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-19 — 서버 load 가 Paper loadAdditional 의 짝)
  output:I => server port write
class net.minecraft.world.level.block.entity.ConduitBlockEntity
  tickCount:I => org.domi.furnace.compat.nms.NmsBlockEntityValues.conduitTickCount port write
  isActive:Z => org.domi.furnace.compat.nms.NmsBlockEntityValues.conduitIsActive port write
  isHunting:Z => org.domi.furnace.compat.nms.NmsBlockEntityValues.conduitIsHunting port write
  nextAmbientSoundActivation:J => org.domi.furnace.compat.nms.NmsBlockEntityValues.conduitNextAmbientSoundActivation port write
class net.minecraft.world.level.block.entity.CrafterBlockEntity
  craftingTicksRemaining:I => org.domi.furnace.compat.nms.NmsBlockEntityInts.crafterTicks port write   # 서버 블록 엔티티의 같은 이름 정수 필드
  items:Lnet/minecraft/core/NonNullList; => org.domi.furnace.compat.nms.NmsBlockItems.items port   # 칸 목록 보기(서버 용기로 읽고 씀, 읽기 전용 리다이렉트)
  containerData:Lnet/minecraft/world/inventory/ContainerData; => org.domi.furnace.compat.nms.NmsBlockEntityValues.crafterData port   # 칸 잠금·신호 10칸(서버 조합기)
class net.minecraft.world.level.block.entity.DaylightDetectorBlockEntity
class net.minecraft.world.level.block.entity.DecoratedPotBlockEntity
class net.minecraft.world.level.block.entity.DispenserBlockEntity
  items:Lnet/minecraft/core/NonNullList; => org.domi.furnace.compat.nms.NmsBlockItems.items port   # 칸 목록 보기(서버 용기로 읽고 씀, 읽기 전용 리다이렉트)
class net.minecraft.world.level.block.entity.DropperBlockEntity
class net.minecraft.world.level.block.entity.EnchantingTableBlockEntity
class net.minecraft.world.level.block.entity.EnderChestBlockEntity
class net.minecraft.world.level.block.entity.TheEndPortalBlockEntity
class net.minecraft.world.level.block.entity.TheEndGatewayBlockEntity
class net.minecraft.world.level.block.entity.FurnaceBlockEntity
class net.minecraft.world.level.block.entity.SmokerBlockEntity
class net.minecraft.world.level.block.entity.SignBlockEntity
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-19 — 서버 load 가 Paper loadAdditional 의 짝)
  playerWhoMayEdit:Ljava/util/UUID; => server port write
  frontText:Lnet/minecraft/world/level/block/entity/SignText; => org.domi.furnace.compat.nms.NmsSignTexts.frontText port write   # 서버 표지판 앞면(저장 꼴 NBT 로, 12-20)
  backText:Lnet/minecraft/world/level/block/entity/SignText; => org.domi.furnace.compat.nms.NmsSignTexts.backText port write   # 서버 표지판 뒷면
  isWaxed:Z => org.domi.furnace.compat.nms.NmsSignTexts.waxed port write   # 서버 표지판 밀랍
class net.minecraft.world.level.block.entity.HangingSignBlockEntity
class net.minecraft.world.level.block.entity.HopperBlockEntity
  tickedGameTime:J => org.domi.furnace.compat.nms.NmsBlockEntityValues.hopperTickedGameTime port write
  cooldownTime:I => org.domi.furnace.compat.nms.NmsBlockEntityInts.hopperCooldown port write   # 서버 블록 엔티티의 같은 이름 정수 필드
  items:Lnet/minecraft/core/NonNullList; => org.domi.furnace.compat.nms.NmsBlockItems.items port   # 칸 목록 보기(서버 용기로 읽고 씀, 읽기 전용 리다이렉트)
class net.minecraft.world.level.block.entity.JukeboxBlockEntity
class net.minecraft.world.level.block.entity.LecternBlockEntity
  page:I => org.domi.furnace.compat.nms.NmsBlockEntityValues.lecternPage port write
  pageCount:I => org.domi.furnace.compat.nms.NmsBlockEntityValues.lecternPageCount port write
  book:Lnet/minecraft/world/item/ItemStack; => org.domi.furnace.compat.nms.NmsLecternBook.book port   # 서버 독서대 책 읽기(읽기 전용 리다이렉트)
class net.minecraft.world.level.block.piston.PistonMovingBlockEntity
  progress:F => org.domi.furnace.compat.nms.NmsBlockEntityValues.pistonProgress port write
  direction:Lnet/minecraft/core/Direction; => org.domi.furnace.compat.nms.NmsBlockEntityValues.pistonDirection port write
  movedState:Lnet/minecraft/world/level/block/state/BlockState; => org.domi.furnace.compat.nms.NmsBlockEntityValues.pistonMovedState port write
  progressO:F => org.domi.furnace.compat.nms.NmsBlockEntityValues.pistonProgressO port write
  extending:Z => org.domi.furnace.compat.nms.NmsBlockEntityValues.pistonExtending port write
  isSourcePiston:Z => org.domi.furnace.compat.nms.NmsBlockEntityValues.pistonIsSourcePiston port write
  lastTicked:J => org.domi.furnace.compat.nms.NmsBlockEntityValues.pistonLastTicked port write
  deathTicks:I => org.domi.furnace.compat.nms.NmsBlockEntityValues.pistonDeathTicks port write
class net.minecraft.world.level.block.entity.SculkCatalystBlockEntity
class net.minecraft.world.level.block.entity.SculkShriekerBlockEntity
  warningLevel:I => org.domi.furnace.compat.nms.NmsBlockEntityValues.shriekerWarningLevel port write
class net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity
  progress:F => org.domi.furnace.compat.nms.NmsBlockEntityValues.shulkerProgress port write
  progressOld:F => org.domi.furnace.compat.nms.NmsBlockEntityValues.shulkerProgressOld port write
  openCount:I => org.domi.furnace.compat.nms.NmsBlockEntityValues.shulkerOpenCount port write
  animationStatus => org.domi.furnace.compat.nms.NmsBlockEntityValues.shulkerAnimationStatus port write
  itemStacks:Lnet/minecraft/core/NonNullList; => org.domi.furnace.compat.nms.NmsBlockItems.items port   # 칸 목록 보기(서버 용기로 읽고 씀, 읽기 전용 리다이렉트)
class net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity$AnimationStatus
  CLOSED
  OPENING
  OPENED
  CLOSING
class net.minecraft.world.level.block.entity.SkullBlockEntity
  customName:Lnet/minecraft/network/chat/Component; => org.domi.furnace.compat.nms.NmsContainerNameLock.skullName port write   # 서버 머리의 이름(customName JSON)
class net.minecraft.world.level.block.entity.SpawnerBlockEntity
  getSpawner -> @hand read=any   # 스포너 보기(NmsLinkedSpawner — 월드에 놓이면 서버 스포너, 월드 밖은 자기 내용, 2026-12-20)
class net.minecraft.world.level.block.entity.StructureBlockEntity
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-19 — 서버 load 가 Paper loadAdditional 의 짝)
  powered:Z => server port write
  # 값 필드(손 대상 — 서버 구조 블록 엔티티의 같은 값을 shim 값으로 오간다, 12-19)
  structureSize:Lnet/minecraft/core/Vec3i; => org.domi.furnace.compat.nms.NmsStructureBlockFields.structureSize port write
  structurePos:Lnet/minecraft/core/BlockPos; => org.domi.furnace.compat.nms.NmsStructureBlockFields.structurePos port write
  structureName:Lnet/minecraft/resources/ResourceLocation; => org.domi.furnace.compat.nms.NmsStructureBlockFields.structureName port write
  author:Ljava/lang/String; => org.domi.furnace.compat.nms.NmsStructureBlockFields.author port write
  metaData:Ljava/lang/String; => org.domi.furnace.compat.nms.NmsStructureBlockFields.metaData port write
  mode:Lnet/minecraft/world/level/block/state/properties/StructureMode; => org.domi.furnace.compat.nms.NmsStructureBlockFields.mode port write
  rotation:Lnet/minecraft/world/level/block/Rotation; => org.domi.furnace.compat.nms.NmsStructureBlockFields.rotation port write
class net.minecraft.world.level.block.entity.StructureBlockEntity$UpdateType
  UPDATE_DATA
  SAVE_AREA
  LOAD_AREA
  SCAN_AREA
class net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity
  trialSpawner:Lnet/minecraft/world/level/block/entity/trialspawner/TrialSpawner; => org.domi.furnace.compat.nms.NmsTrialSpawners.trialSpawner port   # 서버 시련 스포너에 묶인 보기(12-20 1단계)
# 시련 스포너(12-20 1단계, 설계 docs/compat/trial-spawner-bridge-2026-12-20.md): 묶인 보기는 정수·참거짓 필드를 서버 시련 스포너에서 읽고 쓴다
class net.minecraft.world.level.block.entity.trialspawner.TrialSpawner
  requiredPlayerRange:I => bound port write
  targetCooldownLength:I => bound port write
  isOminous:Z => bound port write
  overridePeacefulAndMobSpawnRule:Z => bound port write
  normalConfig:Lnet/minecraft/world/level/block/entity/trialspawner/TrialSpawnerConfig; => bound port write   # 2단계: 서버 설정 저장 꼴 ↔ Paper 코덱 레코드
  ominousConfig:Lnet/minecraft/world/level/block/entity/trialspawner/TrialSpawnerConfig; => bound port write
  data:Lnet/minecraft/world/level/block/entity/trialspawner/TrialSpawnerData; => bound port   # 3단계: 서버 데이터에 묶인 할당 보기(늘 같은 객체)
  stateAccessor:Lnet/minecraft/world/level/block/entity/trialspawner/TrialSpawner$StateAccessor; => bound port   # 4단계: 블록 엔티티 보기 자신
  playerDetector:Lnet/minecraft/world/level/block/entity/trialspawner/PlayerDetector; => bound port write   # 서버 두 감지 ↔ 같은 이름 Paper 상수
  entitySelector:Lnet/minecraft/world/level/block/entity/trialspawner/PlayerDetector$EntitySelector; => bound port   # Paper 가 늘 넘기는 SELECT_FROM_LEVEL
# 시련 스포너 데이터(3단계): 시각·개수는 서버 필드, 집합은 살아 있는 UUID 집합 보기, Optional 칸은 코덱·이름 변환(NmsTrialSpawners.DataHandle)
ref net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerData
  cooldownEndsAt:J => bound port write
  nextMobSpawnsAt:J => bound port write
  totalMobsSpawned:I => bound port write
  detectedPlayers:Ljava/util/Set; => bound port
  currentMobs:Ljava/util/Set; => bound port
  nextSpawnData:Ljava/util/Optional; => bound port write
  ejectingLootTable:Ljava/util/Optional; => bound port write
  # 서버가 쓰지 않는 칸(클라이언트 회전·표시 몹)과 나눠 줄 아이템 늦은 캐시는 보기 자기 필드(Paper 처음 값 0·null, 캐시는 위치 시드라 같은 값)
  displayEntity:Lnet/minecraft/world/entity/Entity;
  dispensing:Lnet/minecraft/util/random/SimpleWeightedRandomList;
  spin:D
  oSpin:D
# 시련 스포너 플레이어 감지·엔티티 고르기(4단계): 상수는 전체 껍데기의 Paper 값(NmsTrialSpawners 가 반사로 읽는다)
ref net.minecraft.world.level.block.entity.trialspawner.PlayerDetector
ref net.minecraft.world.level.block.entity.trialspawner.PlayerDetector$EntitySelector
# 시련 스포너 설정 레코드(2단계): Paper 코덱으로 서버 저장 꼴과 오간다(NmsTrialCodecs)
ref net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerConfig
  CODEC
class net.minecraft.world.level.block.entity.vault.VaultBlockEntity
# 표지판 면 값(불변, 12-20): Paper 껍데기가 이긴다 — 표지판 필드 리다이렉트의 형식
ref net.minecraft.world.level.block.entity.SignText
  <init>()V
  <init>([Lnet/minecraft/network/chat/Component;[Lnet/minecraft/network/chat/Component;Lnet/minecraft/world/item/DyeColor;Z)V
  getMessages
  getColor
  hasGlowingText()Z
