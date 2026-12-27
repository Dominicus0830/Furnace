package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/** 플러그인이 {@code changeDimension(지옥)} 을 부를 때 — shim 쪽. {@link NetherTravelShellTest} 가 전체 껍데기 로더에 올려 부른다. */
public final class ShimNetherTravelProbe {
    private ShimNetherTravelProbe() {}

    private static final List<String> OUT = new ArrayList<>();
    private static FurnaceTestServer server;
    private static CompatTestPlugin plugin;
    private static ServerLevel level, nether;
    private static org.domi.furnace.api.world.BlockPos at;

    private static void check(String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) OUT.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    /** 옛 플러그인의 동기 작업(주 스레드 자리). */
    private static <T> T main(Supplier<T> task) {
        CompletableFuture<T> done = new CompletableFuture<>();
        plugin.legacy.runTask(plugin, () -> {
            try {
                done.complete(task.get());
            } catch (Throwable t) {
                done.completeExceptionally(t);
            }
        });
        long end = System.nanoTime() + 60_000_000_000L;
        while (!done.isDone() && System.nanoTime() < end) server.tick(1);
        return server.await(done);
    }

    private static <T> T region(Supplier<T> task) { return server.onRegion(at, task); }

    @SuppressWarnings("unchecked")
    private static <E extends org.bukkit.event.Event> void listen(Class<E> type, Consumer<E> body) throws Exception {
        var owner = (org.bukkit.plugin.Plugin) java.lang.reflect.Proxy.newProxyInstance(ShimNetherTravelProbe.class.getClassLoader(),
                new Class<?>[] {org.bukkit.plugin.Plugin.class}, (p, m, a) -> switch (m.getName()) {
                    case "isEnabled" -> true;
                    case "getName", "toString" -> "Probe";
                    case "hashCode" -> 7;
                    case "equals" -> p == a[0];
                    default -> null;
                });
        var handlers = (org.bukkit.event.HandlerList) type.getMethod("getHandlerList").invoke(null);
        handlers.register(new org.bukkit.plugin.RegisteredListener(new org.bukkit.event.Listener() {}, (l, e) -> {
            if (type.isInstance(e)) body.accept((E) e);
        }, org.bukkit.event.EventPriority.NORMAL, owner, false));
    }

    private static boolean await(Supplier<Boolean> done) throws InterruptedException {
        long end = System.nanoTime() + 60_000_000_000L;
        while (!done.get()) {
            if (System.nanoTime() > end) return false;
            server.tick(1);
            Thread.sleep(5);
        }
        return true;
    }

    private static Entity spawn(EntityType<?> type) {
        return region(() -> {
            Entity e = type.create(level);
            e.moveTo(at.x() + 2.5, at.y(), at.z() + 2.5, 30.0F, 0.0F);
            if (!level.addFreshEntity(e, SpawnReason.CUSTOM)) throw new IllegalStateException("not added");
            return e;
        });
    }

    /** 시험 하나: 실패는 이름과 함께 남기고 다음으로 간다. */
    private interface Body { void run() throws Exception; }

    private static void part(String name, Body body) {
        try {
            body.run();
        } catch (Throwable t) {
            var sw = new java.io.StringWriter();
            (t.getCause() != null ? t.getCause() : t).printStackTrace(new java.io.PrintWriter(sw));
            OUT.add(name + " threw " + sw.toString().lines().limit(9).toList());
        }
    }

