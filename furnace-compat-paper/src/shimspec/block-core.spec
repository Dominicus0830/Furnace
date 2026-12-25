# 블록 영역 핵심 클래스(영역 1, 2026-11-24) — 몸통은 손 조각(원래 손 shim 그대로), 머리는 잠금 파일. 멤버 줄은 아직 없다
class net.minecraft.world.level.block.Blocks
import org.domi.furnace.compat.nms.NmsBlockEntityPdc
import org.domi.furnace.compat.nms.NmsBlockFields
import org.domi.furnace.compat.nms.NmsRegistryHolders
class net.minecraft.world.level.block.Block
  # 바닐라 등록 손잡이(12-05) — BLOCK 레지스트리의 같은 이름
  builtInRegistryHolder:Lnet/minecraft/core/Holder$Reference; => NmsRegistryHolders.block pure
  # 필드 리다이렉트(12-05): 블록 표가 만든 블록의 기본 상태(registerDefaultState 가 넣는 Paper 필드)
  defaultBlockState:Lnet/minecraft/world/level/block/state/BlockState; => NmsBlockFields.defaultState pure
class net.minecraft.world.level.block.state.pattern.BlockInWorld
class net.minecraft.world.level.block.state.StateDefinition
class net.minecraft.world.level.block.state.properties.IntegerProperty
class net.minecraft.world.level.block.state.properties.EnumProperty
class net.minecraft.world.level.block.state.properties.BlockStateProperties
# shimtry class net.minecraft.world.level.block.state.properties.DirectionProperty
class net.minecraft.world.level.block.state.properties.Property
class net.minecraft.world.level.block.state.properties.BooleanProperty
class net.minecraft.world.level.block.state.StateHolder
class net.minecraft.world.level.block.entity.BlockEntity
  persistentDataContainer:Lorg/bukkit/craftbukkit/persistence/CraftPersistentDataContainer; => NmsBlockEntityPdc.persistentDataContainer read=any   # 영속 데이터 몸(월드의 보기=살아 있는 칸, 떨어진 것=자기 사본)
class net.minecraft.world.level.block.entity.BlockEntityType
  builtInRegistryHolder:Lnet/minecraft/core/Holder$Reference; => NmsRegistryHolders.blockEntityType pure   # BLOCK_ENTITY_TYPE 의 같은 이름


# 모양 연결(NmsBlockShapes)의 인자 형식 — Paper 껍데기가 이긴다
ref net.minecraft.world.phys.shapes.CollisionContext
