# 엔티티 데이터 칸 상수(엔티티 데이터 설계 D2). tools/compat/entity-data-spec.py 가 Paper 서버 서명표에서 만든다 — 손으로 고치지 않는다.
# public/protected 인 EntityDataAccessor 정적 필드만. 값(칸 번호·값 종류)은 실행 때 NmsEntityData.accessor 가 칸 번호표에서 찾는다.
class net.minecraft.world.entity.Display
  DATA_POS_ROT_INTERPOLATION_DURATION_ID = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.Display.class, "DATA_POS_ROT_INTERPOLATION_DURATION_ID")
  interpolationStartClientTick:J => client = -2147483648L
  interpolationDuration:I => client
  lastProgress:F => client
  posRotInterpolationTarget => client
class net.minecraft.world.entity.Display$TextDisplay
  DATA_BACKGROUND_COLOR_ID = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.Display.TextDisplay.class, "DATA_BACKGROUND_COLOR_ID")
  DATA_LINE_WIDTH_ID = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.Display.TextDisplay.class, "DATA_LINE_WIDTH_ID")
  textRenderState:Lnet/minecraft/world/entity/Display$TextDisplay$TextRenderState; => client
  clientDisplayCache => client
class net.minecraft.world.entity.monster.piglin.AbstractPiglin owner=org.domi.furnace.compat.nms.NmsEntityOwner
  DATA_IMMUNE_TO_ZOMBIFICATION = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.monster.piglin.AbstractPiglin.class, "DATA_IMMUNE_TO_ZOMBIFICATION")
  timeInOverworld:I => server read=owner write
class net.minecraft.world.entity.vehicle.VehicleEntity
  DATA_ID_DAMAGE = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.vehicle.VehicleEntity.class, "DATA_ID_DAMAGE")
  DATA_ID_HURT = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.vehicle.VehicleEntity.class, "DATA_ID_HURT")
  DATA_ID_HURTDIR = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.vehicle.VehicleEntity.class, "DATA_ID_HURTDIR")
