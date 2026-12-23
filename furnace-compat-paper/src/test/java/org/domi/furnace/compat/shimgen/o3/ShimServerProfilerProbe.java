package org.domi.furnace.compat.shimgen.o3;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.MobCategory;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.NmsServerFields;
import org.domi.furnace.test.FurnaceTestServer;

/** 전체 껍데기 쪽 — {@link ServerProfilerShellTest} 가 전체 껍데기 로더에 올려 부른다. */
public final class ShimServerProfilerProbe {
    private ShimServerProfilerProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) { ShimBlockComponentsProbe.check(out, what, expected, actual); }

    static Object call(Object self, String name, Object... args) throws Exception { return ShimBlockComponentsProbe.call(self, name, args); }

    public static List<String> run() throws Exception {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            MinecraftServer mc = MinecraftServer.getServer();
            ShimBlockEntityStateProbe.part(out, "time profiler", () -> timeProfiler(out, server, mc));
            ShimBlockEntityStateProbe.part(out, "metrics", () -> metrics(out, server, mc));
            ShimBlockEntityStateProbe.part(out, "perf command", () -> perfCommand(out, server, mc));
            ShimBlockEntityStateProbe.part(out, "autosave", () -> autosave(out, server, mc));
            ShimBlockEntityStateProbe.part(out, "lists", () -> lists(out, mc));
            ShimBlockEntityStateProbe.part(out, "spawn", () -> spawn(out, server, mc));
        } finally {
            server.close();
        }
        return out;
    }

    static void timeProfiler(List<String> out, FurnaceTestServer server, MinecraftServer mc) throws Exception {
        Object empty = mc.stopTimeProfiler();
        check(out, "stop without start", "EmptyProfileResults", empty.getClass().getSimpleName());
        mc.startTimeProfiler();
        check(out, "running after start", true, mc.isTimeProfilerRunning());
        server.tick(5);
        Object results = mc.stopTimeProfiler();
        check(out, "ticks", true, (int) Class.forName("net.minecraft.util.profiling.ProfileResults").getMethod("getTickDuration").invoke(results) >= 4);
        check(out, "nanos", true, (long) Class.forName("net.minecraft.util.profiling.ProfileResults").getMethod("getNanoDuration").invoke(results) > 0);
        check(out, "stopped", false, mc.isTimeProfilerRunning());
        // 플러그인이 켠 것을 명령이 끈다
        mc.startTimeProfiler();
        server.tick(2);
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "debug stop");
        waitFor(server, () -> !mc.isTimeProfilerRunning());
        check(out, "command stops", false, mc.isTimeProfilerRunning());
    }

    static void metrics(List<String> out, FurnaceTestServer server, MinecraftServer mc) throws Exception {
        List<String> seen = java.util.Collections.synchronizedList(new ArrayList<>());
        Path[] report = new Path[1];
        mc.startRecordingMetrics(r -> seen.add("stopped"), p -> { report[0] = p; seen.add("report"); });
        check(out, "recording", true, mc.isRecordingMetrics());
        server.tick(3);
        mc.finishRecordingMetrics();
        waitFor(server, () -> seen.size() >= 2);
        check(out, "callbacks", List.of("stopped", "report"), List.copyOf(seen));
        check(out, "report folder", true, report[0] != null && Files.exists(report[0].resolve("profiling.txt")));
        seen.clear();
        mc.startRecordingMetrics(r -> seen.add("cancelled " + r.getClass().getSimpleName()), p -> seen.add("report"));
        mc.cancelRecordingMetrics();
        waitFor(server, () -> !seen.isEmpty());
        check(out, "cancel", List.of("cancelled EmptyProfileResults"), List.copyOf(seen));
        check(out, "not recording", false, mc.isRecordingMetrics());
    }

    static void perfCommand(List<String> out, FurnaceTestServer server, MinecraftServer mc) throws Exception {
        // Paper 몸통: 시작 → 끝 → 보고서를 debug/profiling 에 압축
        Path dir = Path.of("debug", "profiling");
        long before = count(dir);
        call(Class.forName("net.minecraft.server.commands.PerfCommand"), "startProfilingDedicatedServer", mc.createCommandSourceStack());
        check(out, "command recording", true, mc.isRecordingMetrics());
        server.tick(3);
        mc.finishRecordingMetrics();
        waitFor(server, () -> count(dir) >= before + 2);
        check(out, "server report and command archive", true, count(dir) >= before + 2);
    }

    static long count(Path dir) {
        try (var files = Files.list(dir)) {
            return files.filter(p -> p.toString().endsWith(".zip")).count();
        } catch (java.io.IOException e) {
            return 0;
        }
    }

    static void waitFor(FurnaceTestServer server, java.util.function.BooleanSupplier done) throws Exception {
        for (int i = 0; i < 200 && !done.getAsBoolean(); i++) {
            server.tick(1);
            Thread.sleep(20);
        }
    }

    static void autosave(List<String> out, FurnaceTestServer server, MinecraftServer mc) throws Exception {
        int before = NmsServerFields.ticksUntilAutosave(mc);
        server.tick(5);
        check(out, "counts down", before - 5, NmsServerFields.ticksUntilAutosave(mc));
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "tick rate 1");
        waitFor(server, () -> mc.tickRateManager().tickrate() == 1F);
        mc.onTickRateChanged();
        check(out, "shortened", 300, NmsServerFields.ticksUntilAutosave(mc));
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "tick rate 20");
        waitFor(server, () -> mc.tickRateManager().tickrate() == 20F);
        mc.onTickRateChanged();
        check(out, "never lengthened", true, NmsServerFields.ticksUntilAutosave(mc) <= 300);
    }

    static void lists(List<String> out, MinecraftServer mc) throws Exception {
        Path ops = org.domi.furnace.api.internal.Internals.get().serverDirectory().resolve("ops.json");
        Files.writeString(ops, "{ broken");
        mc.getPlayerList().loadAndSaveFiles();
        // Paper 의 읽기는 깨진 파일을 .backup 으로 옮긴다 — 내용이 남는다
        check(out, "broken ops.json kept", "{ broken", Files.readString(ops.resolveSibling("ops.json.backup")));
        check(out, "other lists written", true, Files.exists(ops.resolveSibling("banned-players.json")));
        Files.writeString(ops, "[]");
        mc.getPlayerList().reloadTagData();
    }

    static void spawn(List<String> out, FurnaceTestServer server, MinecraftServer mc) throws Exception {
        Bukkit.getWorlds().get(0).getChunkAt(0, 0).load(true);
        call(Class.forName("net.minecraft.server.commands.DebugMobSpawningCommand"), "spawnMobs",
                mc.createCommandSourceStack(), MobCategory.MONSTER, new BlockPos(8, 80, 8));
        server.tick(2);
    }
}
