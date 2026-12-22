package org.domi.furnace.compat.nms;

import net.minecraft.server.MinecraftServer;
import net.minecraft.util.profiling.metrics.profiling.InactiveMetricsRecorder;
import net.minecraft.util.profiling.metrics.profiling.MetricsRecorder;

/**
 * 필드 리다이렉트 {@code MinecraftServer.metricsRecorder}: 바닐라 {@code /perf} 측정 기록. Furnace 의 측정은 서버 자신의 도구가 하므로 바닐라 기록기는 늘 꺼진
 * 것(바닐라가 기록하지 않을 때 쓰는 그 객체)이다. 기록을 시작하는 {@code startRecordingMetrics} 는 여전히 던지므로 멈추기·끝내기·취소는 바닐라처럼 할 일이 없다.
 */
public final class NmsMetrics {

    private NmsMetrics() {}

    public static MetricsRecorder metricsRecorder(MinecraftServer self) { return InactiveMetricsRecorder.INSTANCE; }

    /** 기록을 멈추면 바닐라가 꺼진 기록기를 다시 넣는다 — 이미 그 상태다. 도는 기록기는 받을 곳이 없다. */
    public static void metricsRecorder(MinecraftServer self, MetricsRecorder value) {
        if (value != InactiveMetricsRecorder.INSTANCE) throw new UnsupportedNmsCall("MinecraftServer.metricsRecorder", "vanilla metrics recording does not run on this server");
    }
}
