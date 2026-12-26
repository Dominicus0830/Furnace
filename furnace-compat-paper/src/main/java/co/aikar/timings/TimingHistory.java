package co.aikar.timings;

/** Paper API {@code TimingHistory}. 시간 측정이 꺼져 있어 쌓는 값이 없다(늘 0). */
public class TimingHistory {
    public static long lastMinuteTime;
    public static long timedTicks;
    public static long playerTicks;
    public static long entityTicks;
    public static long tileEntityTicks;
    public static long activatedEntityTicks;

    TimingHistory() {}
}
