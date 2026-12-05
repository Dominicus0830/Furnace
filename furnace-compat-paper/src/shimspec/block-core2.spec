# 블록 영역 핵심 클래스(영역 1, 2026-11-24) — 몸통은 손 조각(원래 손 shim 그대로), 머리는 잠금 파일. 멤버 줄은 아직 없다
import org.domi.furnace.compat.nms.NmsBlockFields
class net.minecraft.world.level.block.state.BlockBehaviour
  # 필드 리다이렉트: 서버 고정 블록 속성 표(12-05)
  hasCollision:Z => NmsBlockFields.hasCollision pure
  speedFactor:F => NmsBlockFields.speedFactor pure
  jumpFactor:F => NmsBlockFields.jumpFactor pure
  dynamicShape:Z => NmsBlockFields.dynamicShape pure
  isRandomlyTicking:Z => NmsBlockFields.isRandomlyTicking pure
class net.minecraft.world.level.block.state.BlockBehaviour$BlockStateBase
  ignitedByLava:Z => NmsBlockFields.ignitedByLava pure
  isRandomlyTicking:Z => NmsBlockFields.stateRandomlyTicking pure
class net.minecraft.world.level.block.state.BlockState
