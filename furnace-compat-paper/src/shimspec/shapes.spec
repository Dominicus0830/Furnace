# 모양 격자(2026-12-05): VoxelShape·Shapes 는 손 shim(축소 빌드는 상자 목록), 껍데기가 있으면 바닐라 격자 — 연산 몸통은 Paper jar(2026-12-23, 충돌 계산 도우미는 BodyCopies.PAPER_PURE).
# NmsShapes 가 바닐라 toAabbs 상자를 읽는다 — AABB 는 손 shim(엔티티 충돌 상자도 돌려준다, 축별 min·max 포함)

# 축 순환(상수마다 몸통 있는 열거형): 연결 대상 NmsShapeLinks 가 형식·상수를 쓴다
ref net.minecraft.core.AxisCycle
  NONE
  FORWARD
  BACKWARD
  AXIS_VALUES

# 손 VoxelShape 의 바닐라 격자 필드(shape) 형식과 isEmpty
ref net.minecraft.world.phys.shapes.DiscreteVoxelShape
  isEmpty
  isFull(III)Z

# 손 VoxelShape 가 쥐는 Paper 의 캐시 필드 형식
ref ca.spottedleaf.moonrise.patches.collisions.shape.CachedShapeData
ref ca.spottedleaf.moonrise.patches.collisions.shape.CachedToAABBs
ref ca.spottedleaf.moonrise.patches.collisions.shape.MergedORCache
