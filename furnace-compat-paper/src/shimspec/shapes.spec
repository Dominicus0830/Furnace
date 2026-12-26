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

# 월드가 아닌 읽기(청크 생성 구역·길 찾기 구역)의 블록 충돌: CollisionUtil 이 바닐라 반복자를 그대로 쓴다
ref net.minecraft.world.level.BlockCollisions
  computeNext
  <init>
class net.minecraft.world.level.CollisionGetter
