package org.domi.furnace.compat.shimgen.o3;

import static org.domi.furnace.compat.shimgen.o3.ShimPluginChunkProbe.go;

import java.lang.reflect.InvocationTargetException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.progress.ChunkProgressListener;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.PrimaryLevelData;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.NmsWorldgen;
import org.domi.furnace.test.FurnaceTestServer;

/** {@code //regen} 꼴: 플러그인이 만든 레벨·생성기로 구조물과 몹을 만드는 길. {@link RegenShellTest} 가 따로 된 로더에서 부른다. */
public final class ShimRegenProbe {
    private ShimRegenProbe() {}

    private static final List<String> OUT = java.util.Collections.synchronizedList(new ArrayList<>());

    private static void check(String what, Object expected, Object actual) {
        if (!Objects.deepEquals(expected, actual)) OUT.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    private static String trace(Throwable t) {
        while (t instanceof InvocationTargetException && t.getCause() != null) t = t.getCause();
        while (t.getCause() != null && t.getCause() != t) t = t.getCause();
        StringBuilder b = new StringBuilder(String.valueOf(t));
        for (int i = 0; i < Math.min(30, t.getStackTrace().length); i++) b.append(" < ").append(t.getStackTrace()[i].getClassName().replaceAll(".*\\.", "")).append('.').append(t.getStackTrace()[i].getMethodName());
        return b.toString();
    }

    public static List<String> run() {
        OUT.clear();
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).multiWorld(true).start()) {
            Bukkit.setServer(CraftServer.INSTANCE);
            // 장식 시드는 월드를 열 때 적용된다 — 정한 뒤 다시 연다
            var first = (CraftWorld) Bukkit.createWorld(new org.bukkit.WorldCreator("regenprobe").seed(5L));
            first.furnaceHandle().settings().set(server.plugin(CompatTestPlugin.class), "seeds.features",
                    "ore_dirt=11,ore_gravel=12,ore_granite=13,ore_diorite=14,ore_andesite=15,ore_tuff=16");
            check("the world can be opened again", true, Bukkit.unloadWorld(first, false));
            ServerLevel level = ((CraftWorld) Bukkit.createWorld(new org.bukkit.WorldCreator("regenprobe").seed(5L))).getHandle();
            check("feature seeds in the world's Paper settings", 6, level.paperConfig().featureSeeds.features.size());
            structures(level);
            mobs(level);
            level.getWorld().furnaceHandle().settings().set(server.plugin(CompatTestPlugin.class), "world-generation.flat-bedrock", true);
            pipeline(level);
        } catch (Throwable t) {
            OUT.add("threw: " + trace(t));
        }
        return List.copyOf(OUT);
    }

    /** 가운데 청크 둘레 17×17 의 빈 청크와 그 위의 생성 구역(바닐라 장식 단계가 쓰는 꼴). */
    private static WorldGenLevel region(ServerLevel level, ChunkPos center, List<ChunkAccess> chunks) throws Exception {
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        for (int z = -8; z <= 8; z++) for (int x = -8; x <= 8; x++) {
            var c = new ProtoChunk(new ChunkPos(center.x + x, center.z + z), UpgradeData.EMPTY, level, biomes, null);
            go(c, "setStatus", net.minecraft.world.level.chunk.ChunkStatus.CARVERS);   // 장식 단계가 보는 이웃 청크와 같은 단계
            var at = new BlockPos.MutableBlockPos();
            if (Math.abs(x) <= 1 && Math.abs(z) <= 1) for (int i = 0; i < 256; i++) for (int y = 56; y < 63; y++) {
                go(c, "setBlockState", at.set(c.getPos().getMinBlockX() + (i & 15), y, c.getPos().getMinBlockZ() + (i >> 4)), Blocks.STONE.defaultBlockState(), false);
            }
            chunks.add(c);
        }
        return (WorldGenLevel) Class.forName("net.minecraft.server.level.WorldGenRegion").getConstructor(ServerLevel.class, List.class, ChunkStatus.class, int.class)
                .newInstance(level, chunks, ChunkStatus.FEATURES, 1);
    }

    private static void structures(ServerLevel level) throws Exception {
        ChunkGenerator own = level.getChunkSource().getGenerator();
        ChunkGenerator made = NoiseBasedChunkGenerator.class.getConstructor(net.minecraft.world.level.biome.BiomeSource.class, net.minecraft.core.Holder.class)
                .newInstance(own.getBiomeSource(), ((NoiseBasedChunkGenerator) own).settings);
        var registry = NmsWorldgen.structures();
        var failed = new TreeMap<String, String>();
        int valid = 0;
        for (var structure : registry) {
            String id = registry.getKey(structure).toString();
            try {
                for (int n = 0; n < 6; n++) {
                    ChunkPos pos = new ChunkPos(n * 40 - 100, 60 - n * 30);
                    StructureStart start = structure.generate(level.registryAccess(), made, made.getBiomeSource(), level.getChunkSource().randomState(), level.getStructureManager(),
                            level.getSeed(), pos, 0, level, b -> true);
                    if (!start.isValid()) continue;
                    valid++;
                    int placed = 0;
                    for (var piece : start.getPieces()) {   // 조각마다 그 조각의 청크에서
                        if (placed++ >= 12) break;
                        var box = piece.getBoundingBox();
                        ChunkPos at = new ChunkPos(box.minX() >> 4, box.minZ() >> 4);
                        List<ChunkAccess> chunks = new ArrayList<>();
                        WorldGenLevel region = region(level, at, chunks);
                        start.placeInChunk(region, level.structureManager(), made, RandomSource.create(n), new BoundingBox(at.getMinBlockX(), -64, at.getMinBlockZ(), at.getMaxBlockX(), 319, at.getMaxBlockZ()), at);
                    }
                }
            } catch (Throwable t) {
                failed.put(id, trace(t));
            }
        }
        failed.forEach((k, v) -> OUT.add("structure " + k + ": " + v));
        check("valid starts", true, valid > 60);
    }

    /** 구조물·땅 만들기가 놓는 몹: 레벨에 없는 몹을 만들어 finalizeSpawn 하고 생성 구역에 넣는다. */
    private static void mobs(ServerLevel level) throws Exception {
        ChunkPos center = new ChunkPos(3, 3);
        List<ChunkAccess> chunks = new ArrayList<>();
        WorldGenLevel region = region(level, center, chunks);
        BlockPos pos = new BlockPos(center.getMinBlockX() + 8, 63, center.getMinBlockZ() + 8);
        for (var type : BuiltInRegistries.ENTITY_TYPE) {
            for (MobSpawnType why : List.of(MobSpawnType.valueOf("STRUCTURE"), MobSpawnType.valueOf("CHUNK_GENERATION"))) {
                String id = BuiltInRegistries.ENTITY_TYPE.getKey(type) + " " + why;
                try {
                    var e = type.create(level);
                    if (!(e instanceof Mob mob)) break;
                    go(mob, "setPersistenceRequired");
                    go(mob, "moveTo", pos, 0f, 0f);
                    for (int i = 0; i < 12; i++) go(mob, "finalizeSpawn", region, region.getCurrentDifficultyAt(pos), why, null, null);
                    go(region, "addFreshEntityWithPassengers", mob);
                } catch (Throwable t) {
                    OUT.add("mob " + id + ": " + trace(t));
                }
            }
        }
        ProtoChunk middle = (ProtoChunk) chunks.get(8 * 17 + 8);
        List<?> entities = go(middle, "getEntities");
        check("entities in the chunk", true, entities.size() > 100);
    }

    /** 플러그인이 만든 청크 공급원: 생성 구역 밖을 물으면 플러그인이 만든 청크를 준다. */
    private static final class OwnChunks extends ServerChunkCache {
        private final Map<Long, ProtoChunk> made;

        OwnChunks(ServerLevel level, LevelStorageSource.LevelStorageAccess session, ChunkGenerator generator, Map<Long, ProtoChunk> made) {
            super(level, session, net.minecraft.util.datafix.DataFixers.getDataFixer(), MinecraftServer.getServer().getStructureManager(), MinecraftServer.getServer().executor, generator,
                    8, 8, false, new Quiet(), null, () -> null);
            this.made = made;
        }

        @Override
        public ChunkAccess getChunk(int x, int z, ChunkStatus leastStatus, boolean create) { return made.get(ChunkPos.asLong(x, z)); }
    }

    private static final class Quiet implements ChunkProgressListener {
        @Override public void updateSpawnPos(ChunkPos spawnPos) { }
        @Override public void onStatusChange(ChunkPos pos, ChunkStatus status) { }
        @Override public void start() { }
        @Override public void stop() { }
    }

    /**
     * 플러그인이 임시 레벨과 청크 공급원을 만들어 바꿔 끼우고 생성 단계를 스스로 돌린다. 가운데 청크는 같은 시드의 서버 월드와 같아야 한다 — 이웃 청크를 꾸민 순서에
     * 따라 달라지는 칸이 있어 바이옴은 모두, 블록은 천에 다섯까지만 다르게 둔다. 서버 월드에는 그 청크가 생기지 않는다.
     */
    private static void pipeline(ServerLevel server) throws Exception {
        ChunkPos center = new ChunkPos(300, -300);
        Path dir = Files.createTempDirectory("regenprobe");
        var session = LevelStorageSource.createDefault(dir).createAccess("regentemp", LevelStem.OVERWORLD);
        var from = server.serverLevelData;
        var settings = new LevelSettings("regentemp", from.settings.gameType(), from.settings.hardcore(), from.settings.difficulty(), from.settings.allowCommands(), from.settings.gameRules(),
                from.settings.getDataConfiguration());
        var data = new PrimaryLevelData(settings, from.worldGenOptions(), PrimaryLevelData.SpecialWorldProperty.NONE, com.mojang.serialization.Lifecycle.stable());
        var mc = MinecraftServer.getServer();
        ChunkGenerator own = server.getChunkSource().getGenerator();
        ServerLevel fresh = new ServerLevel(mc, mc.executor, session, data, server.dimension(), new LevelStem(server.dimensionTypeRegistration(), own), new Quiet(), false,
                server.getSeed(), List.of(), false, server.getRandomSequences(), org.bukkit.World.Environment.NORMAL, null, null) { };
        try {
            ChunkGenerator made = NoiseBasedChunkGenerator.class.getConstructor(net.minecraft.world.level.biome.BiomeSource.class, net.minecraft.core.Holder.class)
                    .newInstance(own.getBiomeSource(), ((NoiseBasedChunkGenerator) own).settings);
            Map<Long, ProtoChunk> chunks = new HashMap<>();
            ServerChunkCache source = new OwnChunks(fresh, session, made, chunks);
            var field = ServerLevel.class.getDeclaredField("chunkSource");
            field.setAccessible(true);
            field.set(fresh, source);
            check("the level uses the plugin's chunk source", true, fresh.getChunkSource() == source);
            check("the plugin's generator", true, source.getGenerator() == made);

            var biomes = fresh.registryAccess().registryOrThrow(Registries.BIOME);
            for (int z = -10; z <= 10; z++) for (int x = -10; x <= 10; x++) {
                ChunkPos at = new ChunkPos(center.x + x, center.z + z);
                chunks.put(at.toLong(), new ProtoChunk(at, UpgradeData.EMPTY, fresh, biomes, null));
            }
            step(fresh, source, made, chunks, center, ChunkStatus.STRUCTURE_STARTS, 10);
            for (ChunkStatus s : List.of(ChunkStatus.STRUCTURE_REFERENCES, ChunkStatus.BIOMES, ChunkStatus.NOISE, ChunkStatus.SURFACE, ChunkStatus.CARVERS)) step(fresh, source, made, chunks, center, s, 2);
            step(fresh, source, made, chunks, center, ChunkStatus.FEATURES, 1);

            check("the server world did not get the chunk", false, server.getWorld().isChunkGenerated(center.x, center.z));
            ProtoChunk mine = chunks.get(center.toLong());
            check("status", ChunkStatus.FEATURES, mine.getStatus());
            ChunkAccess real = ((org.bukkit.craftbukkit.CraftChunk) server.getWorld().getChunkAtAsync(center.x, center.z, true, true).get(120, TimeUnit.SECONDS)).getHandle(ChunkStatus.FULL);
            int blocks = 0, solid = 0, cells = 0;
            var at = new BlockPos.MutableBlockPos();
            for (int y = -64; y < 320; y++) for (int i = 0; i < 256; i++) {
                at.set(center.getMinBlockX() + (i & 15), y, center.getMinBlockZ() + (i >> 4));
                if (!mine.getBlockState(at).isAir()) solid++;
                if (mine.getBlockState(at) != real.getBlockState(at)) blocks++;
                if ((i & 3) == 0 && (i >> 4 & 3) == 0 && (y & 3) == 0
                        && !mine.getNoiseBiome(at.getX() >> 2, y >> 2, at.getZ() >> 2).equals(real.getNoiseBiome(at.getX() >> 2, y >> 2, at.getZ() >> 2))) cells++;
            }
            int bedrock = 0;
            for (int y = -64; y < -58; y++) for (int i = 0; i < 256; i++) {
                if (mine.getBlockState(at.set(center.getMinBlockX() + (i & 15), y, center.getMinBlockZ() + (i >> 4))).is(Blocks.BEDROCK)) bedrock++;
            }
            check("flat bedrock from the world's settings", 256, bedrock);
            check("biome cells unlike the server's", 0, cells);
            check("land in the chunk", true, solid > 20_000);
            check("blocks unlike the server's (" + blocks + ")", true, blocks < 500);
        } finally {
            fresh.getChunkSource().close(false);
            session.close();
            try (var walk = Files.walk(dir)) {
                for (Path p : walk.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(p);
            }
        }
        try {
            new OwnChunks(server, null, own, Map.of());
            OUT.add("a second chunk source on a server world must be refused");
        } catch (org.domi.furnace.compat.nms.UnsupportedNmsCall expected) {
            check("refusal", true, expected.getMessage().contains("server world"));
        }
    }

    private static void step(ServerLevel level, ServerChunkCache source, ChunkGenerator made, Map<Long, ProtoChunk> chunks, ChunkPos center, ChunkStatus status, int radius) throws Exception {
        int range = status.getRange();
        for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
            List<ChunkAccess> around = new ArrayList<>();
            for (int dz = -range; dz <= range; dz++) for (int dx = -range; dx <= range; dx++) around.add(chunks.get(ChunkPos.asLong(center.x + x + dx, center.z + z + dz)));
            java.util.function.Function<ChunkAccess, Object> full = c -> { throw new AssertionError(c); };
            java.util.concurrent.Executor here = Runnable::run;
            CompletableFuture<?> f = go(status, "generate", here, level, made, MinecraftServer.getServer().getStructureManager(), source.getLightEngine(), full, around);
            f.get(60, TimeUnit.SECONDS);
        }
    }
}
