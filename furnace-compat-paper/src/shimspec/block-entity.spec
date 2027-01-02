# 블록 엔티티 종류 계층(영역 1 손 shim 이전). 생성 파일 — tools/compat/gen-nms-block-entities.py. 머리는 잠금 파일, 몸통은 src/shims/java 조각
class net.minecraft.world.level.block.entity.BaseContainerBlockEntity
  lockKey:Lnet/minecraft/world/LockCode; => org.domi.furnace.compat.nms.NmsContainerNameLock.lockKey port write   # 서버 용기의 열쇠 글자(lock)
  name:Lnet/minecraft/network/chat/Component; => org.domi.furnace.compat.nms.NmsContainerNameLock.name port write   # 서버 용기의 이름(customName JSON)
class net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity
  lootTable:Lnet/minecraft/resources/ResourceKey; => org.domi.furnace.compat.nms.NmsBlockLoot.table port write   # 아직 안 푼 전리품 표(12-22 안쪽 상태)
  lootTableSeed:J => org.domi.furnace.compat.nms.NmsBlockLoot.seed port write
  lootableData:Lcom/destroystokyo/paper/loottable/PaperLootableInventoryData; => org.domi.furnace.compat.nms.NmsLootables.blockEntity port   # 다시 채우기 기록 보기(서버 용기에 묶임, 2026-12-22)
class net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity
  # 쓴 레시피·레시피 찾개(12-22 안쪽 상태)
  recipesUsed:Lit/unimi/dsi/fastutil/objects/Reference2IntOpenHashMap; => org.domi.furnace.compat.nms.NmsRecipesUsed.of port   # 서버 표의 살아 있는 보기
  quickCheck:Lnet/minecraft/world/item/crafting/RecipeManager$CachedCheck; => org.domi.furnace.compat.nms.NmsBlockEntityMisc.furnaceCheck port
  recipeType:Lnet/minecraft/world/item/crafting/RecipeType; => org.domi.furnace.compat.nms.NmsBlockEntityMisc.furnaceRecipes port
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-19 — 서버 load 가 Paper loadAdditional 의 짝)
  cookSpeedMultiplier:D => server=FurnaceBlockEntity port write
  # 태우기·굽기 정수(12-20): 서버 화로의 같은 이름 필드 — 서버 틱이 도우미로 나뉘어 짝 증명(FieldProof)이 안 돼 손 대상(NmsBlockEntityInts)
  litTimeRemaining:I => org.domi.furnace.compat.nms.NmsBlockEntityInts.furnaceLitTime port write
  litTotalTime:I => org.domi.furnace.compat.nms.NmsBlockEntityInts.furnaceLitDuration port write
  cookingTimer:I => org.domi.furnace.compat.nms.NmsBlockEntityInts.furnaceCookingProgress port write
  cookingTotalTime:I => org.domi.furnace.compat.nms.NmsBlockEntityInts.furnaceCookingTotalTime port write
  dataAccess:Lnet/minecraft/world/inventory/ContainerData; => org.domi.furnace.compat.nms.NmsFurnaceData.dataAccess port   # 창 숫자 4칸 보기(위 네 필드로 읽고 씀)
  items:Lnet/minecraft/core/NonNullList; => org.domi.furnace.compat.nms.NmsBlockItems.items port write   # 칸 목록 보기(대입은 값만 옮겨 담는다, 12-22)
# 화로 창 숫자 칸(12-20): 화로 dataAccess 보기 NmsFurnaceData 가 구현한다
ref net.minecraft.world.inventory.ContainerData
  get
  set
  getCount
class net.minecraft.world.level.block.entity.BannerBlockEntity
  patterns:Lnet/minecraft/world/level/block/entity/BannerPatternLayers; => org.domi.furnace.compat.nms.NmsHeadsAndBanners.patterns port write   # 서버 무늬(저장 꼴 ↔ Paper 코덱, 12-22)
  baseColor:Lnet/minecraft/world/item/DyeColor; => org.domi.furnace.compat.nms.NmsHeadsAndBanners.bannerBase port write   # 만들 때 블록 색 — 서버 동작에 안 쓰는 값
  serialisingForNetwork:Ljava/lang/ThreadLocal; => org.domi.furnace.compat.nms.NmsHeadsAndBanners.serialisingForNetwork port
  name:Lnet/minecraft/network/chat/Component; => org.domi.furnace.compat.nms.NmsContainerNameLock.bannerName port write   # 서버 배너의 이름(customName JSON)
