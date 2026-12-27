package org.domi.furnace.compat.shimgen.o3;

import ca.spottedleaf.concurrentutil.executor.standard.PrioritisedExecutor.PrioritisedTask;
import ca.spottedleaf.concurrentutil.executor.standard.PrioritisedExecutor.Priority;
import io.papermc.paper.chunk.system.io.RegionFileIOThread;
import io.papermc.paper.chunk.system.io.RegionFileIOThread.RegionFileType;
import io.papermc.paper.chunk.system.scheduling.ChunkTaskScheduler;
import io.papermc.paper.util.MCUtil;
import io.papermc.paper.world.ChunkEntitySlices;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunk;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.EntityType;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;
import org.domi.furnace.test.FurnaceTestServer;

/** 청크 엔진 내부 — shim 쪽. {@link ChunkEngineShellTest} 가 따로 된 로더에서 부른다. Paper 몸통에만 있는 멤버는 반사로 부른다. */
public final class ShimChunkEngineProbe {
    private ShimChunkEngineProbe() {}

    static final List<String> OUT = new ArrayList<>();

    static void check(String what, Object expected, Object actual) {
        if (!Objects.deepEquals(expected, actual)) OUT.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    interface Body { void run() throws Exception; }

    static void part(String name, Body body) {
        try {
            body.run();
        } catch (Throwable t) {
            var sw = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(sw));
            OUT.add(name + " threw: " + sw);
        }
    }

    static void refused(String what, Class<? extends Throwable> type, Body body) {
        try {
            body.run();
            OUT.add(what + ": must throw " + type.getSimpleName());
        } catch (Throwable t) {
            if (!type.isInstance(t)) OUT.add(what + ": threw " + t);
        }
    }

