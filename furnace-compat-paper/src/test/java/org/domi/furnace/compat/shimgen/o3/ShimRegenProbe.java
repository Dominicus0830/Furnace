package org.domi.furnace.compat.shimgen.o3;

import static org.domi.furnace.compat.shimgen.o3.ShimPluginChunkProbe.go;

import java.lang.reflect.InvocationTargetException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.status.ChunkStatus;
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

/** {@code //regen} 꼴: 플러그인이 만든 임시 레벨에서 청크를 받고, 플러그인 생성기로 구조물을, 그 레벨에서 몹을 만드는 길. {@link RegenShellTest} 가 따로 된 로더에서 부른다. */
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
            level.getWorld().furnaceHandle().settings().set(server.plugin(CompatTestPlugin.class), "world-generation.flat-bedrock", true);
            pipeline(level);
        } catch (Throwable t) {
            OUT.add("threw: " + trace(t));
        }
        return List.copyOf(OUT);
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
                }
            } catch (Throwable t) {
                failed.put(id, trace(t));
            }
        }
        failed.forEach((k, v) -> OUT.add("structure " + k + ": " + v));
        check("valid starts", true, valid > 60);
    }

    /** 구조물·땅 만들기가 놓는 몹: 레벨에 없는 몹을 만들어 finalizeSpawn 한다(넣기 전 엔티티에게 도는 이식 줄). */
    private static void mobs(ServerLevel level) {
        BlockPos pos = new BlockPos(56, 63, 56);
        int made = 0;
        // 시험 서버에 바닐라 데이터가 없으면 깃발 무늬 레지스트리가 없다 — 그때 습격자 대장 깃발을 만드는 갈래는 돌리지 못한다
        boolean banners = level.registryAccess().registry(Registries.BANNER_PATTERN).isPresent();
        boolean enchantments = org.domi.furnace.api.Furnace.server().gameRegistries().enchantment("minecraft:piercing").isPresent();
        for (var type : BuiltInRegistries.ENTITY_TYPE) {
            for (MobSpawnType why : List.of(MobSpawnType.valueOf("STRUCTURE"), MobSpawnType.valueOf("CHUNK_GENERATION"))) {
                String id = BuiltInRegistries.ENTITY_TYPE.getKey(type) + " " + why;
                if (!banners && why == MobSpawnType.valueOf("CHUNK_GENERATION") && type.create(level) instanceof net.minecraft.world.entity.raid.Raider) continue;
                try {
                    var e = type.create(level);
                    if (!(e instanceof Mob mob)) break;
                    go(mob, "setPersistenceRequired");
                    go(mob, "moveTo", pos, 0f, 0f);
                    for (int i = 0; i < 12; i++) go(mob, "finalizeSpawn", level, level.getCurrentDifficultyAt(pos), why, null);
                    made++;
                } catch (Throwable t) {
                    // 바닐라 데이터가 없는 시험 서버에는 마법 부여 정의도 없다. 약탈자는 1/300 로 쇠뇌에 관통을 붙여(깃발처럼 드물게) 거기서 멈춘다
                    if (!enchantments && String.valueOf(t.getMessage()).startsWith("the server has no definition for enchantment ")) continue;
                    OUT.add("mob " + id + ": " + trace(t));
                }
            }
        }
        check("mobs made", true, made > 100);
    }

    /** 플러그인이 이어받은 청크 공급원. */
    private static final class OwnChunks extends ServerChunkCache {
        OwnChunks(ServerLevel level, LevelStorageSource.LevelStorageAccess session, ChunkGenerator generator) {
            super(level, session, net.minecraft.util.datafix.DataFixers.getDataFixer(), MinecraftServer.getServer().getStructureManager(), MinecraftServer.getServer().executor, generator,
                    8, 8, false, new Quiet(), null, () -> null);
        }
    }

    private static final class Quiet implements ChunkProgressListener {
        @Override public void updateSpawnPos(ChunkPos spawnPos) { }
        @Override public void onStatusChange(ChunkPos pos, ChunkStatus status) { }
        @Override public void start() { }
        @Override public void stop() { }
    }

    /**
     * 플러그인이 임시 레벨을 만들어 청크를 받는다(WorldEdit·FAWE 의 {@code //regen}). 가운데 청크는 같은 시드의 서버 월드와 같아야 한다 — 이웃 청크를 꾸민
     * 순서에 따라 달라지는 칸이 있어 바이옴은 모두, 블록은 500칸 아래로만 다르게 둔다. 서버 월드에는 그 청크가 생기지 않는다.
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
            check("feature seeds in the temporary level's Paper settings", 6, fresh.paperConfig().featureSeeds.features.size());
            ChunkAccess mine = full(fresh, center);
            check("the server world did not get the chunk", false, server.getWorld().isChunkGenerated(center.x, center.z));
            ChunkAccess real = full(server, center);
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

            full(server, new ChunkPos(3, 3));
            mobs(server);   // 생성 구역의 getLevel() 처럼 서버 월드의 레벨

            ChunkGenerator made = NoiseBasedChunkGenerator.class.getConstructor(net.minecraft.world.level.biome.BiomeSource.class, net.minecraft.core.Holder.class)
                    .newInstance(own.getBiomeSource(), ((NoiseBasedChunkGenerator) own).settings);
            check("the plugin's generator", true, new OwnChunks(fresh, session, made).getGenerator() == made);
        } finally {
            fresh.getChunkSource().close(false);
            session.close();
            try (var walk = Files.walk(dir)) {
                for (Path p : walk.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(p);
            }
        }
        try {
            new OwnChunks(server, null, own);
            OUT.add("a second chunk source on a server world must be refused");
        } catch (org.domi.furnace.compat.nms.UnsupportedNmsCall expected) {
            check("refusal", true, expected.getMessage().contains("server world"));
        }
    }

    private static ChunkAccess full(ServerLevel level, ChunkPos at) throws Exception {
        return ((org.bukkit.craftbukkit.CraftChunk) level.getWorld().getChunkAtAsync(at.x, at.z, true, true).get(120, TimeUnit.SECONDS)).getHandle(ChunkStatus.FULL);
    }
}
