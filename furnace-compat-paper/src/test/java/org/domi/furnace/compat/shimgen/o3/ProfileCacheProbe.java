package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/** MinecraftServer 사용자 캐시·프로파일러 상태(2026-12-18) — 전체 껍데기 로더에서({@link ProfileCacheShellTest}). */
public final class ProfileCacheProbe {
    private ProfileCacheProbe() {}

    public static List<String> run() {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var tp = server.join("CacheProbe");
            server.tick(3);
            MinecraftServer ms = MinecraftServer.getServer();
            var cache = (org.domi.furnace.compat.nms.NmsProfileCache) ms.furnaceProfileCache();
            if (cache != ms.furnaceProfileCache()) out.add("one cache per server");
            check(out, "online player by name", tp.uuid(), cache.get("cacheprobe").map(p -> p.id()).orElse(null));
            check(out, "online player by id", "CacheProbe", cache.get(tp.uuid()).map(p -> p.name()).orElse(null));

            UUID other = UUID.fromString("00000000-0000-0000-0000-00000000abcd");
            check(out, "unknown before add", null, cache.getIfCached("Someone"));
            cache.add(new net.minecraft.server.players.NameAndId(other, "Someone"));
            var cached = cache.getIfCached("someone");
            check(out, "cached after add", other, cached == null ? null : cached.id());
            check(out, "by id after add", "Someone", cache.get(other).map(p -> p.name()).orElse(null));
            check(out, "server sees the add", other, Bukkit.getOfflinePlayerIfCached("Someone") == null ? null : Bukkit.getOfflinePlayerIfCached("Someone").getUniqueId());

            // 오프라인 모드 시험 서버: 모르는 이름은 오프라인 프로필(바닐라 createUnknownProfile → NameAndId)
            UUID offline = UUID.nameUUIDFromBytes("OfflinePlayer:Nobody123".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            check(out, "offline profile", offline, cache.get("Nobody123").map(p -> p.id()).orElse(null));

            cache.save(false);

            if (net.minecraft.util.profiling.Profiler.get() != net.minecraft.util.profiling.InactiveProfiler.INSTANCE) out.add("profiler outside /perf must be inactive");
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "perf start");
            server.tick(2);
            check(out, "recording metrics during /perf", true, ms.isRecordingMetrics());
            var prof = net.minecraft.util.profiling.Profiler.get();
            if (prof != org.domi.furnace.compat.nms.NmsPerfProfiler.INSTANCE) out.add("profiler during /perf must record plugin sections");
            prof.push("probe");
            prof.incrementCounter("hits", 2);
            prof.pop();
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "perf stop");
            server.tick(2);
            check(out, "time profiler", false, ms.isTimeProfilerRunning());
            check(out, "recording metrics", false, ms.isRecordingMetrics());
        } catch (Throwable t) {
            out.add("threw: " + t);
        } finally {
            server.close();
        }
        return out;
    }

    private static void check(List<String> out, String what, Object want, Object got) {
        if (!Objects.equals(want, got)) out.add(what + ": want " + want + " got " + got);
    }
}
