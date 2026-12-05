# Paper 시간 측정(2026-12-05): Paper 의 행동·감지기 생성자가 MinecraftTimings 로 Timing 을 받는다. Paper 기본값은 시간 측정 꺼짐(timings.enabled=false)이라
# 받은 Timing 의 시작·멈춤은 아무 일도 하지 않는다 — 손 MinecraftTimings 가 Paper API NullTimingHandler 를 준다. 틀은 그 형식을 구현하려고 둔다.
ref co.aikar.timings.Timing
  startTiming
  stopTiming
  startTimingIfSync
  stopTimingIfSync
  abort
  getTimingHandler
  close
ref co.aikar.timings.TimingHandler
  startTiming
  stopTiming
  startTimingIfSync
  stopTimingIfSync
  abort
  getTimingHandler
  close
