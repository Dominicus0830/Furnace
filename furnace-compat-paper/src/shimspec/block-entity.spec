# 블록 엔티티 종류 계층(영역 1 손 shim 이전). 처음 생성 tools/compat/gen-nms-block-entities.py(옮김 끝 — 이제 손으로 고친다, => server 줄 포함). 머리는 잠금 파일, 몸통은 src/shims/java 조각
class net.minecraft.world.level.block.entity.BaseContainerBlockEntity
class net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity
class net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity
  # => server(블록 엔티티, 2026-12-06): 서버 블록 엔티티 객체의 같은 이름 원시형 필드. port — 접근자가 저장처럼 그 칸 주인 region 에서 읽고 쓴다
  litTime:I => server port write
  litDuration:I => server port write
  cookingProgress:I => server port write
  cookingTotalTime:I => server port write
class net.minecraft.world.level.block.entity.BannerBlockEntity
class net.minecraft.world.level.block.entity.BarrelBlockEntity
class net.minecraft.world.level.block.entity.BeaconBlockEntity
class net.minecraft.world.level.block.entity.BedBlockEntity
class net.minecraft.world.level.block.entity.BeehiveBlockEntity
class net.minecraft.world.level.block.entity.BellBlockEntity
class net.minecraft.world.level.block.entity.BlastFurnaceBlockEntity
class net.minecraft.world.level.block.entity.BrewingStandBlockEntity
class net.minecraft.world.level.block.entity.BrushableBlockEntity
class net.minecraft.world.level.block.entity.SculkSensorBlockEntity
class net.minecraft.world.level.block.entity.CalibratedSculkSensorBlockEntity
class net.minecraft.world.level.block.entity.CampfireBlockEntity
class net.minecraft.world.level.block.entity.ChestBlockEntity
class net.minecraft.world.level.block.entity.TrappedChestBlockEntity
class net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity
class net.minecraft.world.level.block.entity.CommandBlockEntity
class net.minecraft.world.level.block.entity.CommandBlockEntity$Mode
  SEQUENCE
  AUTO
  REDSTONE
class net.minecraft.world.level.block.entity.ComparatorBlockEntity
class net.minecraft.world.level.block.entity.ConduitBlockEntity
class net.minecraft.world.level.block.entity.CrafterBlockEntity
class net.minecraft.world.level.block.entity.DaylightDetectorBlockEntity
class net.minecraft.world.level.block.entity.DecoratedPotBlockEntity
class net.minecraft.world.level.block.entity.DispenserBlockEntity
class net.minecraft.world.level.block.entity.DropperBlockEntity
class net.minecraft.world.level.block.entity.EnchantingTableBlockEntity
class net.minecraft.world.level.block.entity.EnderChestBlockEntity
class net.minecraft.world.level.block.entity.TheEndPortalBlockEntity
class net.minecraft.world.level.block.entity.TheEndGatewayBlockEntity
class net.minecraft.world.level.block.entity.FurnaceBlockEntity
class net.minecraft.world.level.block.entity.SmokerBlockEntity
class net.minecraft.world.level.block.entity.SignBlockEntity
class net.minecraft.world.level.block.entity.HangingSignBlockEntity
class net.minecraft.world.level.block.entity.HopperBlockEntity
class net.minecraft.world.level.block.entity.JukeboxBlockEntity
class net.minecraft.world.level.block.entity.LecternBlockEntity
class net.minecraft.world.level.block.piston.PistonMovingBlockEntity
class net.minecraft.world.level.block.entity.SculkCatalystBlockEntity
class net.minecraft.world.level.block.entity.SculkShriekerBlockEntity
  warningLevel:I => server port write
class net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity
class net.minecraft.world.level.block.entity.SkullBlockEntity
class net.minecraft.world.level.block.entity.SpawnerBlockEntity
class net.minecraft.world.level.block.entity.StructureBlockEntity
class net.minecraft.world.level.block.entity.StructureBlockEntity$UpdateType
  UPDATE_DATA
  SAVE_AREA
  LOAD_AREA
  SCAN_AREA
class net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity
class net.minecraft.world.level.block.entity.vault.VaultBlockEntity
