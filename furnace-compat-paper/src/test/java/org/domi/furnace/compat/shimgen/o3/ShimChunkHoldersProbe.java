package org.domi.furnace.compat.shimgen.o3;

import ca.spottedleaf.concurrentutil.executor.standard.PrioritisedExecutor;
import ca.spottedleaf.moonrise.patches.chunk_system.scheduling.ChunkTaskScheduler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.nms.NmsTickets;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.compat.paper.fixtures.JarCompiler;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 청크 스케줄러·자리·거리 관리자·관심 지점 묶음(2026-12-22) — shim 쪽. {@link ChunkHoldersShellTest} 가 따로 된 로더(전체 껍데기 jar 가 앞)에 올려 부른다.
 * 티켓은 거는 플러그인이 주인이라 시험 플러그인의 메서드를 거쳐 부른다.
 */
public final class ShimChunkHoldersProbe {

    private static final List<String> OUT = new ArrayList<>();
    private static Method through;

    private ShimChunkHoldersProbe() {}

    private static void check(String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) OUT.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    public static List<String> run() {
        OUT.clear();
        FurnaceTestServer server = null;
        try {
            Path jar = JarCompiler.jar(Files.createTempDirectory("holders").resolve("holders.jar"), "name: Holders\nversion: '1'\nmain: holders.Main\napi-version: '1.21'\n", Map.of(
                    "holders.Main", "package holders; public final class Main extends org.bukkit.plugin.java.JavaPlugin {}",
                    "holders.Calls", "package holders; public final class Calls { public static Object call(java.lang.reflect.Method m, Object self, Object[] args) throws Exception { return m.invoke(self, args); } }"), Set.of());
            server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).pluginJar(jar).start();
            Bukkit.setServer(CraftServer.INSTANCE);
            through = Bukkit.getPluginManager().getPlugin("Holders").getClass().getClassLoader().loadClass("holders.Calls").getMethod("call", Method.class, Object.class, Object[].class);
            body(server);
        } catch (Throwable t) {
            var sw = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(sw));
            OUT.add("threw: " + sw);
        } finally {
            if (server != null) server.close();
        }
        return List.copyOf(OUT);
    }

    private static Method find(Class<?> type, String name, Object... args) throws NoSuchMethodException {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            search:
            for (Method m : c.getDeclaredMethods()) {
                if (!m.getName().equals(name) || m.getParameterCount() != args.length || m.isBridge()) continue;
                for (int i = 0; i < args.length; i++) {
                    Class<?> t = java.lang.invoke.MethodType.methodType(m.getParameterTypes()[i]).wrap().returnType();
                    if (args[i] != null && !t.isInstance(args[i])) continue search;
                }
                m.setAccessible(true);
                return m;
            }
        }
        throw new NoSuchMethodException(type.getName() + "#" + name + "/" + args.length);
    }

    /** 얇은 컴파일 틀에 없는 Paper 멤버를 플러그인 코드에서 부른다. */
    @SuppressWarnings("unchecked")
    private static <T> T go(Object self, String name, Object... args) throws Exception {
        try {
            return (T) through.invoke(null, find(self instanceof Class<?> k ? k : self.getClass(), name, args), self instanceof Class<?> ? null : self, args);
        } catch (InvocationTargetException e) {
            Throwable t = e;
            while (t instanceof InvocationTargetException && t.getCause() != null) t = t.getCause();
            throw new IllegalStateException(name + ": " + t, t);
        }
    }

    private interface Body {
        void run() throws Exception;
    }

    /** 그 청크의 주인 스레드에서. */
    private static void at(FurnaceTestServer server, ServerLevel level, int cx, int cz, Body body) throws Exception {
        CompletableFuture<Void> done = new CompletableFuture<>();
        level.getWorld().furnaceHandle().scheduler(new org.domi.furnace.api.world.BlockPos(cx << 4, 0, cz << 4)).execute(() -> {
            try {
                body.run();
                done.complete(null);
            } catch (Throwable t) {
                done.completeExceptionally(t);
            }
        });
        for (int i = 0; i < 200 && !done.isDone(); i++) {
            server.tick(1);
            Thread.sleep(5);
        }
        done.get(10, TimeUnit.SECONDS);
    }

    private static void body(FurnaceTestServer server) throws Exception {
        var joined = server.join("Holder");
        server.tick(5);
        ServerPlayer player = ((org.bukkit.craftbukkit.entity.CraftPlayer) Compat.player(joined.player())).getHandle();
        CraftWorld world = (CraftWorld) Compat.player(joined.player()).getWorld();
        ServerLevel level = world.getHandle();
        int px = player.chunkPosition().x, pz = player.chunkPosition().z;
        server.loadChunk(px, pz);
        var cache = level.getChunkSource();
        ChunkTaskScheduler scheduler = go(level, "moonrise$getChunkTaskScheduler");
        check("one scheduler per level", true, scheduler == level.furnaceChunkScheduler() && scheduler.world == level);
        at(server, level, px, pz, () -> holders(level, player, scheduler, px, pz));   // 보낸 청크 목록은 그 플레이어의 주인 스레드가 읽는다
        tickets(server, level, scheduler, px, pz);

        Object dm = cache.chunkMap.getDistanceManager();
        check("natural spawn chunks around one player", 17 * 17, go(dm, "getNaturalSpawnChunkCount"));
        check("spawn range", true, go(dm, "hasPlayersNearby", ChunkPos.asLong(px + 8, pz - 8)));
        check("outside the spawn range", false, go(dm, "hasPlayersNearby", ChunkPos.asLong(px + 9, pz)));
        go(cache, "move", player);   // 서버가 스스로 따라간다
        check("no main thread work left", false, go(cache, "runDistanceManagerUpdates"));

        int far = 900;
        CompletableFuture<List<?>> loaded = new CompletableFuture<>();
        go(level, "moonrise$loadChunksAsync", far, far + 1, far, far, PrioritisedExecutor.Priority.NORMAL, (Consumer<List<?>>) loaded::complete);
        for (int i = 0; i < 400 && !loaded.isDone(); i++) {
            server.tick(1);
            Thread.sleep(5);
        }
        check("chunks loaded together", 2, loaded.get(5, TimeUnit.SECONDS).size());
        poi(server, level, px, pz);
    }

    private static void holders(ServerLevel level, ServerPlayer player, ChunkTaskScheduler scheduler, int px, int pz) throws Exception {
        var cache = level.getChunkSource();
        var manager = scheduler.chunkHolderManager;
        long key = ChunkPos.asLong(px, pz);
        var h = manager.getChunkHolder(key);
        check("no holder for an unloaded chunk", null, manager.getChunkHolder(5000, 5000));
        check("chunk", level.getChunk(px, pz), h.getCurrentChunk());
        check("completion", ChunkStatus.FULL, h.getLastChunkCompletion().genStatus());
        check("status", FullChunkStatus.ENTITY_TICKING, h.getChunkStatus());
        check("ticket level", 31, h.getTicketLevel());
        check("holder count", manager.size(), manager.getChunkHolders().size());
        var vanilla = cache.chunkMap.getVisibleChunkIfPresent(key);
        check("both views are one holder", h, go(vanilla, "moonrise$getRealChunkHolder"));
        check("vanilla ticket level", 31, go(vanilla, "getTicketLevel"));
        check("latest status", ChunkStatus.FULL, go(vanilla, "getLatestStatus"));
        check("persisted status", ChunkStatus.FULL, go(vanilla, "getPersistedStatus"));
        check("chunk at a status", level.getChunk(px, pz), go(vanilla, "getChunkIfPresent", ChunkStatus.FULL));
        check("full chunk", level.getChunk(px, pz), go(vanilla, "moonrise$getFullChunk"));
        check("sent", true, go(vanilla, "moonrise$hasChunkBeenSent", player));
        check("seen by", List.of(player), go(vanilla, "moonrise$getPlayers", false));
        check("not on the view border", List.of(), go(vanilla, "moonrise$getPlayers", true));
        check("position ticks", true, go(cache, "isPositionTicking", key));
        check("chunk for lighting", level.getChunk(px, pz), go(cache, "getChunkForLighting", px, pz));
        check("entity ticks", true, go(player, "isTicking"));
    }

    private static void tickets(FurnaceTestServer server, ServerLevel level, ChunkTaskScheduler scheduler, int px, int pz) throws Exception {
        var manager = scheduler.chunkHolderManager;
        Object dm = level.getChunkSource().chunkMap.getDistanceManager();
        ChunkPos pos = new ChunkPos(700, 700);
        check("no ticket", "no_ticket", go(dm, "getTicketDebugString", pos.toLong()));
        check("new ticket", true, go(dm, "addRegionTicketAtDistance", TicketType.PLUGIN, pos, 2, Unit.INSTANCE));
        check("same ticket again", false, go(dm, "addRegionTicketAtDistance", TicketType.PLUGIN, pos, 2, Unit.INSTANCE));
        check("held by the server", 1, NmsTickets.countAt(level, pos));
        String shown = go(dm, "getTicketDebugString", pos.toLong());
        check("ticket text " + shown, true, shown.startsWith("Ticket[plugin 31"));
        check("removed", true, go(dm, "removeRegionTicketAtDistance", TicketType.PLUGIN, pos, 2, Unit.INSTANCE));
        check("already gone", false, go(dm, "removeRegionTicketAtDistance", TicketType.PLUGIN, pos, 2, Unit.INSTANCE));

        go(level.getChunkSource(), "updateChunkForced", pos, true);
        check("forced", List.of(pos), NmsTickets.valuesAt(level, TicketType.FORCED, pos));
        go(level.getChunkSource(), "updateChunkForced", pos, false);
        check("no longer forced", 0, NmsTickets.countAt(level, pos));

        go(manager, "addTicketAtLevel", TicketType.PLUGIN, pos.x, pos.z, 33, Unit.INSTANCE);
        check("swapped", true, go(manager, "addIfRemovedTicket", pos.toLong(), TicketType.UNKNOWN, 33, pos, TicketType.PLUGIN, 33, Unit.INSTANCE));
        check("copy of the tickets", 1, manager.getTicketsCopy().get(pos.toLong()).size());
        go(dm, "removeAllTicketsFor", TicketType.UNKNOWN, 33, pos);
        check("all gone", true, manager.getTicketsCopy().isEmpty());
        check("ticks near the player", true, go(dm, "inEntityTickingRange", ChunkPos.asLong(px, pz)));
        check("does not tick far away", false, go(dm, "inBlockTickingRange", ChunkPos.asLong(5000, 5000)));
    }

    private static void poi(FurnaceTestServer server, ServerLevel level, int px, int pz) throws Exception {
        PoiManager poi = level.getPoiManager();
        BlockPos pos = new BlockPos((px << 4) + 5, 70, (pz << 4) + 6), other = pos.above(3);
        long section = SectionPos.asLong(pos);
        Holder<PoiType> bell = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.POINT_OF_INTEREST_TYPE).getHolderOrThrow(PoiTypes.MEETING);
        int max = bell.value().maxTickets();
        at(server, level, px, pz, () -> {
            poi.add(pos, bell);
            Optional<Object> got = go(poi, "getOrLoad", section);
            Object s = got.orElseThrow();
            check("poi read", Optional.of(bell), go(s, "getType", pos));
            check("free places", max, go(s, "getFreeTickets", pos));
            check("nobody took a place yet", false, go(poi, "isVillageCenter", section));
            Predicate<Holder<PoiType>> bells = t -> t.is(PoiTypes.MEETING);
            Predicate<BlockPos> any = p -> true;
            check("closest", pos, go(Class.forName("io.papermc.paper.util.PoiAccess"), "findClosestPoiDataPosition", poi, bells, any, pos.offset(10, 0, 0), 32, 1024.0,
                    PoiManager.Occupancy.ANY, true));

            // 구역에 쓴 것이 서버로 간다
            go(s, "add", other, bell);
            check("added through a section", Optional.of(bell), poi.getType(other));
            poi.take(t -> true, (t, p) -> p.equals(pos), pos, 1);
            Object again = ((Optional<?>) go(poi, "getOrLoad", section)).orElseThrow();
            check("village center once a place is taken", true, go(poi, "isVillageCenter", section));
            check("taken place seen", max - 1, go(again, "getFreeTickets", pos));
            check("released through a section", true, go(again, "release", pos));
            check("free on the server", max, poi.getFreeTickets(pos));
            go(again, "remove", pos);
            check("removed through a section", Optional.empty(), poi.getType(pos));
            check("the other stays", Optional.of(bell), poi.getType(other));
            // 다른 region 의 구역은 Paper 의 스레드 확인이 그대로 막는다
            String refused = "";
            try {
                go(poi, "get", SectionPos.asLong(5000, 4, 5000));
            } catch (IllegalStateException e) {
                refused = e.getMessage();
            }
            check("another region " + refused, true, refused.contains("off-main"));
        });
    }
}
