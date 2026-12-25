package org.domi.furnace.compat.shimgen.o3;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.GameEventListener;
import net.minecraft.world.level.gameevent.PositionSource;
import net.minecraft.world.level.gameevent.PositionSourceType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.PrimaryLevelData;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.ScheduledTick;
import net.minecraft.world.ticks.TickPriority;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.util.BoundingBox;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/** 월드·청크의 남은 자리 — shim 쪽. {@link LevelRestShellTest} 가 따로 된 로더에서 부른다. Paper 몸통에만 있는 멤버는 반사로 부른다. */
public final class ShimLevelRestProbe {
    private ShimLevelRestProbe() {}

    private static final List<String> OUT = new ArrayList<>();
    private static final Class<?>[] NONE = {};

    static void check(String what, Object expected, Object actual) {
        if (!Objects.deepEquals(expected, actual)) OUT.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    interface Body { void run() throws Exception; }

    private static void part(String name, Body body) {
        try {
            body.run();
        } catch (Throwable t) {
            var sw = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(sw));
            OUT.add(name + " threw: " + sw);
        }
    }

    public static List<String> run() {
        OUT.clear();
        FurnaceTestServer server = null;
        try {
            server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
            Bukkit.setServer(CraftServer.INSTANCE);
            body(server);
        } catch (Throwable t) {
            part("setup", () -> { throw t instanceof Exception x ? x : new RuntimeException(t); });
        } finally {
            if (server != null) server.close();
        }
        return List.copyOf(OUT);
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
        CraftWorld world = (CraftWorld) Bukkit.getWorlds().get(0);
        ServerLevel level = world.getHandle();
        for (int x = 1; x <= 5; x++) for (int z = 1; z <= 5; z++) server.loadChunk(x, z);
        part("chunk ticks", () -> at(server, level, 3, 3, () -> chunkTicks(level)));
        part("stored ticks", ShimLevelRestProbe::storedTicks);
        part("game events", () -> at(server, level, 3, 3, () -> gameEvents(level)));
        part("scheduled functions", () -> scheduled(level));
        // 실제 서버는 켤 때 level.dat 값으로 넣는다(FurnaceMain)
        server.internals().world().regionizer().ownerOf(3, 3).level().world().wanderingTraderState(new org.domi.furnace.server.world.WanderingTraderState());
        part("level data", () -> levelData(level));
        part("scratch level data", ShimLevelRestProbe::scratchLevelData);
        part("loose chunk", () -> looseChunk(level));
        part("from proto chunk", () -> fromProtoChunk(level));
        part("empty chunk", () -> emptyChunk(level));
        part("light engine", () -> lightEngine(level));
        part("lookup", () -> at(server, level, 3, 3, () -> lookup(world, level)));
        part("region accessor", () -> at(server, level, 3, 3, () -> regionAccessor(world, level)));
        server.loadChunk(125, 125);
        check("two regions", true, server.internals().world().regionizer().ownerOf(3, 3) != server.internals().world().regionizer().ownerOf(125, 125));
        part("whole world", () -> at(server, level, 3, 3, () -> wholeWorld(world)));
        part("whole world on the global thread", () -> {
            CompletableFuture<Void> done = new CompletableFuture<>();
            var global = org.domi.furnace.api.Furnace.server().scheduler().global();
            global.execute(() -> {
                try (var access = global.openRegionAccess()) {   // Bukkit 동기 작업·명령이 여는 구간
                    wholeWorld(world);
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
        });
        part("tree", () -> at(server, level, 4, 4, () -> tree(world)));
        part("portal", () -> at(server, level, 3, 3, () -> portal(level)));
    }

    private static long now(ServerLevel level) { return level.getWorld().getGameTime(); }

    @SuppressWarnings("unchecked")
    private static LevelChunkTicks<Block> blocks(LevelChunk chunk) { return (LevelChunkTicks<Block>) chunk.getBlockTicks(); }

    @SuppressWarnings("unchecked")
    private static Holder<GameEvent> placed() throws Exception {
        return (Holder<GameEvent>) GameEvent.class.getField("BLOCK_PLACE").get(null);
    }

    // ---- 청크 예약 틱

    @SuppressWarnings("unchecked")
    private static void chunkTicks(ServerLevel level) {
        LevelChunk chunk = level.getChunk(3, 3);
        var ticks = (LevelChunkTicks<Block>) chunk.getBlockTicks();
        check("no ticks yet", 0, ticks.count());
        check("nothing to peek", null, ticks.peek());
        BlockPos a = new BlockPos(50, 70, 50), b = new BlockPos(51, 70, 50);
        level.scheduleTick(a, Blocks.STONE, 40);
        level.scheduleTick(b, Blocks.DIRT, 20);
        check("count", 2, ticks.count());
        check("hasScheduledTick", true, ticks.hasScheduledTick(a, Blocks.STONE));
        check("not for another block", false, ticks.hasScheduledTick(a, Blocks.DIRT));
        ScheduledTick<Block> first = ticks.peek();
        check("first is the earlier", b, first.pos());
        check("its block", Blocks.DIRT, first.type());
        check("its time", now(level) + 20, first.triggerTick());
        check("another chunk is empty", 0, blocks(level.getChunk(4, 3)).count());
        ListTag saved = ticks.save(now(level), t -> net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(t).toString());
        check("saved", 2, saved.size());
        CompoundTag one = saved.getCompound(0).getString("i").equals("minecraft:stone") ? saved.getCompound(0) : saved.getCompound(1);
        check("saved delay", 40, one.getInt("t"));
        check("saved x", 50, one.getInt("x"));
        ticks.removeIf(t -> t.type() == Blocks.STONE);
        check("removed", 1, ticks.count());
        check("polled", b, ticks.poll().pos());
        check("server queue is empty", false, level.getBlockTicks().hasScheduledTick(b, Blocks.DIRT));
        var fluids = (LevelChunkTicks<Fluid>) chunk.getFluidTicks();
        level.scheduleTick(a, Fluids.WATER, 5);
        check("fluid tick", List.of(Fluids.WATER), fluids.getAll().map(ScheduledTick::type).toList());
        fluids.removeIf(t -> true);
        check("fluid gone", 0, fluids.count());
    }

    private static void storedTicks() {
        CompoundTag t = new CompoundTag();
        t.putString("i", "minecraft:stone");
        t.putInt("x", 50);
        t.putInt("y", 70);
        t.putInt("z", 50);
        t.putInt("t", 7);
        t.putInt("p", -1);
        ListTag list = new ListTag();
        list.add(t);
        LevelChunkTicks<Block> ticks = LevelChunkTicks.load(list, org.domi.furnace.compat.nms.NmsChunkTicks::block, new ChunkPos(3, 3));
        check("waiting until unpacked", null, ticks.peek());
        check("counted", 1, ticks.count());
        ticks.unpack(100);
        check("unpacked time", 107L, ticks.peek().triggerTick());
        check("priority", TickPriority.HIGH, ticks.peek().priority());
    }

    // ---- 게임 이벤트

    private static void gameEvents(ServerLevel level) throws Exception {
        Vec3 here = new Vec3(56.5, 70.5, 56.5);
        List<String> heard = new ArrayList<>();
        GameEventListener listener = new GameEventListener() {
            @Override public PositionSource getListenerSource() {
                return new PositionSource() {
                    @Override public Optional<Vec3> getPosition(Level l) { return Optional.of(here); }
                    @Override public PositionSourceType<? extends PositionSource> getType() { return null; }
                };
            }
            @Override public int getListenerRadius() { return 8; }
            @Override public boolean handleGameEvent(ServerLevel l, Holder<GameEvent> event, GameEvent.Context context, Vec3 pos) {
                heard.add(event.unwrapKey().orElseThrow().location() + "@" + pos.x());
                return true;
            }
        };
        var registry = level.getChunk(3, 3).getListenerRegistry(SectionPos.blockToSectionCoord(70));
        check("empty", true, registry.isEmpty());
        registry.register(listener);
        check("registered", false, registry.isEmpty());
        level.getWorld().sendGameEvent(null, org.bukkit.GameEvent.BLOCK_PLACE, new org.bukkit.util.Vector(58, 70, 56));
        check("heard", List.of("minecraft:block_place@58.5"), List.copyOf(heard));
        level.getWorld().sendGameEvent(null, org.bukkit.GameEvent.BLOCK_PLACE, new org.bukkit.util.Vector(70, 70, 56));
        check("too far", 1, heard.size());
        List<GameEventListener> seen = new ArrayList<>();
        check("visits", true, registry.visitInRangeListeners(placed(), here, new GameEvent.Context(null, null), (l, p) -> seen.add(l)));
        check("visits the same object", true, seen.size() == 1 && seen.get(0) == listener);
        registry.unregister(listener);
        check("unregistered", true, registry.isEmpty());
        level.getWorld().sendGameEvent(null, org.bukkit.GameEvent.BLOCK_PLACE, new org.bukkit.util.Vector(58, 70, 56));
        check("silent afterwards", 1, heard.size());
    }

    // ---- 예약 함수·레벨 데이터

    private static PrimaryLevelData data(ServerLevel level) throws Exception { return (PrimaryLevelData) ShimPluginChunkProbe.<Object>go(level, "getLevelData"); }

    private static void scheduled(ServerLevel level) throws Exception {
        var queue = data(level).getScheduledEvents();
        check("one queue", true, queue == data(level).getScheduledEvents());
        check("no calls", 0, queue.getEventsIds().size());
        Class<?> type = Class.forName("net.minecraft.world.level.timers.FunctionCallback");
        var id = net.minecraft.resources.ResourceLocation.parse("test:later");
        Object callback = type.getConstructor(net.minecraft.resources.ResourceLocation.class).newInstance(id);
        @SuppressWarnings("unchecked")
        var typed = (net.minecraft.world.level.timers.TimerCallback<net.minecraft.server.MinecraftServer>) callback;
        long when = now(level) + 100_000;
        queue.schedule("test:later", when, typed);
        queue.schedule("test:later", when, typed);
        check("scheduled", java.util.Set.of("test:later"), java.util.Set.copyOf(queue.getEventsIds()));
        ListTag saved = queue.store();
        check("the same time is kept once", 1, saved.size());
        check("saved time", when, saved.getCompound(0).getLong("TriggerTime"));
        check("saved callback", "minecraft:function", saved.getCompound(0).getCompound("Callback").getString("Type"));
        check("removed", 1, queue.remove("test:later"));
        check("gone", 0, queue.getEventsIds().size());
    }

    private static void levelData(ServerLevel level) throws Exception {
        PrimaryLevelData d = data(level);
        UUID id = new UUID(1, 2);
        int delay = d.getWanderingTraderSpawnDelay();
        d.setWanderingTraderSpawnDelay(1234);
        d.setWanderingTraderSpawnChance(50);
        d.setWanderingTraderId(id);
        check("trader delay", 1234, d.getWanderingTraderSpawnDelay());
        check("trader chance", 50, d.getWanderingTraderSpawnChance());
        check("trader id", id, d.getWanderingTraderId());
        d.setWanderingTraderSpawnDelay(delay);
        d.setDifficulty(Difficulty.HARD);
        check("difficulty", org.bukkit.Difficulty.HARD, level.getWorld().getDifficulty());
        d.setDifficultyLocked(true);
        check("locked", true, d.isDifficultyLocked());
        d.setDifficultyLocked(false);
        check("unlocked", false, d.isDifficultyLocked());
        level.getWorld().getWorldBorder().setSize(500);
        check("border", 500.0, ShimPluginChunkProbe.go(d.getWorldBorder(), "getSize"));
        check("no dragon fight", true, d.endDragonFightData() != null);
        d.setRaining(true, org.bukkit.event.weather.WeatherChangeEvent.Cause.COMMAND);
        check("raining", true, level.getWorld().hasStorm());
        d.setThundering(true, org.bukkit.event.weather.ThunderChangeEvent.Cause.UNKNOWN);
        check("thundering", true, level.getWorld().isThundering());
        d.setRaining(false, org.bukkit.event.weather.WeatherChangeEvent.Cause.COMMAND);
        check("dry", false, level.getWorld().hasStorm());
        Object forcer = level.getPortalForcer();
        check("portal forcer is kept", true, forcer != null && forcer == level.getPortalForcer());
    }

    private static void scratchLevelData() throws Exception {
        // 끝 전투의 처음 값: 저장된 것이 없으면 드래곤을 아직 못 잡은 전투다
        var none = net.minecraft.world.level.dimension.end.EndDragonFight.Data.DEFAULT;
        var end = Bukkit.getWorlds().stream().filter(w -> w.getEnvironment() == org.bukkit.World.Environment.THE_END).findFirst().orElse(null);
        if (end != null) check("end fight", none.dragonKilled(), data(((CraftWorld) end).getHandle()).endDragonFightData().dragonKilled());
    }

    // ---- 직접 만든 청크

    private static final ChunkPos LOOSE = new ChunkPos(2, 2);

    private static void looseChunk(ServerLevel level) {
        LevelChunk c = new LevelChunk(level, LOOSE);
        var stone = Blocks.STONE.defaultBlockState();
        BlockPos low = new BlockPos(33, 100, 33), top = new BlockPos(33, 120, 33);
        check("loose air", Blocks.AIR.defaultBlockState(), c.getBlockState(low));
        check("old state", Blocks.AIR.defaultBlockState(), c.setBlockState(low, stone, false));
        c.setBlockState(top, stone, false);
        check("same state", null, c.setBlockState(top, stone, false));
        check("read back", stone, c.getBlockState(low));
        check("height", 120, c.getHeight(Heightmap.Types.MOTION_BLOCKING, 1, 1));
        c.setBlockState(top, Blocks.AIR.defaultBlockState(), false);
        check("lower", 100, c.getHeight(Heightmap.Types.WORLD_SURFACE, 1, 1));
        check("world untouched", true, level.getChunk(2, 2).getBlockState(low).isAir());
        BlockPos chest = new BlockPos(34, 100, 33);
        c.setBlockState(chest, Blocks.CHEST.defaultBlockState(), false);
        var be = c.getBlockEntity(chest);
        check("chest", true, be != null);
        check("the same object", true, be == c.getBlockEntity(chest) && be == c.getBlockEntities().get(chest));
        c.setBlockState(chest, stone, false);
        check("chest is gone", null, c.getBlockEntity(chest));
        c.setBlockState(chest, Blocks.CHEST.defaultBlockState(), false);
        c.clearAllBlockEntities();
        check("cleared", 0, c.getBlockEntities().size());
        check("own ticks", 0, blocks(c).count());
        blocks(c).schedule(new ScheduledTick<>(Blocks.STONE, low, 10L, TickPriority.NORMAL, 0L));
        check("own tick", 1, blocks(c).count());
        check("not in the server", 0, blocks(level.getChunk(2, 2)).count());
        check("not loaded", false, c.loaded);
        check("own listeners", true, c.getListenerRegistry(5).isEmpty());
        c.setFullStatus(() -> net.minecraft.server.level.FullChunkStatus.ENTITY_TICKING);
        check("status", net.minecraft.server.level.FullChunkStatus.ENTITY_TICKING, c.getFullStatus());
        boolean refused = false;
        try {
            c.registerTickContainerInLevel(level);
        } catch (UnsupportedOperationException e) {
            refused = true;
        }
        check("cannot tick in the world", true, refused);
    }

    private static void fromProtoChunk(ServerLevel level) throws Exception {
        ProtoChunk from = new ProtoChunk(LOOSE, UpgradeData.EMPTY, LevelHeightAccessor.create(-64, 384), level.registryAccess().lookupOrThrow(Registries.BIOME), null);
        call(from, ProtoChunk.class, "setPersistedStatus", new Class<?>[] {ChunkStatus.class}, ChunkStatus.FEATURES);
        BlockPos chest = new BlockPos(34, 90, 34), waiting = new BlockPos(35, 90, 34);
        for (BlockPos p : List.of(chest, waiting)) ShimPluginChunkProbe.go(from, "setBlockState", p, Blocks.CHEST.defaultBlockState(), false);
        var be = ((EntityBlock) Blocks.CHEST).newBlockEntity(chest, Blocks.CHEST.defaultBlockState());
        ShimPluginChunkProbe.go(from, "setBlockEntity", be);
        CompoundTag tag = new CompoundTag();
        tag.putString("id", "minecraft:chest");
        tag.putInt("x", waiting.getX());
        tag.putInt("y", waiting.getY());
        tag.putInt("z", waiting.getZ());
        ShimPluginChunkProbe.go(from, "setBlockEntityNbt", tag);
        ShimPluginChunkProbe.go(ShimPluginChunkProbe.go(from, "getBlockTicks"), "schedule", new ScheduledTick<>(Blocks.STONE, chest, 10L, TickPriority.NORMAL, 0L));
        boolean[] ran = {false};
        LevelChunk c = new LevelChunk(level, from, made -> ran[0] = true);
        check("block", Blocks.CHEST.defaultBlockState(), c.getBlockState(chest));
        check("same block entity", true, be == c.getBlockEntity(chest));
        check("waiting block entity is loaded", true, c.getBlockEntity(waiting) != null);
        check("height", 90, c.getHeight(Heightmap.Types.MOTION_BLOCKING, 2, 2));
        c.unpackTicks(0);
        check("ticks came along", 1, blocks(c).count());
        check("not yet", false, ran[0]);
        c.runPostLoad();
        check("post load", true, ran[0]);
        ran[0] = false;
        c.runPostLoad();
        check("only once", false, ran[0]);
    }

    private static void emptyChunk(ServerLevel level) throws Exception {
        Constructor<?> make = Class.forName("net.minecraft.world.level.chunk.EmptyLevelChunk").getConstructor(Level.class, ChunkPos.class, Holder.class);
        LevelChunk c = (LevelChunk) make.newInstance(level, LOOSE, level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(net.minecraft.world.level.biome.Biomes.DESERT));
        check("void air", Blocks.VOID_AIR.defaultBlockState(), c.getBlockState(new BlockPos(33, 70, 33)));
        check("nothing is written", null, c.setBlockState(new BlockPos(33, 70, 33), Blocks.STONE.defaultBlockState(), false));
        check("empty", true, ShimPluginChunkProbe.go(c, "isEmpty"));
        check("biome", true, c.getNoiseBiome(0, 0, 0).is(net.minecraft.world.level.biome.Biomes.DESERT));
    }

    // ---- 직접 만든 빛 엔진

    private static void lightEngine(ServerLevel level) throws Exception {
        Map<Long, LevelChunk> chunks = new HashMap<>();
        for (int x = 1; x <= 3; x++) for (int z = 1; z <= 3; z++) chunks.put(ChunkPos.asLong(x, z), new LevelChunk(level, new ChunkPos(x, z)));
        LevelChunk middle = chunks.get(ChunkPos.asLong(2, 2));
        BlockPos lamp = new BlockPos(40, 72, 40), wall = lamp.east();
        middle.setBlockState(lamp, Blocks.GLOWSTONE.defaultBlockState(), false);
        middle.setBlockState(wall, Blocks.STONE.defaultBlockState(), false);
        LightChunkGetter source = (LightChunkGetter) Proxy.newProxyInstance(LightChunkGetter.class.getClassLoader(), new Class<?>[] {LightChunkGetter.class}, (self, m, args) -> switch (m.getName()) {
            case "getChunkForLighting" -> chunks.get(ChunkPos.asLong((int) args[0], (int) args[1]));
            case "getLevel" -> level;
            case "hashCode" -> 1;
            case "equals" -> self == args[0];
            case "toString" -> "chunks";
            default -> null;
        });
        for (String kind : List.of("BlockLightEngine", "SkyLightEngine")) {
            Class<?> type = Class.forName("net.minecraft.world.level.lighting." + kind);
            Object engine = type.getConstructor(LightChunkGetter.class).newInstance(source);
            for (int y = 3; y <= 5; y++) go(engine, "updateSectionStatus", new Class<?>[] {SectionPos.class, boolean.class}, SectionPos.of(2, y, 2), false);
            go(engine, "setLightEnabled", new Class<?>[] {ChunkPos.class, boolean.class}, LOOSE, true);
            go(engine, "propagateLightSources", new Class<?>[] {ChunkPos.class}, LOOSE);
            check(kind + " has work", true, go(engine, "hasLightWork", NONE));
            go(engine, "runLightUpdates", NONE);
            check(kind + " is done", false, go(engine, "hasLightWork", NONE));
            if (kind.startsWith("Block")) {
                check("lamp", 15, light(engine, lamp));
                check("two away", 13, light(engine, lamp.west(2)));
                check("in the wall", 0, light(engine, wall));
                check("around the wall", 11, light(engine, wall.east()));
                middle.setBlockState(lamp, Blocks.AIR.defaultBlockState(), false);
                go(engine, "checkBlock", new Class<?>[] {BlockPos.class}, lamp);
                go(engine, "runLightUpdates", NONE);
                check("dark again", 0, light(engine, lamp.west(2)));
            } else {
                check("sky", 15, light(engine, lamp));
                check("below the wall", 15, light(engine, wall.below()));   // Paper 의 청크는 하늘빛 시작 높이를 갖지 않는다(getSkyLightSources 가 null) — 구역이 통째로 열린 하늘로 친다
            }
        }
    }

    private static Object light(Object engine, BlockPos at) throws Exception { return go(engine, "getLightValue", new Class<?>[] {BlockPos.class}, at); }

    private static Object go(Object self, String name, Class<?>[] types, Object... args) throws Exception {
        Method m = self.getClass().getMethod(name, types);
        m.setAccessible(true);
        return m.invoke(self, args);
    }

    // ---- 엔티티 찾기·월드 빈칸

    private static void lookup(CraftWorld world, ServerLevel level) throws Exception {
        var lookup = level.moonrise$getEntityLookup();
        int before = lookup.getEntityCount();
        var pig = world.spawn(new Location(world, 56, 70, 56), org.bukkit.entity.Pig.class);
        check("counted", before + 1, lookup.getEntityCount());
        check("debug info", false, lookup.getDebugInfo().isEmpty());
        check("entity by id", pig.getUniqueId(), level.getEntityOrPart(pig.getEntityId()).getUUID());
        check("no such id", null, level.getEntityOrPart(-12345));
        var boat = world.spawn(new Location(world, 52, 70, 52), org.bukkit.entity.boat.OakBoat.class);
        List<net.minecraft.world.entity.Entity> hard = new ArrayList<>();
        lookup.getHardCollidingEntities(null, new net.minecraft.world.phys.AABB(48, 60, 48, 64, 80, 64), hard, null);
        check("only the boat is hard", List.of(boat.getUniqueId()), hard.stream().map(net.minecraft.world.entity.Entity::getUUID).toList());
        pig.remove();
        boat.remove();
        var cow = net.minecraft.world.entity.EntityType.COW.create(level, EntitySpawnReason.COMMAND);
        cow.setPos(56, 70, 56);
        ShimPluginChunkProbe.go(level, "addWorldGenChunkEntities", Stream.of(cow));
        check("generated entity is in the world", true, world.getEntities().stream().anyMatch(e -> e.getUniqueId().equals(cow.getUUID())));
        cow.getBukkitEntity().remove();
    }

    private static void regionAccessor(CraftWorld world, ServerLevel level) {
        world.getBlockAt(56, 90, 56).setType(Material.STONE, false);
        check("block state", Material.STONE, world.getBlockState(56, 90, 56).getType());
        check("collides", true, world.hasCollisionsIn(new BoundingBox(55.5, 90.5, 55.5, 56.5, 90.8, 56.5)));
        check("free", false, world.hasCollisionsIn(new BoundingBox(55.5, 95, 55.5, 56.5, 96, 56.5)));
        check("only touching", false, world.hasCollisionsIn(new BoundingBox(56, 91, 56, 57, 92, 57)));
        var boat = world.spawn(new Location(world, 52, 100, 52), org.bukkit.entity.boat.OakBoat.class);
        check("a boat collides", true, world.hasCollisionsIn(new BoundingBox(51.5, 100.1, 51.5, 52.5, 100.3, 52.5)));
        boat.remove();
        Location from = new Location(world, 54.5, 90.5, 56.5), to = new Location(world, 59.5, 90.5, 56.5);
        check("blocked", false, world.lineOfSightExists(from, to));
        check("clear", true, world.lineOfSightExists(from.clone().add(0, 2, 0), to.clone().add(0, 2, 0)));
        world.getBlockAt(56, 90, 56).setType(Material.WATER, false);
        check("water does not block", true, world.lineOfSightExists(from, to));
        var water = world.getFluidData(56, 90, 56);
        check("fluid", org.bukkit.Fluid.WATER, water.getFluidType());
        check("source level", 8, water.getLevel());
        check("is source", true, water.isSource());
        check("height", 8 / 9f, water.computeHeight(new Location(world, 56, 90, 56)));
        check("no fluid", org.bukkit.Fluid.EMPTY, world.getFluidData(56, 95, 56).getFluidType());
        world.getBlockAt(56, 90, 56).setType(Material.AIR, false);
        world.setFullTime(24000L * 4 + 5);
        check("moon", io.papermc.paper.world.MoonPhase.NEW_MOON, world.getMoonPhase());
        var pig = world.createEntity(new Location(world, 57, 90, 57), org.bukkit.entity.Pig.class);
        check("not in the world yet", false, pig.isInWorld());
        pig.setCustomName("made");
        var added = world.addEntity(pig);
        check("in the world", true, added.isInWorld());
        check("keeps the name", "made", added.getCustomName());
        boolean twice = false;
        try {
            world.addEntity(added);
        } catch (IllegalArgumentException e) {
            twice = true;
        }
        check("only once", true, twice);
        added.remove();
    }

    /** 월드 전체를 더하는 Bukkit 읽기는 어느 서버 스레드에서 불러도 바로 답한다(멀리 떨어진 region 이 따로 있어도). */
    private static void wholeWorld(CraftWorld world) {
        check("entities", world.getEntities().size(), world.getEntityCount());
        check("chunks", true, world.getChunkCount() >= 0);
        check("tickers", true, world.getTileEntityCount() >= 0 && world.getTickableTileEntityCount() >= 0);
        check("no raids", List.of(), world.getRaids());
        check("no raid", null, world.getRaid(1));
        check("no raid near", null, world.locateNearestRaid(new Location(world, 2000, 70, 2000), 64));
        world.sendGameEvent(null, org.bukkit.GameEvent.BLOCK_PLACE, new org.bukkit.util.Vector(2000, 70, 2000));
    }

    private static void tree(CraftWorld world) {
        for (int x = 70; x <= 74; x++) for (int z = 70; z <= 74; z++) world.getBlockAt(x, 99, z).setType(Material.DIRT, false);
        Location at = new Location(world, 72, 100, 72);
        List<Material> asked = new ArrayList<>();
        java.util.function.Predicate<org.bukkit.block.BlockState> logsOnly = s -> {
            asked.add(s.getType());
            return s.getType() == Material.BIRCH_LOG;
        };
        check("tree", true, world.generateTree(at, new java.util.Random(5), org.bukkit.TreeType.BIRCH, logsOnly));
        check("asked for leaves", true, asked.contains(Material.BIRCH_LEAVES));
        check("log", Material.BIRCH_LOG, world.getBlockAt(72, 101, 72).getType());
        int leaves = 0;
        for (int x = 69; x <= 75; x++) for (int y = 100; y < 112; y++) for (int z = 69; z <= 75; z++) if (world.getBlockAt(x, y, z).getType() == Material.BIRCH_LEAVES) leaves++;
        check("no leaves", 0, leaves);
    }

    private static void portal(ServerLevel level) throws Exception {
        var world = level.getWorld();
        for (int x = 55; x <= 58; x++) for (int y = 110; y <= 114; y++) {
            boolean inside = x >= 56 && x <= 57 && y >= 111 && y <= 113;
            if (!inside) world.getBlockAt(x, y, 56).setType(Material.OBSIDIAN, false);
        }
        for (int x = 56; x <= 57; x++) for (int y = 111; y <= 113; y++) world.getBlockAt(x, y, 56).setType(Material.NETHER_PORTAL, false);
        Object forcer = level.getPortalForcer();
        Method find = null;
        for (Method m : forcer.getClass().getMethods()) if (m.getName().equals("findClosestPortalPosition") && m.getParameterCount() == 3 && m.getParameterTypes()[2] == int.class) find = m;
        Optional<?> found = (Optional<?>) find.invoke(forcer, new BlockPos(57, 111, 50), level.getWorldBorder(), 16);
        check("portal", new BlockPos(57, 111, 56), found.orElse(null));
    }
}