    @SuppressWarnings("unchecked")
    static <T> T call(Object self, Class<?> owner, String name, Class<?>[] types, Object... args) throws Exception {
        Method m = owner.getDeclaredMethod(name, types);
        m.setAccessible(true);
        try {
            return (T) m.invoke(self, args);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof Exception x) throw x;
            throw e;
        }
    }

    /** 그 청크를 가진 스레드에서 돌린다. */
    static void at(FurnaceTestServer server, ServerLevel level, ChunkPos chunk, Body body) throws Exception {
        CompletableFuture<Void> done = new CompletableFuture<>();
        level.getWorld().furnaceHandle().scheduler(new org.domi.furnace.api.world.BlockPos(chunk.x << 4, 0, chunk.z << 4)).execute(() -> {
            try {
                body.run();
                done.complete(null);
            } catch (Throwable t) {
                done.completeExceptionally(t);
            }
        });
        waitFor(server, done::isDone);
        done.get(10, TimeUnit.SECONDS);
    }

    static void waitFor(FurnaceTestServer server, java.util.function.BooleanSupplier done) throws Exception {
        for (int i = 0; i < 400 && !done.getAsBoolean(); i++) {
            server.tick(1);
            Thread.sleep(5);
        }
    }

    public static List<String> run() {
        OUT.clear();
        FurnaceTestServer server = null;
        try {
            server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).multiWorld(true).start();
            Bukkit.setServer(CraftServer.INSTANCE);
            body(server);
        } catch (Throwable t) {
            part("setup", () -> { throw new RuntimeException(t); });
        } finally {
            if (server != null) server.close();
        }
        return List.copyOf(OUT);
    }

    private static void body(FurnaceTestServer server) throws Exception {
        server.join("Walker");
        server.awaitPlayersTicking();
        ServerLevel level = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle();
        ChunkPos here = ((CraftPlayer) Bukkit.getOnlinePlayers().iterator().next()).getHandle().chunkPosition();
        part("radius", ShimChunkEngineProbe::radius);
        part("tasks", () -> tasks(server, level, here));
        part("region io", () -> regionIo(((CraftWorld) new org.bukkit.WorldCreator("store").type(org.bukkit.WorldType.FLAT).createWorld()).getHandle()));
        part("slices", () -> slices(server, level, here));
        part("holders", () -> at(server, level, here, () -> holders(level, here)));
        part("cleaner", ShimChunkEngineProbe::cleaner);
    }

    /** Paper 1.20.1 의 읽는 반경 표: 지형 구조 시작은 0, 장식은 8 청크 둘레의 구조까지. */
    private static void radius() {
        check("radius EMPTY", 0, ChunkTaskScheduler.getAccessRadius(ChunkStatus.EMPTY));
        check("radius NOISE at least its own range", true, ChunkTaskScheduler.getAccessRadius(ChunkStatus.NOISE) >= ChunkStatus.NOISE.getRange());
        check("radius of FULL status", ChunkTaskScheduler.getAccessRadius(ChunkStatus.FULL), ChunkTaskScheduler.getAccessRadius(FullChunkStatus.FULL));
        check("radius of entity ticking", ChunkTaskScheduler.getAccessRadius(ChunkStatus.FULL) + 2, ChunkTaskScheduler.getAccessRadius(FullChunkStatus.ENTITY_TICKING));
        int max = 0;
        for (ChunkStatus s : ChunkStatus.getStatusList()) max = Math.max(max, ChunkTaskScheduler.getAccessRadius(s));
        check("max radius", max, ChunkTaskScheduler.getMaxAccessRadius());
    }

    private static void tasks(FurnaceTestServer server, ServerLevel level, ChunkPos here) throws Exception {
        ChunkTaskScheduler s = level.chunkTaskScheduler;
        List<String> ran = new ArrayList<>();
        at(server, level, here, () -> {
            s.scheduleChunkTask(here.x, here.z, () -> ran.add("normal"));
            PrioritisedTask low = s.scheduleChunkTask(here.x, here.z, () -> ran.add("low"), Priority.LOW);
            PrioritisedTask gone = s.scheduleChunkTask(here.x, here.z, () -> ran.add("cancelled"), Priority.HIGHEST);
            s.scheduleChunkTask(here.x, here.z, () -> ran.add("high"), Priority.HIGH);
            PrioritisedTask held = s.createChunkTask(here.x, here.z, () -> ran.add("held"));
            check("nothing runs while queued", List.of(), List.copyOf(ran));
            check("priority", Priority.LOW, low.getPriority());
            check("raise", true, low.raisePriority(Priority.HIGHER));
            check("raised", Priority.HIGHER, low.getPriority());
            check("cancel", true, gone.cancel());
            check("cancel again", false, gone.cancel());
            check("cancelled priority", Priority.COMPLETING, gone.getPriority());
            s.executeTasksUntil(() -> ran.size() >= 2);
            check("by priority", List.of("low", "high"), List.copyOf(ran));
            check("one more", true, s.executeMainThreadTask());
            check("no more", false, s.executeMainThreadTask());
            check("order", List.of("low", "high", "normal"), List.copyOf(ran));
            check("held execute", true, held.execute());
            check("held once", false, held.queue());
            refused("priority must be valid", IllegalArgumentException.class, () -> s.scheduleChunkTask(here.x, here.z, () -> {}, Priority.COMPLETING));
        });
        AtomicInteger outside = new AtomicInteger();
        List<Boolean> owned = java.util.Collections.synchronizedList(new ArrayList<>());
        s.scheduleChunkTask(here.x, here.z, () -> {
            owned.add(io.papermc.paper.util.TickThread.isTickThreadFor(level, here.x, here.z));
            outside.incrementAndGet();
        });
        s.scheduleChunkTask(() -> {
            owned.add(Bukkit.isPrimaryThread());
            outside.incrementAndGet();
        });
        waitFor(server, () -> outside.get() == 2);
        check("queued from another thread run on the owner", List.of(true, true), List.copyOf(owned));
    }

    private static void regionIo(ServerLevel level) throws Exception {
        refused("init twice", IllegalStateException.class, () -> RegionFileIOThread.init(1));
        refused("close", UnsupportedNmsCall.class, () -> RegionFileIOThread.close(true));
        int x = 700, z = -701;
        long before = RegionFileIOThread.getTasksScheduled()[0];
        for (RegionFileType type : RegionFileType.values()) {
            CompoundTag t = new CompoundTag();
            t.putInt("DataVersion", 3465);
            t.putString("probe", type.name());
            if (type == RegionFileType.CHUNK_DATA) {
                t.putInt("xPos", x);
                t.putInt("zPos", z);
            } else if (type == RegionFileType.ENTITY_DATA) t.putIntArray("Position", new int[] {x, z});
            RegionFileIOThread.scheduleSave(level, x, z, t, type, Priority.LOW);
            CompoundTag back = RegionFileIOThread.loadData(level, x, z, type, Priority.HIGH);
            check("saved " + type, type.name(), back == null ? null : back.getString("probe"));
        }
        RegionFileIOThread.flush();
        check("scheduled", true, RegionFileIOThread.getTasksScheduled()[0] >= before + 3);
        check("all done", RegionFileIOThread.getTasksScheduled()[0], RegionFileIOThread.getExecutedTasks()[0]);
        check("no pending write", null, RegionFileIOThread.getPendingWrite(level, x, z, RegionFileType.CHUNK_DATA));
        check("no pending priority", Priority.COMPLETING, RegionFileIOThread.getPriority(level, x, z, RegionFileType.CHUNK_DATA));

        // Paper 몸통: 세 종류를 한꺼번에 읽는다
        CompletableFuture<Object> all = new CompletableFuture<>();
        RegionFileIOThread.class.getMethod("loadAllChunkData", ServerLevel.class, int.class, int.class, java.util.function.Consumer.class, boolean.class)
                .invoke(null, level, x, z, (java.util.function.Consumer<Object>) all::complete, false);
        Object data = all.get(20, TimeUnit.SECONDS);
        for (RegionFileType type : RegionFileType.values()) {
            CompoundTag t = (CompoundTag) data.getClass().getMethod("getData", RegionFileType.class).invoke(data, type);
            check("loadAll " + type, type.name(), t == null ? null : t.getString("probe"));
        }
        for (RegionFileType type : RegionFileType.values()) RegionFileIOThread.scheduleSave(level, x, z, null, type);
        check("deleted", null, RegionFileIOThread.loadData(level, x, z, RegionFileType.CHUNK_DATA, Priority.NORMAL));
    }

    private static void slices(FurnaceTestServer server, ServerLevel level, ChunkPos here) throws Exception {
        at(server, level, here, () -> {
            Entity cow = spawn(level, here, EntityType.COW), stand = spawn(level, here, EntityType.ARMOR_STAND);
            var box = new net.minecraft.world.phys.AABB(here.getMinBlockX(), -64, here.getMinBlockZ(), here.getMaxBlockX() + 1, 320, here.getMaxBlockZ() + 1);

            ChunkEntitySlices view = level.getEntityLookup().getChunk(here.x, here.z);
            check("view sees the cow", true, view.getAllEntities().contains(cow));
            check("view is not empty", false, view.isEmpty());
            refused("view takes no entities", UnsupportedNmsCall.class, () -> view.addEntity(cow, 0));
            List<Entity> cows = new ArrayList<>();
            view.getEntities(net.minecraft.world.entity.EntityType.COW, box, cows, e -> true);
            check("by type", true, cows.contains(cow) && !cows.contains(stand));
            CompoundTag saved = view.save();
            check("saved position", List.of(here.x, here.z), saved == null ? null : List.of(saved.getIntArray("Position")[0], saved.getIntArray("Position")[1]));
            check("saved entities without the player", true, saved != null && saved.getList("Entities", 10).toString().contains("minecraft:cow")
                    && !saved.getList("Entities", 10).toString().contains("minecraft:player"));

            ChunkEntitySlices mine = new ChunkEntitySlices(level, here.x, here.z, FullChunkStatus.FULL, level.getMinSection(), level.getMaxSection() - 1);
            check("own empty", true, mine.isEmpty());
            check("own save of nothing", null, mine.save());
            int section = SectionPos.blockToSectionCoord(cow.getBlockY());
            check("own add", true, mine.addEntity(cow, section));
            check("own add twice", false, mine.addEntity(cow, section));
            ChunkEntitySlices other = new ChunkEntitySlices(level, here.x, here.z, FullChunkStatus.FULL, level.getMinSection(), level.getMaxSection() - 1);
            mine.mergeInto(other);
            check("merged", List.of(cow), other.getAllEntities());
            check("own remove", true, mine.removeEntity(cow, section));
            check("own remove twice", false, mine.removeEntity(cow, section));

            List<Entity> found = new ArrayList<>();
            var byClass = (net.minecraft.world.level.entity.EntityTypeTest<Entity, Entity>) call(null, net.minecraft.world.level.entity.EntityTypeTest.class, "forClass",
                    new Class<?>[] {Class.class}, Entity.class);
            var abort = (net.minecraft.util.AbortableIterationConsumer.Continuation) net.minecraft.util.AbortableIterationConsumer.Continuation.class.getField("ABORT").get(null);
            level.getEntityLookup().get(byClass, e -> {
                found.add(e);
                return abort;
            });
            check("lookup by class, stops at the first", 1, found.size());
            check("lookup copy", true, List.of(level.getEntityLookup().getAllCopy()).contains(stand));
            ((CraftEntity) cow.getBukkitEntity()).remove();
            ((CraftEntity) stand.getBukkitEntity()).remove();
        });
    }

    private static Entity spawn(ServerLevel level, ChunkPos at, EntityType type) {
        return ((CraftEntity) level.getWorld().spawnEntity(new Location(level.getWorld(), at.getMinBlockX() + 8.5, 100, at.getMinBlockZ() + 8.5), type)).getHandle();
    }

    private static void holders(ServerLevel level, ChunkPos here) throws Exception {
        var holders = level.chunkTaskScheduler.chunkHolderManager;
        var holder = holders.getChunkHolder(here.x, here.z);
        check("status", FullChunkStatus.ENTITY_TICKING, holder.getChunkStatus());
        check("loaded chunk may not unload", "ticket_level", holder.isSafeToUnload());
        LevelChunk chunk = level.getChunk(here.x, here.z);
        check("chunk's own holder", holder, chunk.getChunkHolder());
        check("neighbours only read a full chunk", true, holder.getChunkForNeighbourAccess() instanceof net.minecraft.world.level.chunk.ImposterProtoChunk i && i.getWrapped() == chunk);
        Object near = chunk.getPlayerGeneralAreaCache();
        check("near players", 1, near == null ? null : call(near, near.getClass(), "size", new Class<?>[0]));
        String json = holder.getDebugJson().toString();
        check("debug of the holder: " + json, true, json.contains("" + here.x) && json.contains("" + here.z));
        check("debug of all", true, holders.getDebugJson().toString().length() > 100);
        ChunkTaskScheduler.pushChunkWait(level, here.x, here.z);
        check("waits", 1, ChunkTaskScheduler.getChunkInfos().length);
        ChunkTaskScheduler.popChunkWait();
        check("no waits", 0, ChunkTaskScheduler.getChunkInfos().length);
        check("debug report", true, ((java.util.List<?>) List.of(holders.getChunkHolders())).size() > 0);
    }

    private static void cleaner() throws Exception {
        CountDownLatch ran = new CountDownLatch(1);
        AtomicInteger times = new AtomicInteger();
        Object obj = new Object();
        Runnable now = MCUtil.registerCleaner(obj, () -> {
            times.incrementAndGet();
            ran.countDown();
        });
        now.run();
        now.run();
        check("cleaner ran", true, ran.await(10, TimeUnit.SECONDS));
        List<String> cleaned = java.util.Collections.synchronizedList(new ArrayList<>());
        CountDownLatch two = new CountDownLatch(2);
        List<String> list = new ArrayList<>(List.of("a", "b"));
        MCUtil.registerListCleaner(obj, list, (String s) -> {
            cleaned.add(s);
            two.countDown();
        }).run();
        check("list cleaner ran", true, two.await(10, TimeUnit.SECONDS));
        check("list cleaned", List.of("a", "b"), List.copyOf(cleaned));
        check("once", 1, times.get());
        java.lang.ref.Reference.reachabilityFence(obj);
    }
}
