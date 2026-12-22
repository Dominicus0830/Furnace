package org.spigotmc;

import co.aikar.timings.Timing;
import co.aikar.timings.Timings;

/** 옛 Spigot 시간 측정(Paper 는 호환용으로만 남긴다). 시간 측정이 꺼져 있어 시작·멈춤은 아무 일도 하지 않는다. */
@Deprecated(forRemoval = true)
public final class CustomTimingsHandler {

    private final Timing handler = Timings.NULL_HANDLER;

    public CustomTimingsHandler(String name) {}

    public void startTiming() { handler.startTiming(); }

    public void stopTiming() { handler.stopTiming(); }
}