class net.minecraft.world.level.block.entity.BarrelBlockEntity
  openersCounter:Lnet/minecraft/world/level/block/entity/ContainerOpenersCounter; => org.domi.furnace.compat.nms.NmsBlockEntityParts.barrelOpeners port   # 여는 사람 수(서버 값에 묶인 Paper 세개, 12-22 2차)
  items:Lnet/minecraft/core/NonNullList; => org.domi.furnace.compat.nms.NmsBlockItems.items port write   # 칸 목록 보기(대입은 값만 옮겨 담는다, 12-22)
ref net.minecraft.world.level.block.entity.BeaconBeamOwner$Section
  <init>(I)V
  increaseHeight
# 블록 엔티티 틱(12-23): 플러그인이 부르는 틱·틱커는 서버 블록 엔티티의 틱을 그 칸의 주인 스레드에서 한 번 돌린다(광선 훑기·효과·이벤트는 서버 몫)
ref net.minecraft.world.level.block.entity.BlockEntityTicker
  tick(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/entity/BlockEntity;)V
class net.minecraft.world.level.block.TrialSpawnerBlock
  getTicker -> org.domi.furnace.compat.nms.NmsBlockEntityTicks.trialSpawnerTicker read=any
class net.minecraft.world.level.block.entity.BeaconBlockEntity
  tick(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/entity/BeaconBlockEntity;)V -> org.domi.furnace.compat.nms.NmsBlockEntityTicks.beacon read=any   # 스레드 규칙은 블록 엔티티 쓰기 경로가 본다
  beamSections:Ljava/util/List; => org.domi.furnace.compat.nms.NmsBeaconBeams.sections pure   # 색 구간은 서버에 없어 물을 때 블록을 훑는다
  dataAccess:Lnet/minecraft/world/inventory/ContainerData; => org.domi.furnace.compat.nms.NmsBlockEntityParts.beaconData port   # 창 숫자(12-22 2차)
  primaryPower:Lnet/minecraft/core/Holder; => org.domi.furnace.compat.nms.NmsBlockEntityMisc.primary port write   # 서버 신호기 효과(12-22)
  secondaryPower:Lnet/minecraft/core/Holder; => org.domi.furnace.compat.nms.NmsBlockEntityMisc.secondary port write
  lastCheckY:I => org.domi.furnace.compat.nms.NmsBlockEntityValues.beaconLastCheckY port write
  effectRange:D => org.domi.furnace.compat.nms.NmsBlockEntityValues.beaconEffectRange port write
  levels:I => org.domi.furnace.compat.nms.NmsBlockEntityInts.beaconLevels port write   # 서버 블록 엔티티의 같은 이름 정수 필드
  name:Lnet/minecraft/network/chat/Component; => org.domi.furnace.compat.nms.NmsContainerNameLock.beaconName port write   # 서버 신호기의 이름(customName JSON)
  lockKey:Lnet/minecraft/world/LockCode; => org.domi.furnace.compat.nms.NmsContainerNameLock.beaconLockKey port write   # 서버 신호기의 열쇠 글자(lock)
class net.minecraft.world.level.block.entity.BedBlockEntity
  color:Lnet/minecraft/world/item/DyeColor; => org.domi.furnace.compat.nms.NmsHeadsAndBanners.bed port write-final   # 만들 때 블록 색(12-22)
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
  nearbyEntities:Ljava/util/List; => org.domi.furnace.compat.nms.NmsBlockEntityParts.bellNearby port write   # 모은 주변 생물(12-22 2차)
  ticks:I => org.domi.furnace.compat.nms.NmsBlockEntityValues.bellTicks port write
  clickDirection:Lnet/minecraft/core/Direction; => org.domi.furnace.compat.nms.NmsBlockEntityValues.bellClickDirection port write
  shaking:Z => org.domi.furnace.compat.nms.NmsBlockEntityValues.bellShaking port write
  resonating:Z => org.domi.furnace.compat.nms.NmsBlockEntityValues.bellResonating port write
  resonationTicks:I => org.domi.furnace.compat.nms.NmsBlockEntityValues.bellResonationTicks port write
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-19 — 서버 load 가 Paper loadAdditional 의 짝)
  lastRingTimestamp:J => server port write
