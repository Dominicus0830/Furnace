package org.domi.furnace.compat.shimgen.o3;

import ca.spottedleaf.moonrise.common.list.ReferenceList;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerChunkCache.ChunkAndHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import org.bukkit.Bukkit;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.biome.MobSpawnSettings;
import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.SpawnCategory;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.NmsChunks;
import org.domi.furnace.test.FurnaceTestServer;

/** 단계별 청크 목록·가까운 플레이어 표·자연 스폰 셈 — shim 쪽. {@link SpawningShellTest} 가 따로 된 로더에서 부른다. Paper 몸통에만 있는 멤버는 반사로 부른다. */
public final class ShimSpawningProbe {
    private ShimSpawningProbe() {}

    private static final List<String> OUT = new ArrayList<>();
    private static final String NEARBY = "ca.spottedleaf.moonrise.common.misc.NearbyPlayers";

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
    private static <T> T call(Object self, Class<?> owner, String name, Class<?>[] types, Object... args) throws Exception {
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
    private static void at(FurnaceTestServer server, ServerLevel level, ChunkPos chunk, Body body) throws Exception {
        CompletableFuture<Void> done = new CompletableFuture<>();
        level.getWorld().furnaceHandle().scheduler(new org.domi.furnace.api.world.BlockPos(chunk.x << 4, 0, chunk.z << 4)).execute(() -> {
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
        world.setGameRule(GameRule.DO_MOB_SPAWNING, false);
        world.setGameRule(GameRule.RANDOM_TICK_SPEED, 0);
        server.join("Walker");
        server.awaitPlayersTicking();
        ServerPlayer player = ((CraftPlayer) Bukkit.getOnlinePlayers().iterator().next()).getHandle();
        ChunkPos here = player.chunkPosition();
        part("chunk lists", () -> at(server, level, here, () -> chunkLists(level, here)));
        part("nearby players", () -> nearbyPlayers(level, player, here));
        part("spawn state", () -> spawnState(server, level, player, here));
        part("biome spawns", ShimSpawningProbe::biomeSpawns);
        part("spawn intervals", () -> intervals(level));
        part("ticking blocks", () -> at(server, level, here, () -> tickingBlocks(level, here)));
        part("block tick", () -> at(server, level, here, () -> blockTick(level, here)));
        part("chunk tick", () -> at(server, level, here, () -> chunkTick(level, here)));
        part("small values", () -> {
            ServerLevel.class.getMethod("moonrise$setLastMidTickFailure", long.class).invoke(level, 7L);
            check("mid tick failure", 7L, ServerLevel.class.getMethod("moonrise$getLastMidTickFailure").invoke(level));
        });
    }

    /** 목록은 서버의 로드된 청크와 같고, 단계가 높을수록 작은 묶음이다. 짝은 청크마다 하나라 들어 있는지 물을 수 있다. */
    private static void chunkLists(ServerLevel level, ChunkPos here) {
        ReferenceList<ChunkAndHolder> loaded = level.moonrise$getLoadedChunks(), ticking = level.moonrise$getTickingChunks(), entities = level.moonrise$getEntityTickingChunks();
        check("loaded chunks", level.getWorld().getLoadedChunks().length, loaded.size());
        for (ChunkAndHolder c : ticking) check("ticking chunk is loaded " + c.chunk().getPos(), true, loaded.contains(c));
        for (ChunkAndHolder c : entities) {
            check("entity ticking chunk is ticking " + c.chunk().getPos(), true, ticking.contains(c));
            check("stage of " + c.chunk().getPos(), FullChunkStatus.ENTITY_TICKING, c.chunk().getFullStatus());
        }
        LevelChunk mine = level.getChunk(here.x, here.z);
        check("player's chunk ticks entities", true, entities.contains(mine.moonrise$getChunkAndHolder()));
        check("holder of the pair", here, mine.moonrise$getChunkAndHolder().holder().getPos());
        check("finished after generation", true, mine.moonrise$isPostProcessingDone());
    }

    @SuppressWarnings("unchecked")
    private static void nearbyPlayers(ServerLevel level, ServerPlayer player, ChunkPos here) throws Exception {
        Class<?> table = Class.forName(NEARBY), kind = Class.forName(NEARBY + "$NearbyMapType");
        Method get = table.getMethod("getPlayers", ChunkPos.class, kind);
        Object[] kinds = kind.getEnumConstants();
        Object nearby = level.moonrise$getNearbyPlayers();
        check("same table within a tick", true, nearby == level.moonrise$getNearbyPlayers());
        for (Object k : kinds) {
            var found = (ReferenceList<ServerPlayer>) get.invoke(nearby, here, k);
            check("near by " + k, true, found != null && found.size() == 1 && found.contains(player));
            check("far by " + k, null, get.invoke(nearby, new ChunkPos(here.x + 100, here.z), k));
        }
        var map = level.getChunkSource().chunkMap;
        check("close enough to spawn", true, map.anyPlayerCloseEnoughForSpawning(here));
        check("too far to spawn", false, map.anyPlayerCloseEnoughForSpawning(new ChunkPos(here.x + 9, here.z)));
        check("close enough in reduced range", true, call(map, map.getClass(), "anyPlayerCloseEnoughForSpawning", new Class<?>[] {ChunkPos.class, boolean.class}, here, true));
    }

    /** 자연 스폰한 몹만 센다(Paper 기본 설정). 플레이어마다의 수도 같다. */
    private static void spawnState(FurnaceTestServer server, ServerLevel level, ServerPlayer player, ChunkPos here) throws Exception {
        int[] before = new int[1];
        at(server, level, here, () -> {
            before[0] = level.getChunkSource().getLastSpawnState().getMobCategoryCounts().getInt(MobCategory.MONSTER);
            Location where = new Location(level.getWorld(), here.getMinBlockX() + 8.5, player.getY() + 1, here.getMinBlockZ() + 8.5);
            // 좀비는 쓰지 않는다: 아기 좀비가 닭을 타고 나오면(마리마다 약 0.24%) 탄 몹은 바닐라 규칙(requiresCustomPersistence)으로 세지 않는다
            for (int i = 0; i < 3; i++) level.getWorld().spawnEntity(where, EntityType.SKELETON, SpawnReason.NATURAL);
            level.getWorld().spawnEntity(where, EntityType.SKELETON, SpawnReason.CUSTOM);
        });
        server.tick(1);
        at(server, level, here, () -> {
            NaturalSpawner.SpawnState state = level.getChunkSource().getLastSpawnState();
            check("same state within a tick", true, state == level.getChunkSource().getLastSpawnState());
            check("natural monsters", before[0] + 3, state.getMobCategoryCounts().getInt(MobCategory.MONSTER));
            check("spawnable chunks", level.getChunkSource().chunkMap.getDistanceManager().getNaturalSpawnChunkCount(), state.getSpawnableChunkCount());
            check("near the player", before[0] + 3, level.getChunkSource().chunkMap.getMobCountNear(player, MobCategory.MONSTER));
            check("monster limit", level.getWorld().getSpawnLimit(SpawnCategory.MONSTER) * state.getSpawnableChunkCount() / 289,
                    call(null, NaturalSpawner.class, "globalLimitForCategory", new Class<?>[] {ServerLevel.class, MobCategory.class, int.class}, level, MobCategory.MONSTER, state.getSpawnableChunkCount()));
            check("no limit for misc", -1, level.getWorld().getSpawnLimitUnsafe(SpawnCategory.MISC));
            // 플러그인이 스스로 한 번 돌려도 Paper 코드가 끝까지 간다(무엇이 나올지는 난수라 세지 않는다)
            Object kinds = call(null, NaturalSpawner.class, "getFilteredSpawningCategories", new Class<?>[] {NaturalSpawner.SpawnState.class, boolean.class, boolean.class, boolean.class, ServerLevel.class},
                    state, true, true, true, level);
            call(null, NaturalSpawner.class, "spawnForChunk", new Class<?>[] {ServerLevel.class, LevelChunk.class, NaturalSpawner.SpawnState.class, List.class},
                    level, level.getChunk(here.x, here.z), state, kinds);
        });
    }

    /** 바이옴의 스폰 목록·비용은 서버 데이터의 것이고, 바닐라 빌더로 만든 것도 서버 정의로 옮겨진다. */
    private static void biomeSpawns() throws Exception {
        MobSpawnSettings plains = NmsChunks.biome("minecraft:plains").value().getMobSettings();
        WeightedList<?> animals = (WeightedList<?>) MobSpawnSettings.class.getMethod("getMobs", MobCategory.class).invoke(plains, MobCategory.CREATURE);
        var first = animals.unwrap().get(0);
        var sheep = (MobSpawnSettings.SpawnerData) first.value();
        check("plains: sheep come first", net.minecraft.world.entity.EntityType.SHEEP, sheep.type());
        check("plains: sheep weight", 12, first.weight());
        check("plains: sheep in groups of four", List.of(4, 4), List.of(sheep.minCount(), sheep.maxCount()));
        var cost = MobSpawnSettings.class.getMethod("getMobSpawnCost", net.minecraft.world.entity.EntityType.class);
        check("plains: no cost", null, cost.invoke(plains, net.minecraft.world.entity.EntityType.SHEEP));
        MobSpawnSettings valley = NmsChunks.biome("minecraft:soul_sand_valley").value().getMobSettings();
        var ghast = (MobSpawnSettings.MobSpawnCost) cost.invoke(valley, net.minecraft.world.entity.EntityType.GHAST);
        check("valley: ghast cost", List.of(0.15, 0.7), List.of(ghast.energyBudget(), ghast.charge()));

        Class<?> builder = Class.forName("net.minecraft.world.level.biome.MobSpawnSettings$Builder");
        Object b = builder.getConstructor().newInstance();
        builder.getMethod("addSpawn", MobCategory.class, int.class, MobSpawnSettings.SpawnerData.class).invoke(b, MobCategory.MONSTER, 5,
                new MobSpawnSettings.SpawnerData(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 2));
        builder.getMethod("addMobCharge", net.minecraft.world.entity.EntityType.class, double.class, double.class).invoke(b, net.minecraft.world.entity.EntityType.ZOMBIE, 0.5, 0.25);
        var made = ((MobSpawnSettings) builder.getMethod("build").invoke(b)).furnaceSource();
        check("built: spawns", java.util.Map.of(org.domi.furnace.api.worldgen.SpawnCategory.MONSTER,
                List.of(new org.domi.furnace.api.worldgen.BiomeDefinition.Spawner("minecraft:zombie", 5, 1, 2))), made.spawners());
        check("built: costs", java.util.Map.of("minecraft:zombie", new org.domi.furnace.api.worldgen.BiomeDefinition.SpawnCost(0.25, 0.5)), made.spawnCosts());
    }

    private static void intervals(ServerLevel level) {
        var world = level.getWorld();
        long monsters = world.getTicksPerSpawns(SpawnCategory.MONSTER);
        check("interval read", monsters, org.domi.furnace.compat.nms.NmsSpawning.ticksPerSpawnCategory(level).getLong(SpawnCategory.MONSTER));
        org.domi.furnace.compat.nms.NmsSpawning.ticksPerSpawnCategory(level).put(SpawnCategory.MONSTER, 40L);
        check("interval written", 40L, world.getTicksPerSpawns(SpawnCategory.MONSTER));
        world.setTicksPerSpawns(SpawnCategory.MONSTER, (int) monsters);
    }

    private static void tickingBlocks(ServerLevel level, ChunkPos here) {
        LevelChunk chunk = level.getChunk(here.x, here.z);
        int y = 200;
        var section = chunk.getSection(chunk.getSectionIndex(y));
        check("no ticking blocks in air", 0, section.moonrise$getTickingBlockList().size());
        level.setBlock(new BlockPos(here.getMinBlockX() + 3, y, here.getMinBlockZ() + 4), Blocks.SPAWNER.defaultBlockState(), 2);
        level.setBlock(new BlockPos(here.getMinBlockX() + 5, y, here.getMinBlockZ() + 6), Blocks.OXIDIZED_COPPER.defaultBlockState(), 2);
        level.setBlock(new BlockPos(here.getMinBlockX() + 7, y, here.getMinBlockZ() + 8), Blocks.COPPER_BLOCK.defaultBlockState(), 2);
        var list = section.moonrise$getTickingBlockList();
        check("one ticking block", 1, list.size());
    }

    /** 예약 틱 하나를 그대로 돌린다: 받쳐 줄 것이 없는 사탕수수는 부서진다. */
    private static void blockTick(ServerLevel level, ChunkPos here) throws Exception {
        BlockPos pos = new BlockPos(here.getMinBlockX() + 9, 210, here.getMinBlockZ() + 9);
        level.setBlock(pos, Blocks.SUGAR_CANE.defaultBlockState(), 2 | 16);
        call(level, ServerLevel.class, "tickBlock", new Class<?>[] {BlockPos.class, Block.class}, pos, Blocks.STONE);
        check("other block's tick is ignored", true, level.getBlockState(pos).is(Blocks.SUGAR_CANE));
        call(level, ServerLevel.class, "tickBlock", new Class<?>[] {BlockPos.class, Block.class}, pos, Blocks.SUGAR_CANE);
        check("unsupported cane broke", true, level.getBlockState(pos).isAir());
    }

    private static void chunkTick(ServerLevel level, ChunkPos here) throws Exception {
        ServerLevel.class.getMethod("tickChunk", LevelChunk.class, int.class).invoke(level, level.getChunk(here.x, here.z), 3);
    }
}
