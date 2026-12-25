package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.Map;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.compat.paper.fixtures.JarCompiler;
import org.domi.furnace.compat.paper.fixtures.WiringProbe;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

/** 월드 밖 NMS 엔티티의 EntityScheduler(Paper: 엔티티 틱이 있어야 돈다). 플러그인이 있어야 예약할 수 있어 jar 플러그인을 올린 서버로 돈다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsDetachedSchedulerTest {

    private static final String YML = "name: SchedDet\nversion: '1'\nmain: sched.SchedPlugin\napi-version: '1.21'\nauthors: [Ann]\n";
    private static final String SRC = """
            package sched;
            import org.bukkit.plugin.java.JavaPlugin;
            import org.domi.furnace.compat.paper.fixtures.WiringProbe;
            public final class SchedPlugin extends JavaPlugin {
                @Override public void onEnable() { WiringProbe.plugin = this; }
            }
            """;

    FurnaceTestServer server;
    ServerLevel level;
    BlockPos at;

    @BeforeAll
    void start(@TempDir Path tmp) throws Exception {
        Path jar = JarCompiler.jar(tmp.resolve("sched.jar"), YML, Map.of("sched.SchedPlugin", SRC));
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).pluginJar(jar).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        TestPlayer tp = server.join("Detached");
        server.tick(3);
        var loc = tp.player().location();
        at = new BlockPos((int) Math.floor(loc.x()) + 2, (int) Math.floor(loc.y()) + 1, (int) Math.floor(loc.z()) + 2);
        level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T on(java.util.function.Supplier<T> task) { return server.onRegion(at, task); }

    Entity create(String id, double dx, double dz) {
        Entity e = EntityType.byString(id).orElseThrow().create(level, EntitySpawnReason.COMMAND);
        e.absMoveTo(at.x() + dx, at.y(), at.z() + dz, 0, 0);
        return e;
    }

    /** Paper EntityScheduler: 월드 밖 엔티티는 틱이 없어 예약만 쌓이고 넣은 뒤부터 돈다. 넣지 않고 지우면 retired 콜백을 바로 부른다(그 뒤 예약은 거절). */
    @Test
    void entitySchedulerTasksWaitForTheAddAndAreRetiredOnRemoval() {
        org.bukkit.plugin.Plugin plugin = WiringProbe.plugin;
        java.util.concurrent.atomic.AtomicInteger runs = new java.util.concurrent.atomic.AtomicInteger(), retired = new java.util.concurrent.atomic.AtomicInteger(),
                cancelledRuns = new java.util.concurrent.atomic.AtomicInteger();
        Entity cow = create("minecraft:cow", 10.5, 12.5), gone = create("minecraft:cow", 10.5, 13.5);
        var b = cow.getBukkitEntity();
        var task = b.getScheduler().runAtFixedRate(plugin, t -> runs.incrementAndGet(), retired::incrementAndGet, 1, 1);
        var cancelled = b.getScheduler().runDelayed(plugin, t -> cancelledRuns.incrementAndGet(), null, 1);
        assertTrue(task.isRepeatingTask());
        assertEquals(io.papermc.paper.threadedregions.scheduler.ScheduledTask.CancelledState.CANCELLED_BY_CALLER, cancelled.cancel());
        assertTrue(cancelled.isCancelled());
        for (int i = 0; i < 10; i++) server.tick();
        assertEquals(0, runs.get(), "월드 밖은 틱이 없어 돌지 않는다");
        assertTrue(on(() -> level.addFreshEntity(cow, SpawnReason.CUSTOM)));
        for (int i = 0; i < 200 && runs.get() == 0; i++) server.tick();
        assertTrue(runs.get() > 0, "넣은 뒤부터 돈다");
        assertEquals(0, cancelledRuns.get(), "넣기 전에 취소한 것은 돌지 않는다");
        assertFalse(task.isCancelled());
        on(() -> { b.remove(); return null; });
        for (int i = 0; i < 20; i++) server.tick();
        assertEquals(1, retired.get(), "넣은 엔티티가 지워지면 서버가 retired");

        // 넣지 않고 지움: Paper retire — 남은 작업의 retired 콜백이 지운 스레드에서 바로
        var g = gone.getBukkitEntity();
        java.util.concurrent.atomic.AtomicInteger goneRuns = new java.util.concurrent.atomic.AtomicInteger(), goneRetired = new java.util.concurrent.atomic.AtomicInteger();
        assertTrue(g.getScheduler().execute(plugin, goneRuns::incrementAndGet, goneRetired::incrementAndGet, 1));
        g.remove();
        assertEquals(1, goneRetired.get());
        assertEquals(0, goneRuns.get());
        assertFalse(g.getScheduler().execute(plugin, goneRuns::incrementAndGet, goneRetired::incrementAndGet, 1), "지운 엔티티에는 더 받지 않는다");
        assertEquals(null, g.getScheduler().run(plugin, t -> {}, null));
    }

    /** 쌓은 순서대로 넘기고, 넘긴 뒤의 cancel 은 서버 작업이 답하며, 넣지 않고 지운 반복 작업·execute 도 retired 를 한 번씩만 부른다. */
    @Test
    void deferredTasksKeepOrderCancelAfterAddAndRetireRepeatingOnes() {
        org.bukkit.plugin.Plugin plugin = WiringProbe.plugin;
        Entity cow = create("minecraft:cow", 11.5, 12.5), gone = create("minecraft:cow", 11.5, 13.5);
        var b = cow.getBukkitEntity();
        java.util.List<Integer> order = new java.util.concurrent.CopyOnWriteArrayList<>();
        for (int i = 1; i <= 3; i++) {
            int n = i;
            b.getScheduler().runDelayed(plugin, t -> order.add(n), null, 1);
        }
        var repeating = b.getScheduler().runAtFixedRate(plugin, t -> {}, null, 1, 1);
        assertTrue(on(() -> level.addFreshEntity(cow, SpawnReason.CUSTOM)));
        for (int i = 0; i < 200 && order.size() < 3; i++) server.tick();
        assertEquals(java.util.List.of(1, 2, 3), order, "쌓은 순서대로");
        repeating.cancel();
        assertTrue(repeating.isCancelled(), "넘긴 뒤의 cancel 은 서버 작업에 닿는다");
        on(() -> { b.remove(); return null; });

        var g = gone.getBukkitEntity();
        java.util.concurrent.atomic.AtomicInteger retired = new java.util.concurrent.atomic.AtomicInteger();
        var rep = g.getScheduler().runAtFixedRate(plugin, t -> {}, retired::incrementAndGet, 1, 1);
        assertTrue(rep.isRepeatingTask());
        g.remove();
        assertEquals(1, retired.get());
        g.remove();
        assertEquals(1, retired.get(), "두 번 지워도 한 번만");
        assertTrue(rep.isCancelled() || rep.getExecutionState() == io.papermc.paper.threadedregions.scheduler.ScheduledTask.ExecutionState.CANCELLED);
    }
}
