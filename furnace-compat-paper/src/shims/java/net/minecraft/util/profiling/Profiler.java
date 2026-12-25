package net.minecraft.util.profiling;

/**
 * 바닐라 {@code Profiler}(1.21.2 부터 {@code MinecraftServer#getProfiler} 를 대신한다): {@code get} 은 /perf 기록 중이 아니면 비활성 프로파일러(Paper 기본), 기록 중이면
 * 플러그인이 push 한 구간을 서버 /perf 보고서(server/plugin-profiling.txt)에 넣는 프로파일러다 — Paper 는 기록 중 ActiveProfiler 를 주어 그 구간이 보고서에 들어간다.
 */
class Profiler {

    public static ProfilerFiller get() {
        var server = org.domi.furnace.api.Furnace.serverOrNull();   // 서버가 뜨기 전에 불러도 바닐라처럼 비활성 프로파일러
        return server != null && org.domi.furnace.compat.CompatInternals.of(server).recordingMetrics() ? org.domi.furnace.compat.nms.NmsPerfProfiler.INSTANCE : InactiveProfiler.INSTANCE;
    }
}
