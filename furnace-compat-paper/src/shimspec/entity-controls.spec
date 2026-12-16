# 몹 제어(2026-12-16, 설계 docs/compat/bound-mob-ai-views-2026-12-16.md): 월드에 있는 몹의 getMoveControl·getLookControl·getJumpControl 과 그 필드는
# 서버 몹 제어에 묶인 손 하위 클래스(NmsLinkedControls) — 공개 메서드를 전부 서버 제어로 넘긴다. 하위 클래스가 껍데기의 진짜 생성자(Paper 몸통)를 부르고
# 같은 서술자로 덮어쓰므로 덮는 멤버를 전부 적는다. 필드 줄은 => bound(묶였으면 서버, 아니면 제 필드) — 증명기 wide(tools/runner/proof/FieldProof.java) 통과 줄.
ref net.minecraft.world.entity.ai.control.MoveControl
  <init>
  hasWanted
  getSpeedModifier
  setWantedPosition
  strafe
  tick
  getWantedX
  getWantedY
  getWantedZ
  strafeForwards:F => bound port write
  strafeRight:F => bound port write
  wantedX:D => bound port write
  wantedY:D => bound port write
  wantedZ:D => bound port write
ref net.minecraft.world.entity.ai.control.FlyingMoveControl
  <init>
  tick
  hoversInPlace:Z => bound port
  maxTurn:I => bound port
ref net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl
  <init>
  tick
  applyGravity:Z => bound port
  inWaterSpeedModifier:F => bound port
  maxTurnX:I => bound port
  maxTurnY:I => bound port
  outsideWaterSpeedModifier:F => bound port
ref net.minecraft.world.entity.ai.control.LookControl
  <init>
  setLookAt(Lnet/minecraft/world/phys/Vec3;)V
  setLookAt(Lnet/minecraft/world/entity/Entity;)V
  setLookAt(Lnet/minecraft/world/entity/Entity;FF)V
  setLookAt(DDD)V
  setLookAt(DDDFF)V
  tick
  isLookingAtTarget
  getWantedX
  getWantedY()D
  getWantedZ
  lookAtCooldown:I => bound port write
  wantedX:D => bound port write
  wantedY:D => bound port write
  wantedZ:D => bound port write
  xMaxRotAngle:F => bound port write
  yMaxRotSpeed:F => bound port write
ref net.minecraft.world.entity.ai.control.SmoothSwimmingLookControl
  <init>
  tick
  maxYRotFromCenter:I => bound port
ref net.minecraft.world.entity.ai.control.JumpControl
  <init>
  jump()V
  tick
ref net.minecraft.world.entity.ai.control.BodyRotationControl
  <init>
  clientTick
  headStableTime:I => bound port write
  lastStableYHeadRot:F => bound port write