    public static List<String> run() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).multiWorld(true).plugin(CompatTestPlugin.class).start();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            plugin = server.plugin(CompatTestPlugin.class);
            var tp = server.join("Mover");
            server.awaitPlayersTicking();
            var loc = tp.player().location();
            at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
            level = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle();
            nether = world("below");
            List<String> asked = new CopyOnWriteArrayList<>();
            listen(org.bukkit.event.entity.EntityPortalEvent.class, e -> asked.add(e.getEntityType() + " " + e.getTo().getWorld().getName() + " " + e.getSearchRadius()));
            listen(org.bukkit.event.player.PlayerPortalEvent.class, e -> asked.add("PLAYER " + e.getTo().getWorld().getName() + " " + e.getSearchRadius() + " " + e.getCanCreatePortal()));

            for (boolean main : new boolean[] {true, false}) {
                String who = main ? "main: " : "region: ";
                part(who + "no portal", () -> {
                    Entity e = spawn(EntityType.PIG);
                    Object r = go(main, e);
                    check(who + "no portal", null, r);
                    server.tick(5);
                    check(who + "stays", true, region(() -> !e.isRemoved() && e.level() == level));
                });
            }
            check("asked", List.of("PIG below 16", "PIG below 16"), List.copyOf(asked));

            int px = Math.floorDiv(at.x(), 8) + 5, pz = Math.floorDiv(at.z(), 8) + 1;
            part("portal", () -> main(() -> { portal(nether.getWorld(), px, 70, pz); return null; }));
            // Paper 1.20.1: 포털에 닿은 적이 없는 엔티티는 닿을 자리를 셈하다 NullPointerException(portalEntrancePos)
            part("never in a portal", () -> {
                Entity e = spawn(EntityType.PIG);
                Object r;
                try {
                    r = go(true, e);
                } catch (NullPointerException same) {
                    r = "NPE";
                }
                check("never in a portal", "NPE", r);
                check("never in a portal: stays", true, region(() -> !e.isRemoved() && e.level() == level));
            });
            for (boolean loaded : new boolean[] {true, false}) for (boolean main : new boolean[] {true, false}) {
                String who = (main ? "main" : "region") + (loaded ? " loaded: " : " unloaded: ");
                part(who, () -> {
                    if (!loaded) check(who + "chunk goes down", true, down(nether, px, pz));
                    Entity e = spawn(EntityType.PIG);
                    Object r = enter(main, e, nether);
                    check(who + "returned", e, r);
                    check(who + "arrives in the portal", true, await(() -> inPortal(e, px, pz)));
                    check(who + "left", true, region(() -> level.getWorld().getEntity(e.getUUID()) == null));
                });
            }
            part("no portal, unloaded", () -> {   // 저장된 관심 지점만 보고 없다고 한다 — 청크를 올리지 않는다
                ServerLevel empty = world("empty");
                check("empty goes down", true, down(empty, px, pz));
                for (boolean main : new boolean[] {true, false}) {
                    Entity e = spawn(EntityType.PIG);
                    check("no portal, unloaded: main=" + main, null, enter(main, e, empty));
                }
                check("empty stays down", false, empty.getWorld().isChunkLoaded(px >> 4, pz >> 4));
            });
            // 플레이어는 지옥문이 없으면 만든다. 두 번째는 앞서 만든 것이 안 올라온 청크에 있다
            for (boolean main : new boolean[] {true, false}) {
                String who = "player " + (main ? "main: " : "region: ");
                part(who, () -> {
                    ServerLevel to = world(main ? "made" : "made2");
                    var walker = server.join(main ? "WalkerA" : "WalkerB");
                    server.awaitPlayersTicking();
                    var bukkit = (CraftPlayer) Bukkit.getPlayer(walker.name());
                    var home = bukkit.getLocation();
                    int[] made = null;
                    for (int round = 0; round < 2; round++) {
                        String now = who + round + " ";
                        check(now + "goes down", true, down(to, home.getBlockX() >> 3, home.getBlockZ() >> 3));
                        asked.clear();
                        Entity p = bukkit.getHandle();
                        check(now + "returned", true, enter(main, p, to) != null);
                        check(now + "arrives in a portal", true, await(() -> bukkit.getWorld().equals(to.getWorld()) && standsInPortal(to, bukkit.getLocation())));
                        check(now + "asked", List.of("PLAYER " + to.getWorld().getName() + " 16 true"), List.copyOf(asked));
                        var l = bukkit.getLocation();
                        int[] cell = {l.getBlockX(), l.getBlockY(), l.getBlockZ()};
                        if (made != null) check(now + "same portal", java.util.Arrays.toString(made), java.util.Arrays.toString(cell));
                        made = cell;
                        var back = bukkit.teleportAsync(home);
                        await(back::isDone);
                        await(() -> bukkit.getWorld().equals(level.getWorld()));
                        server.awaitPlayersTicking();
                    }
                });
            }
        } finally {
            server.close();
        }
        return OUT;
    }

    private static ServerLevel world(String name) {
        World w = Bukkit.createWorld(new org.bukkit.WorldCreator(name).environment(World.Environment.NETHER).type(org.bukkit.WorldType.FLAT));
        w.setKeepSpawnInMemory(false);
        return ((CraftWorld) w).getHandle();
    }

    /** 그 블록 자리의 청크가 내려갈 때까지. */
    private static boolean down(ServerLevel l, int x, int z) throws InterruptedException {
        return await(() -> !l.getWorld().isChunkLoaded(x >> 4, z >> 4));
    }

    private static Entity go(boolean main, Entity e) { return main ? main(() -> e.changeDimension(nether)) : region(() -> e.changeDimension(nether)); }

    /** 포털에 닿았다고 알린 뒤 보낸다(Paper 와 같은 순서). */
    private static Entity enter(boolean main, Entity e, ServerLevel to) {
        Supplier<Entity> task = () -> {
            try {   // 전체 껍데기에만 있는 메서드
                Entity.class.getMethod("handleInsidePortal", net.minecraft.core.BlockPos.class)
                        .invoke(e, new net.minecraft.core.BlockPos(at.x() + 2, at.y(), at.z() + 2));
            } catch (ReflectiveOperationException x) {
                throw new IllegalStateException(x);
            }
            return e.changeDimension(to);
        };
        return main ? main(task) : region(task);
    }

    private static boolean standsInPortal(ServerLevel to, org.bukkit.Location l) {
        var pos = new org.domi.furnace.api.world.BlockPos(l.getBlockX(), l.getBlockY(), l.getBlockZ());
        return server.await(to.getWorld().furnaceHandle().scheduler(pos).submit(() -> to.getWorld().getBlockAt(pos.x(), pos.y(), pos.z()).getType() == Material.NETHER_PORTAL));
    }

    private static boolean inPortal(Entity e, int px, int pz) {
        return server.await(nether.getWorld().furnaceHandle().scheduler(new org.domi.furnace.api.world.BlockPos(px, 71, pz)).submit(() -> {
            var b = nether.getWorld().getEntity(e.getUUID());
            if (b == null) return false;
            var l = b.getLocation();
            return l.getBlockX() >= px + 1 && l.getBlockX() <= px + 2 && l.getBlockZ() == pz && l.getY() >= 71 && l.getY() < 74;
        }));
    }

    /** x 방향으로 놓인 포털(안쪽 2×3). */
    private static void portal(World w, int x, int y, int z) {
        for (int dx = 0; dx <= 3; dx++) for (int dy = 0; dy <= 4; dy++) {
            if (dx == 0 || dx == 3 || dy == 0 || dy == 4) w.getBlockAt(x + dx, y + dy, z).setType(Material.OBSIDIAN, false);
        }
        for (int dx = 1; dx <= 2; dx++) for (int dy = 1; dy <= 3; dy++) w.getBlockAt(x + dx, y + dy, z).setType(Material.NETHER_PORTAL, false);
    }
}