class net.minecraft.world.level.block.entity.BlastFurnaceBlockEntity
class net.minecraft.world.level.block.entity.BrewingStandBlockEntity
  ingredient:Lnet/minecraft/world/item/Item; => org.domi.furnace.compat.nms.NmsBlockEntityParts.ingredient port write   # 양조 재료·병 자리·창 숫자(12-22 2차)
  lastPotionCount:[Z => org.domi.furnace.compat.nms.NmsBlockEntityParts.lastPotionCount port write
  dataAccess:Lnet/minecraft/world/inventory/ContainerData; => org.domi.furnace.compat.nms.NmsBlockEntityParts.brewingData port
  brewTime:I => org.domi.furnace.compat.nms.NmsBlockEntityValues.brewingBrewTime port write
  fuel:I => org.domi.furnace.compat.nms.NmsBlockEntityValues.brewingFuel port write
  recipeBrewTime:I => org.domi.furnace.compat.nms.NmsBlockEntityValues.brewingRecipeBrewTime port write
  items:Lnet/minecraft/core/NonNullList; => org.domi.furnace.compat.nms.NmsBlockItems.items port write   # 칸 목록 보기(대입은 값만 옮겨 담는다, 12-22)
class net.minecraft.world.level.block.entity.BrushableBlockEntity
  item:Lnet/minecraft/world/item/ItemStack; => org.domi.furnace.compat.nms.NmsBlockEntityItems.brushable port write   # 묻힌 아이템(서버 값에 묶인 스택, 12-22)
  lootTable:Lnet/minecraft/resources/ResourceKey; => org.domi.furnace.compat.nms.NmsBlockLoot.brushable port write
  brushCount:I => org.domi.furnace.compat.nms.NmsBlockEntityValues.brushableBrushCount port write
  hitDirection:Lnet/minecraft/core/Direction; => org.domi.furnace.compat.nms.NmsBlockEntityValues.brushableHitDirection port write
  brushCountResetsAtTick:J => org.domi.furnace.compat.nms.NmsBlockEntityValues.brushableBrushCountResetsAtTick port write
  coolDownEndsAtTick:J => org.domi.furnace.compat.nms.NmsBlockEntityValues.brushableCoolDownEndsAtTick port write
  lootTableSeed:J => org.domi.furnace.compat.nms.NmsBlockEntityValues.brushableLootTableSeed port write
class net.minecraft.world.level.block.entity.SculkSensorBlockEntity
  vibrationData:Lnet/minecraft/world/level/gameevent/vibrations/VibrationSystem$Data; => org.domi.furnace.compat.nms.NmsBlockEntityParts.vibrationData port write   # 진동 자료(서버 값에 묶인 보기)·듣개·사용자(12-22 2차)
  vibrationListener:Lnet/minecraft/world/level/gameevent/vibrations/VibrationSystem$Listener; => org.domi.furnace.compat.nms.NmsBlockEntityParts.vibrationListener port
  vibrationUser:Lnet/minecraft/world/level/gameevent/vibrations/VibrationSystem$User; => org.domi.furnace.compat.nms.NmsBlockEntityParts.sensorUser port
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-19 — 서버 load 가 Paper loadAdditional 의 짝)
  lastVibrationFrequency:I => server port write
  rangeOverride:Ljava/lang/Integer; => org.domi.furnace.compat.nms.NmsBlockEntityValues.sculkRangeOverride port write   # 서버 스컬크 감지체의 듣는 범위 덮어쓰기
