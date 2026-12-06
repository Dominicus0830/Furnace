package co.aikar.timings;

/** Paper API {@code NullTimingHandler} 그대로: 아무것도 재지 않는 Timing(시간 측정이 꺼졌을 때와 같다). */
public final class NullTimingHandler implements Timing {
    public static final Timing NULL = new NullTimingHandler();

    @Override
    public Timing startTiming() { return this; }

    @Override
    public void stopTiming() {}

    @Override
    public Timing startTimingIfSync() { return this; }

    @Override
    public void stopTimingIfSync() {}

    @Override
    public void abort() {}

    @Override
    public TimingHandler getTimingHandler() { return null; }

    @Override
    public void close() {}
}
