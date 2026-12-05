# 모양 격자(2026-12-05): VoxelShape·Shapes 는 손 shim(축소 빌드는 상자 목록), 껍데기가 있으면 바닐라 격자 — 연산 몸통은 바닐라 jar(BodyCopies.VANILLA_BODIED).
# NmsShapes 가 바닐라 toAabbs 상자를 읽는다
ref net.minecraft.world.phys.AABB
  min(Lnet/minecraft/core/Direction$Axis;)D
  max(Lnet/minecraft/core/Direction$Axis;)D

# 축 순환(상수마다 몸통 있는 열거형): 연결 대상 NmsShapeLinks 가 형식·상수를 쓴다
ref net.minecraft.core.AxisCycle
  NONE
  FORWARD
  BACKWARD
  AXIS_VALUES

# 손 VoxelShape 의 바닐라 격자 필드(shape) 형식과 isEmpty
ref net.minecraft.world.phys.shapes.DiscreteVoxelShape
  isEmpty
