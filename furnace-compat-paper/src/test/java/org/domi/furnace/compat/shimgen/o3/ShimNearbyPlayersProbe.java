package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;

/** 가까운 플레이어 찾기·이웃 청크 — shim 쪽. {@link NearbyPlayersShellTest} 가 전체 껍데기 로더에 올려 부른다. */
public final class ShimNearbyPlayersProbe {
    private ShimNearbyPlayersProbe() {}

    private static final List<String> OUT = new ArrayList<>();

    private static void check(String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) OUT.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    private static Object go(Object self, Class<?> owner, String name, Class<?>[] types, Object... args) throws Exception {
        var m = owner.getMethod(name, types);
        m.setAccessible(true);
        return m.invoke(self, args);
    }

    public static List<String> run() throws Exception {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            TestPlayer a = server.join("NearA"), b = server.join("NearB");
            server.tick(3);
            CraftPlayer pa = (CraftPlayer) Bukkit.getPlayer(a.uuid()), pb = (CraftPlayer) Bukkit.getPlayer(b.uuid());
            pa.setGameMode(GameMode.SURVIVAL);
            pb.setGameMode(GameMode.SURVIVAL);
            var moved = pb.teleportAsync(pa.getLocation().add(10, 0, 0));
            for (int i = 0; i < 100 && !moved.isDone(); i++) server.tick(1);
            server.tick(2);
            ServerLevel level = ((CraftWorld) pa.getWorld()).getHandle();
            Location at = pa.getLocation();
            server.onRegion(new org.domi.furnace.api.world.BlockPos(at.getBlockX(), at.getBlockY(), at.getBlockZ()), () -> {
                try {
                    players(level, pa, pb);
                    neighbours(level, at);
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
                return null;
            });
            a.close();
            b.close();
        } finally {
            server.close();
        }
        return OUT;
    }

    private static Object nearest(ServerLevel level, double x, double y, double z, double range, Predicate<Entity> which) throws Exception {
        return go(level, Class.forName("net.minecraft.world.level.EntityGetter"), "getNearestPlayer",
                new Class<?>[] {double.class, double.class, double.class, double.class, Predicate.class}, x, y, z, range, which);
    }

    private static List<?> nearby(ServerLevel level, double x, double y, double z, double range, Predicate<Entity> which) throws Exception {
        return (List<?>) go(level, net.minecraft.world.level.Level.class, "getNearbyPlayers",
                new Class<?>[] {Entity.class, double.class, double.class, double.class, double.class, Predicate.class}, null, x, y, z, range, which);
    }

    private static void players(ServerLevel level, CraftPlayer pa, CraftPlayer pb) throws Exception {
        Location at = pa.getLocation();
        double x = at.getX(), y = at.getY(), z = at.getZ();
        var a = pa.getHandle();
        var b = pb.getHandle();
        Predicate<Entity> notA = e -> e != a;
        check("nearest", a, nearest(level, x + 1, y, z, 5, e -> true));
        check("nearest of the others", b, nearest(level, x, y, z, 11, notA));
        check("range end is outside", null, nearest(level, x, y, z, 10, notA));
        check("no range", b, nearest(level, x, y, z, -1, notA));
        check("nearby", List.of(a), nearby(level, x, y, z, 5, null));
        // 짧은 거리는 끝값을 넣고, 표보다 먼 거리는 넣지 않는다(Paper)
        check("nearby end is inside", 2, nearby(level, x, y, z, 10, null).size());
        check("nearby far end is outside", 0, nearby(level, x, y - 700, z, 700, notA.negate()).size());
        check("from the chunk", b, level.getChunkIfLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4).findNearestPlayer(x, y, z, 64, notA));

        // 몹이 부르는 기본 메서드(EntityGetter)와 표적 조건
        Class<?> getter = Class.forName("net.minecraft.world.level.EntityGetter");
        check("entity overload", a, go(level, getter, "getNearestPlayer", new Class<?>[] {Entity.class, double.class}, a, 5.0));
        check("alive nearby", true, go(level, getter, "hasNearbyAlivePlayer", new Class<?>[] {double.class, double.class, double.class, double.class}, x, y, z, 5.0));
        Class<?> cond = Class.forName("net.minecraft.world.entity.ai.targeting.TargetingConditions");
        Object calm = go(go(null, cond, "forNonCombat", new Class<?>[0]), cond, "range", new Class<?>[] {double.class}, 32.0);
        go(calm, cond, "ignoreLineOfSight", new Class<?>[0]);
        check("condition skips the source", b, go(level, getter, "getNearestPlayer", new Class<?>[] {cond, LivingEntity.class}, calm, a));
        check("condition by place", a, go(level, getter, "getNearestPlayer", new Class<?>[] {cond, double.class, double.class, double.class}, calm, x, y, z));
        AABB box = new AABB(x - 20, y - 5, z - 20, x + 20, y + 5, z + 20);
        check("condition in a box", List.of(b), go(level, getter, "getNearbyPlayers", new Class<?>[] {cond, LivingEntity.class, AABB.class}, calm, a, box));
    }

    private static void neighbours(ServerLevel level, Location at) {
        int cx = at.getBlockX() >> 4, cz = at.getBlockZ() >> 4;
        LevelChunk chunk = level.getChunkIfLoaded(cx, cz);
        check("self", chunk, chunk.getRelativeNeighbourIfLoaded(0, 0));
        check("neighbour", level.getChunkIfLoaded(cx + 1, cz - 1), chunk.getRelativeNeighbourIfLoaded(1, -1));
        check("neighbour loaded", true, chunk.isNeighbourLoaded(1, -1));
        check("around loaded", true, chunk.areNeighboursLoaded(1));
        check("any", true, chunk.isAnyNeighborsLoaded());
        var chunks = level.getChunkSource();
        check("main thread name", chunk, chunks.getChunkAtIfLoadedMainThread(cx, cz));
        check("main thread name, far", null, chunks.getChunkAtIfLoadedMainThreadNoCache(cx + 5000, cz));
        check("at main thread", chunk, chunks.getChunkAtMainThread(cx, cz));
    }
}
