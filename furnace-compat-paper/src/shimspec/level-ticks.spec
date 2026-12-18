# 서버 레벨의 예약 틱(2026-12-18): ServerLevel#getBlockTicks·getFluidTicks 가 서버 예약 틱에 건 LevelTicks 하위 클래스(NmsLevelTicks)를 준다.
# 껍데기 LevelTicks 의 진짜 생성자로 빈 것을 만든 뒤 서버 상태를 읽고 쓰는 멤버를 덮는다 — 플러그인이 직접 만든 LevelTicks 는 Paper 몸통 그대로.
ref net.minecraft.world.ticks.LevelTicks
  <init>
  schedule
  hasScheduledTick
  willTickThisTick
  count
ref net.minecraft.world.ticks.ScheduledTick
  type()Ljava/lang/Object;
  pos()Lnet/minecraft/core/BlockPos;
  triggerTick()J
  priority()Lnet/minecraft/world/ticks/TickPriority;