class net.minecraft.world.level.block.entity.CalibratedSculkSensorBlockEntity
class net.minecraft.world.level.block.entity.CampfireBlockEntity
  # 음식 네 칸과 굽는 시각(12-22): 목록은 살아 있는 보기, 배열은 주인 스레드에서 서버 배열 그대로
  items:Lnet/minecraft/core/NonNullList; => org.domi.furnace.compat.nms.NmsBlockEntityItems.campfire port
  cookingProgress:[I => org.domi.furnace.compat.nms.NmsCampfires.progress port
  cookingTime:[I => org.domi.furnace.compat.nms.NmsCampfires.time port
  stopCooking:[Z => org.domi.furnace.compat.nms.NmsCampfires.stop port
class net.minecraft.world.level.block.entity.ChestBlockEntity
  openersCounter:Lnet/minecraft/world/level/block/entity/ContainerOpenersCounter; => org.domi.furnace.compat.nms.NmsBlockEntityParts.chestOpeners port   # 여는 사람 수와 뚜껑(12-22 2차)
  chestLidController:Lnet/minecraft/world/level/block/entity/ChestLidController; => org.domi.furnace.compat.nms.NmsBlockEntityParts.lid port
  items:Lnet/minecraft/core/NonNullList; => org.domi.furnace.compat.nms.NmsBlockItems.items port write   # 칸 목록 보기(대입은 값만 옮겨 담는다, 12-22)
class net.minecraft.world.level.block.entity.TrappedChestBlockEntity
class net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity
  lastInteractedSlot:I => org.domi.furnace.compat.nms.NmsBlockEntityInts.bookshelfSlot port write   # 서버 블록 엔티티의 같은 이름 정수 필드
  items:Lnet/minecraft/core/NonNullList; => org.domi.furnace.compat.nms.NmsBlockItems.items port   # 칸 목록 보기(바닐라 final — 대입 없음)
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
  destroyTarget:Lnet/minecraft/world/entity/EntityReference; => org.domi.furnace.compat.nms.NmsBlockEntityMisc.conduitTarget port write   # 공격하는 생물(서버는 UUID)
  effectBlocks:Ljava/util/List; => org.domi.furnace.compat.nms.NmsBlockEntityMisc.effectBlocks port   # 틀 칸 목록 보기(12-22)
  activeRotation:F   # 클라이언트 회전 — 서버는 안 쓴다(Paper 처음 값 0)
  tickCount:I => org.domi.furnace.compat.nms.NmsBlockEntityValues.conduitTickCount port write
  isActive:Z => org.domi.furnace.compat.nms.NmsBlockEntityValues.conduitIsActive port write
  isHunting:Z => org.domi.furnace.compat.nms.NmsBlockEntityValues.conduitIsHunting port write
  nextAmbientSoundActivation:J => org.domi.furnace.compat.nms.NmsBlockEntityValues.conduitNextAmbientSoundActivation port write
class net.minecraft.world.level.block.entity.CrafterBlockEntity
  craftingTicksRemaining:I => org.domi.furnace.compat.nms.NmsBlockEntityInts.crafterTicks port write   # 서버 블록 엔티티의 같은 이름 정수 필드
  items:Lnet/minecraft/core/NonNullList; => org.domi.furnace.compat.nms.NmsBlockItems.items port write   # 칸 목록 보기(대입은 값만 옮겨 담는다, 12-22)
  containerData:Lnet/minecraft/world/inventory/ContainerData; => org.domi.furnace.compat.nms.NmsBlockEntityValues.crafterData port   # 칸 잠금·신호 10칸(서버 조합기)
class net.minecraft.world.level.block.entity.CreakingHeartBlockEntity   # 저장하지 않는 값 — 월드 밖에서는 그 객체의 값
  creakingInfo => org.domi.furnace.compat.nms.NmsCreakingHeart.creakingInfo port write
  ticksExisted:J => org.domi.furnace.compat.nms.NmsCreakingHeart.ticksExisted port write
  ticker:I => org.domi.furnace.compat.nms.NmsCreakingHeart.ticker port write
  emitter:I => org.domi.furnace.compat.nms.NmsCreakingHeart.emitter port write
  emitterTarget => org.domi.furnace.compat.nms.NmsCreakingHeart.emitterTarget port write
  outputSignal:I => org.domi.furnace.compat.nms.NmsCreakingHeart.outputSignal port write
class net.minecraft.world.level.block.entity.DaylightDetectorBlockEntity
class net.minecraft.world.level.block.entity.DecoratedPotBlockEntity
  decorations:Lnet/minecraft/world/level/block/entity/PotDecorations; => org.domi.furnace.compat.nms.NmsBlockEntityMisc.decorations port write   # 서버 장식 넷(12-22)
  item:Lnet/minecraft/world/item/ItemStack; => org.domi.furnace.compat.nms.NmsBlockEntityItems.pot port write   # 담긴 아이템(전리품 표를 풀지 않는 날것)
  lootTable:Lnet/minecraft/resources/ResourceKey; => org.domi.furnace.compat.nms.NmsBlockLoot.table port write
  lootTableSeed:J => org.domi.furnace.compat.nms.NmsBlockLoot.seed port write
  wobbleStartedAtTick:J => org.domi.furnace.compat.nms.NmsBlockEntityMisc.wobbleStart port write
  lastWobbleStyle:Lnet/minecraft/world/level/block/entity/DecoratedPotBlockEntity$WobbleStyle; => org.domi.furnace.compat.nms.NmsBlockEntityMisc.wobbleStyle port write
class net.minecraft.world.level.block.entity.DecoratedPotBlockEntity$WobbleStyle
  POSITIVE
  NEGATIVE
class net.minecraft.world.level.block.entity.DispenserBlockEntity
  items:Lnet/minecraft/core/NonNullList; => org.domi.furnace.compat.nms.NmsBlockItems.items port write   # 칸 목록 보기(대입은 값만 옮겨 담는다, 12-22)
class net.minecraft.world.level.block.entity.DropperBlockEntity
class net.minecraft.world.level.block.entity.EnchantingTableBlockEntity
  name:Lnet/minecraft/network/chat/Component; => org.domi.furnace.compat.nms.NmsContainerNameLock.enchantingName port write   # 월드 밖은 저장 꼴 CustomName
  # 책 움직임(클라이언트만 — Paper 서버도 처음 값 0 그대로)
  time:I
  flip:F
  oFlip:F
  flipT:F
  flipA:F
  open:F
  oOpen:F
  rot:F
  oRot:F
  tRot:F
class net.minecraft.world.level.block.entity.EnderChestBlockEntity
  openersCounter:Lnet/minecraft/world/level/block/entity/ContainerOpenersCounter; => org.domi.furnace.compat.nms.NmsBlockEntityParts.enderChestOpeners port   # 여는 사람 수와 뚜껑(12-22 2차)
  chestLidController:Lnet/minecraft/world/level/block/entity/ChestLidController; => org.domi.furnace.compat.nms.NmsBlockEntityParts.lid port
class net.minecraft.world.level.block.entity.TheEndPortalBlockEntity
class net.minecraft.world.level.block.entity.TheEndGatewayBlockEntity
  # 서버 관문의 값(12-22)
  age:J => org.domi.furnace.compat.nms.NmsJigsaws.gatewayAge port write
  teleportCooldown:I => org.domi.furnace.compat.nms.NmsJigsaws.gatewayCooldown port write
  exitPortal:Lnet/minecraft/core/BlockPos; => org.domi.furnace.compat.nms.NmsJigsaws.gatewayExit port write
  exactTeleport:Z => org.domi.furnace.compat.nms.NmsJigsaws.gatewayExact port write
class net.minecraft.world.level.block.entity.FurnaceBlockEntity
class net.minecraft.world.level.block.entity.SmokerBlockEntity
class net.minecraft.world.level.block.entity.SignBlockEntity
  # 필드 짝 증명(tools/runner/proof/FieldProof.java 관문 0·1 통과, 12-19 — 서버 load 가 Paper loadAdditional 의 짝)
  playerWhoMayEdit:Ljava/util/UUID; => server port write
  frontText:Lnet/minecraft/world/level/block/entity/SignText; => org.domi.furnace.compat.nms.NmsSignTexts.frontText port write   # 서버 표지판 앞면(저장 꼴 NBT 로, 12-20)
  backText:Lnet/minecraft/world/level/block/entity/SignText; => org.domi.furnace.compat.nms.NmsSignTexts.backText port write   # 서버 표지판 뒷면
  isWaxed:Z => org.domi.furnace.compat.nms.NmsSignTexts.waxed port write   # 서버 표지판 밀랍
  commandSource:Lnet/minecraft/commands/CommandSource; => org.domi.furnace.compat.nms.NmsBlockCommandSource.of pure   # 글의 명령을 돌릴 때 쓰는 출력 대상
class net.minecraft.world.level.block.entity.HangingSignBlockEntity
class net.minecraft.world.level.block.entity.HopperBlockEntity
  facing:Lnet/minecraft/core/Direction; => org.domi.furnace.compat.nms.NmsBlockEntityParts.hopperFacing port write   # 블록 상태의 방향(12-22 2차)
  tickedGameTime:J => org.domi.furnace.compat.nms.NmsBlockEntityValues.hopperTickedGameTime port write
  cooldownTime:I => org.domi.furnace.compat.nms.NmsBlockEntityInts.hopperCooldown port write   # 서버 블록 엔티티의 같은 이름 정수 필드
  items:Lnet/minecraft/core/NonNullList; => org.domi.furnace.compat.nms.NmsBlockItems.items port write   # 칸 목록 보기(대입은 값만 옮겨 담는다, 12-22)
class net.minecraft.world.level.block.entity.JukeboxBlockEntity
  jukeboxSongPlayer:Lnet/minecraft/world/item/JukeboxSongPlayer; => org.domi.furnace.compat.nms.NmsBlockEntityParts.songPlayer port   # 재생기(노래·지난 틱이 서버 값, 12-22 2차)
  item:Lnet/minecraft/world/item/ItemStack; => org.domi.furnace.compat.nms.NmsBlockEntityItems.jukebox port write   # 음반(값만 — 재생은 setTheItem, 12-22)
class net.minecraft.world.level.block.entity.LecternBlockEntity
  dataAccess:Lnet/minecraft/world/inventory/ContainerData; => org.domi.furnace.compat.nms.NmsBlockEntityParts.lecternData port   # 창 숫자·책 한 칸(12-22 2차)
  bookAccess:Lnet/minecraft/world/Container; => org.domi.furnace.compat.nms.NmsBlockEntityParts.lecternAccess port
  page:I => org.domi.furnace.compat.nms.NmsBlockEntityValues.lecternPage port write
  pageCount:I => org.domi.furnace.compat.nms.NmsBlockEntityValues.lecternPageCount port write
  book:Lnet/minecraft/world/item/ItemStack; => org.domi.furnace.compat.nms.NmsBlockEntityItems.lectern port write   # 책(서버 값에 묶인 스택)
  commandSource:Lnet/minecraft/commands/CommandSource; => org.domi.furnace.compat.nms.NmsBlockCommandSource.of pure   # 글의 명령을 돌릴 때 쓰는 출력 대상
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
  catalystListener:Lnet/minecraft/world/level/block/entity/SculkCatalystBlockEntity$CatalystListener; => org.domi.furnace.compat.nms.NmsBlockEntityParts.catalystListener port
# 촉매의 퍼지는 덩어리: 목록·덩어리 값은 서버 촉매 것(NmsSculk). 월드 밖 촉매의 목록은 그 객체가 든다
ref net.minecraft.world.level.block.entity.SculkCatalystBlockEntity$CatalystListener
ref net.minecraft.world.level.block.SculkSpreader
  cursors:Ljava/util/List; => bound port write
  level:Lnet/minecraft/world/level/Level; => bound port write
ref net.minecraft.world.level.block.SculkSpreader$ChargeCursor
  pos:Lnet/minecraft/core/BlockPos; => bound port write
  charge:I => bound port write
  updateDelay:I => bound port write
  decayDelay:I => bound port write
  facings:Ljava/util/Set; => bound port write
class net.minecraft.world.level.block.entity.SculkShriekerBlockEntity
  vibrationData:Lnet/minecraft/world/level/gameevent/vibrations/VibrationSystem$Data; => org.domi.furnace.compat.nms.NmsBlockEntityParts.vibrationData port write   # 진동 자료(서버 값에 묶인 보기)·듣개·사용자(12-22 2차)
  vibrationListener:Lnet/minecraft/world/level/gameevent/vibrations/VibrationSystem$Listener; => org.domi.furnace.compat.nms.NmsBlockEntityParts.vibrationListener port
  vibrationUser:Lnet/minecraft/world/level/gameevent/vibrations/VibrationSystem$User; => org.domi.furnace.compat.nms.NmsBlockEntityParts.shriekerUser port
  warningLevel:I => org.domi.furnace.compat.nms.NmsBlockEntityValues.shriekerWarningLevel port write
class net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity
  color:Lnet/minecraft/world/item/DyeColor; => org.domi.furnace.compat.nms.NmsBlockEntityParts.shulkerColor port   # 블록 색(12-22 2차)
  progress:F => org.domi.furnace.compat.nms.NmsBlockEntityValues.shulkerProgress port write
  progressOld:F => org.domi.furnace.compat.nms.NmsBlockEntityValues.shulkerProgressOld port write
  openCount:I => org.domi.furnace.compat.nms.NmsBlockEntityValues.shulkerOpenCount port write
  animationStatus => org.domi.furnace.compat.nms.NmsBlockEntityValues.shulkerAnimationStatus port write
  itemStacks:Lnet/minecraft/core/NonNullList; => org.domi.furnace.compat.nms.NmsBlockItems.items port write   # 칸 목록 보기(대입은 값만 옮겨 담는다, 12-22)
class net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity$AnimationStatus
  CLOSED
  OPENING
  OPENED
  CLOSING
class net.minecraft.world.level.block.entity.SkullBlockEntity
  # 프로필 캐시와 주 스레드 실행기(12-22 2차): Paper 는 서버가 켜질 때 setup 으로 채운다
  mainThreadExecutor = org.domi.furnace.compat.nms.NmsSkullProfiles.mainThread()
  CHECKED_MAIN_THREAD_EXECUTOR = org.domi.furnace.compat.nms.NmsSkullProfiles.mainThread()
  profileCacheByName = org.domi.furnace.compat.nms.NmsSkullProfiles.byNameCache()
  profileCacheById = org.domi.furnace.compat.nms.NmsSkullProfiles.byIdCache()
  owner:Lnet/minecraft/world/item/component/ResolvableProfile; => org.domi.furnace.compat.nms.NmsHeadsAndBanners.owner port write   # 머리 주인·소리(12-22)
  noteBlockSound:Lnet/minecraft/resources/ResourceLocation; => org.domi.furnace.compat.nms.NmsHeadsAndBanners.noteBlockSound port write
  animationTickCount:I   # 클라이언트 움직임 — 서버는 안 쓴다
  isAnimating:Z
  customName:Lnet/minecraft/network/chat/Component; => org.domi.furnace.compat.nms.NmsContainerNameLock.skullName port write   # 서버 머리의 이름(customName JSON)
class net.minecraft.world.level.block.entity.SpawnerBlockEntity
  getSpawner -> @hand read=any   # 스포너 보기(NmsLinkedSpawner — 월드에 놓이면 서버 스포너, 월드 밖은 자기 내용, 2026-12-20)
class net.minecraft.world.level.block.entity.StructureBlockEntity
  mirror:Lnet/minecraft/world/level/block/Mirror; => org.domi.furnace.compat.nms.NmsBlockEntityMisc.structureMirror port write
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
  trialSpawner:Lnet/minecraft/world/level/block/entity/trialspawner/TrialSpawner; => org.domi.furnace.compat.nms.NmsTrialSpawners.trialSpawner port   # 서버 시련 스포너에 묶인 보기(12-20 1단계), 대입(loadAdditional)은 저장 꼴로 서버가 다시 읽는다
# 시련 스포너(12-20 1단계, 설계 docs/compat/trial-spawner-bridge-2026-12-20.md): 묶인 보기는 정수·참거짓 필드를 서버 시련 스포너에서 읽고 쓴다
class net.minecraft.world.level.block.entity.trialspawner.TrialSpawner
  config:Lnet/minecraft/world/level/block/entity/trialspawner/TrialSpawner$FullConfig; => bound port write   # 2단계: 서버 설정 저장 꼴 ↔ Paper 코덱 레코드, 대기 시간·감지 거리
  isOminous:Z => bound port write
  overridePeacefulAndMobSpawnRule:Z => bound port write
  data:Lnet/minecraft/world/level/block/entity/trialspawner/TrialSpawnerStateData; => bound port   # 3단계: 서버 데이터에 묶인 할당 보기(늘 같은 객체)
  stateAccessor:Lnet/minecraft/world/level/block/entity/trialspawner/TrialSpawner$StateAccessor; => bound port   # 4단계: 블록 엔티티 보기 자신
  playerDetector:Lnet/minecraft/world/level/block/entity/trialspawner/PlayerDetector; => bound port write   # 서버 두 감지 ↔ 같은 이름 Paper 상수
  entitySelector:Lnet/minecraft/world/level/block/entity/trialspawner/PlayerDetector$EntitySelector; => bound port   # Paper 가 늘 넘기는 SELECT_FROM_LEVEL
# 시련 스포너 데이터(3단계): 시각·개수는 서버 필드, 집합은 살아 있는 UUID 집합 보기, Optional 칸은 코덱·이름 변환(NmsTrialSpawners.DataHandle)
ref net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerStateData
  cooldownEndsAt:J => bound port write
  nextMobSpawnsAt:J => bound port write
  totalMobsSpawned:I => bound port write
  detectedPlayers:Ljava/util/Set; => bound port
  currentMobs:Ljava/util/Set; => bound port
  nextSpawnData:Ljava/util/Optional; => bound port write
  ejectingLootTable:Ljava/util/Optional; => bound port write
  # 서버가 쓰지 않는 칸(클라이언트 회전·표시 몹)과 나눠 줄 아이템 늦은 캐시는 보기 자기 필드(Paper 처음 값 0·null, 캐시는 위치 시드라 같은 값)
  displayEntity:Lnet/minecraft/world/entity/Entity;
  dispensing:Lnet/minecraft/util/random/WeightedList;
  spin:D
  oSpin:D
# 시련 스포너 플레이어 감지·엔티티 고르기(4단계): 상수는 전체 껍데기의 Paper 값(NmsTrialSpawners 가 반사로 읽는다)
ref net.minecraft.world.level.block.entity.trialspawner.PlayerDetector
ref net.minecraft.world.level.block.entity.trialspawner.PlayerDetector$EntitySelector
# 시련 스포너 설정 레코드(2단계): Paper 코덱으로 서버 저장 꼴과 오간다(NmsTrialCodecs)
ref net.minecraft.world.level.block.entity.trialspawner.TrialSpawner$FullConfig
  <init>
  normal()Lnet/minecraft/core/Holder;
  ominous()Lnet/minecraft/core/Holder;
  targetCooldownLength()I
  requiredPlayerRange()I
ref net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerConfig
  CODEC
class net.minecraft.world.level.block.entity.vault.VaultBlockEntity
  # 금고(12-22 2차): 서버 자료 둘에 묶인 보기, 설정은 저장 꼴 ↔ Paper 레코드, 회전은 클라이언트 몫
  serverData:Lnet/minecraft/world/level/block/entity/vault/VaultServerData; => org.domi.furnace.compat.nms.NmsBlockEntityParts.vaultServer port
  sharedData:Lnet/minecraft/world/level/block/entity/vault/VaultSharedData; => org.domi.furnace.compat.nms.NmsBlockEntityParts.vaultShared port
  clientData:Lnet/minecraft/world/level/block/entity/vault/VaultClientData; => org.domi.furnace.compat.nms.NmsBlockEntityParts.vaultClient port
  config:Lnet/minecraft/world/level/block/entity/vault/VaultConfig; => org.domi.furnace.compat.nms.NmsBlockEntityParts.vaultConfig port write
# 표지판 면 값(불변, 12-20): Paper 껍데기가 이긴다 — 표지판 필드 리다이렉트의 형식
ref net.minecraft.world.level.block.entity.SignText
  <init>()V
  <init>([Lnet/minecraft/network/chat/Component;[Lnet/minecraft/network/chat/Component;Lnet/minecraft/world/item/DyeColor;Z)V
  getMessages
  getColor
  hasGlowingText()Z
# 배너 무늬·단지 장식 값(12-22): Paper 레코드가 이긴다 — 서버 저장 꼴과 오가는 데 쓰는 멤버만
ref net.minecraft.world.level.block.entity.BannerPatternLayers
  EMPTY
  CODEC
ref net.minecraft.world.level.block.entity.PotDecorations
  <init>(Ljava/util/Optional;Ljava/util/Optional;Ljava/util/Optional;Ljava/util/Optional;)V
  CODEC
  ordered
# 레시피 찾개·종류(12-22)
ref net.minecraft.world.item.crafting.RecipeManager$CachedCheck
ref net.minecraft.world.item.crafting.RecipeType
# 블록 엔티티가 품은 객체(12-22 2차, NmsBlockEntityParts): Paper 껍데기가 이기고 묶인 객체의 필드만 서버 값
ref net.minecraft.world.level.block.entity.ContainerOpenersCounter
  openCount:I => bound port write
  opened:Z => bound port write
  maxInteractionRange:D => bound port write
ref net.minecraft.world.level.block.entity.ChestLidController
  <init>()V
  shouldBeOpen:Z => bound port write
ref net.minecraft.world.item.JukeboxSongPlayer$OnSongChanged
  notifyChange()V
ref net.minecraft.world.item.JukeboxSongPlayer
  <init>(Lnet/minecraft/world/item/JukeboxSongPlayer$OnSongChanged;Lnet/minecraft/core/BlockPos;)V
  ticksSinceSongStarted:J => bound port write
  song:Lnet/minecraft/core/Holder; => bound port write
ref net.minecraft.world.level.block.entity.vault.VaultServerData
  rewardedPlayers:Ljava/util/Set; => bound port
  stateUpdatingResumesAt:J => bound port write
  itemsToEject:Ljava/util/List; => bound port
  lastInsertFailTimestamp:J => bound port write
  totalEjectionsNeeded:I => bound port write
  isDirty:Z => bound port write
ref net.minecraft.world.level.block.entity.vault.VaultSharedData
  displayItem:Lnet/minecraft/world/item/ItemStack; => bound port write
  connectedPlayers:Ljava/util/Set; => bound port write
  connectedParticlesRange:D => bound port write
  isDirty:Z => bound port write
ref net.minecraft.world.level.block.entity.vault.VaultClientData
ref net.minecraft.world.level.block.entity.vault.VaultConfig
ref net.minecraft.world.level.gameevent.vibrations.VibrationSystem$User
  getPositionSource
ref net.minecraft.world.level.gameevent.vibrations.VibrationSystem$Listener
  <init>(Lnet/minecraft/world/level/gameevent/vibrations/VibrationSystem;)V
ref net.minecraft.world.level.gameevent.vibrations.VibrationSystem$Data
  currentVibration:Lnet/minecraft/world/level/gameevent/vibrations/VibrationInfo; => bound port write
  travelTimeInTicks:I => bound port write
  selectionStrategy:Lnet/minecraft/world/level/gameevent/vibrations/VibrationSelector; => bound port
  reloadVibrationParticle:Z => bound port write
  getCurrentVibration
  setCurrentVibration
  getTravelTimeInTicks
  setTravelTimeInTicks
  shouldReloadVibrationParticle
  setReloadVibrationParticle
  getSelectionStrategy
ref net.minecraft.world.level.gameevent.vibrations.VibrationInfo
  CODEC
ref net.minecraft.world.level.gameevent.vibrations.VibrationSelector
  CODEC
  currentVibrationData:Ljava/util/Optional; => bound port write
# 게임 이벤트(12-22): 원인과 블록 상태만 읽어 서버로 넘긴다(NmsGameEvents)
ref net.minecraft.world.level.gameevent.GameEvent
  CODEC
  JUKEBOX_PLAY
  notificationRadius()I
ref net.minecraft.world.level.gameevent.DynamicGameEventListener
  <init>(Lnet/minecraft/world/level/gameevent/GameEventListener;)V
ref net.minecraft.world.level.gameevent.GameEvent$Context
  <init>(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/block/state/BlockState;)V
  sourceEntity()Lnet/minecraft/world/entity/Entity;
  affectedState()Lnet/minecraft/world/level/block/state/BlockState;
