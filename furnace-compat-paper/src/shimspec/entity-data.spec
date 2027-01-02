# 엔티티 데이터 칸 상수(엔티티 데이터 설계 D2). tools/compat/entity-data-spec.py 가 Paper 서버 서명표에서 만든다 — 손으로 고치지 않는다.
# public/protected 인 EntityDataAccessor 정적 필드만. 값(칸 번호·값 종류)은 실행 때 NmsEntityData.accessor 가 칸 번호표에서 찾는다.
class net.minecraft.world.entity.decoration.Mannequin
  DATA_PROFILE = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.decoration.Mannequin.class, "DATA_PROFILE")
class net.minecraft.world.entity.vehicle.VehicleEntity
  DATA_ID_DAMAGE = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.vehicle.VehicleEntity.class, "DATA_ID_DAMAGE")
  DATA_ID_HURT = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.vehicle.VehicleEntity.class, "DATA_ID_HURT")
  DATA_ID_HURTDIR = org.domi.furnace.compat.nms.NmsEntityData.accessor(net.minecraft.world.entity.vehicle.VehicleEntity.class, "DATA_ID_HURTDIR")
