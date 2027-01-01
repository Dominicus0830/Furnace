package org.spigotmc;

import org.domi.furnace.compat.CompatInternals;

/**
 * Spigot 감시 스레드의 이름. 멈춘 틱을 지켜보는 일은 서버의 감시자({@code max-tick-time})가 하고 이 클래스는 그 문이다 — 이 스레드 자체는 돌지 않는다.
 * 긴 작업을 하는 플러그인(WorldEdit 꼴)은 {@link #tick} 으로 "아직 일하는 중"을 알리며, {@code instance}·{@code lastTick} 필드를 리플렉션으로 본다.
 */
public final class WatchdogThread extends ca.spottedleaf.moonrise.common.util.TickThread {

    public static final boolean DISABLE_WATCHDOG = Boolean.getBoolean("disable.watchdog");
    /** Paper: 서버 기동이 끝나면 참. 플러그인이 이 클래스를 처음 볼 때 서버는 이미 틱을 돌린다. */
    public static volatile boolean hasStarted = true;

    private static WatchdogThread instance = new WatchdogThread();

    private volatile long lastTick = monotonicMillis();

    private WatchdogThread() { super("Paper Watchdog Thread"); }

    private static long monotonicMillis() { return System.nanoTime() / 1000000L; }

    /** Paper: 멈춘 것으로 보는 시간(초, 0 이하면 300)을 바꾼다. 운영자가 max-tick-time 을 꺼 두었으면 그대로 꺼져 있다. restart 는 쓰지 않는다 — 다시 켜기는 서버 실행기의 몫. */
    public static void doStart(int timeoutTime, boolean restart) {
        CompatInternals.get().watchdogLimit((timeoutTime <= 0 ? 300 : timeoutTime) * 1000L);
    }

    /** 플러그인이 아직 일하는 중임을 알린다: 서버의 감시자가 멈춘 시간을 지금부터 다시 센다. */
    public static void tick() {
        instance.lastTick = monotonicMillis();
        CompatInternals.get().tickProgress(System.nanoTime());
    }

    /** Paper: 감시를 끝낸다. */
    public static void doStop() { CompatInternals.get().watchdogLimit(0); }
}
