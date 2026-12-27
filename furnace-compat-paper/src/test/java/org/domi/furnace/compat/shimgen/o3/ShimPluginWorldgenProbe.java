package org.domi.furnace.compat.shimgen.o3;

import static org.domi.furnace.compat.shimgen.o3.ShimPluginChunkProbe.go;

import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.NmsWorldgen;
import org.domi.furnace.server.world.gen.NoiseWorldSource;
import org.domi.furnace.test.FurnaceTestServer;

/** 플러그인이 만든 월드 생성기·구조물 시작점 — shim 쪽. {@link PluginWorldgenShellTest} 가 따로 된 로더에서 부른다. Paper 몸통에만 있는 멤버는 반사로 부른다. */
public final class ShimPluginWorldgenProbe {
    private ShimPluginWorldgenProbe() {}

    private static final long SEED = 0L;
    private static final List<String> OUT = java.util.Collections.synchronizedList(new ArrayList<>());

    private static void check(String what, Object expected, Object actual) {
        if (!Objects.deepEquals(expected, actual)) OUT.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    /** 얇은 컴파일 틀에 없는 Paper 생성자. */
    @SuppressWarnings("unchecked")
    private static <T> T make(Class<T> type, Object... args) throws Exception {
        search:
        for (var c : type.getConstructors()) {
            if (c.getParameterCount() != args.length) continue;
            for (int i = 0; i < args.length; i++) {
                Class<?> t = java.lang.invoke.MethodType.methodType(c.getParameterTypes()[i]).wrap().returnType();
                if (args[i] != null && !t.isInstance(args[i])) continue search;
            }
            try {
                return (T) c.newInstance(args);
            } catch (InvocationTargetException e) {
                if (e.getCause() instanceof RuntimeException x) throw x;
                throw e;
            }
        }
        throw new NoSuchMethodException(type.getName() + "#<init>/" + args.length);
    }

    public static List<String> run() {
        OUT.clear();
        FurnaceTestServer server = null;
        CraftWorld created = null;
        try {
            server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).multiWorld(true).start();
            Bukkit.setServer(CraftServer.INSTANCE);
            created = (CraftWorld) Bukkit.createWorld(new org.bukkit.WorldCreator("pluginworldgen").seed(SEED));
            ServerLevel level = created.getHandle();
            noiseGenerator(level);
            flatGenerator(level);
            stages(level);
            structures(server, created, level);
            placements(level);
            cellRules(server);
            level.clearBlockEvents(new net.minecraft.world.level.levelgen.structure.BoundingBox(-40, 0, -40, 40, 100, 40));   // 청크마다 나눠 넘긴다(서버 쪽은 DeferredBlockTicksTest)
        } catch (Throwable t) {
            var sw = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(sw));
            OUT.add("threw: " + sw);
        } finally {
            if (server != null && created != null) {
                try {
                    if (!server.api().unloadWorld(created.furnaceHandle(), false).get(60, TimeUnit.SECONDS)) OUT.add("world did not unload");
                } catch (Throwable t) {
                    OUT.add("unload threw: " + t);
                }
            }
            if (server != null) server.close();
        }
        return List.copyOf(OUT);
    }

    /** 묶음의 이름. Paper 는 spigot.yml 의 씨앗 숫자를 넣은 묶음을 이름 없는 새 묶음으로 바꾸므로 첫 구조물로 찾는다. */
    private static String setName(org.domi.furnace.server.world.gen.structure.StructureEngine engine, net.minecraft.core.Holder<Object> set) throws Exception {
        Object entry = ((List<?>) go(set.value(), "structures")).get(0);
        String structure = ((net.minecraft.core.Holder<?>) go(entry, "structure")).unwrapKey().orElseThrow().location().toString();
        for (var def : engine.registry().sets().values()) {
            for (var e : def.entries()) if (e.structureId().equals(structure)) return def.id();
        }
        throw new java.util.NoSuchElementException(structure);
    }

    /** 구조물 묶음 등록표와 배치 상태: 어느 청크에 놓는지가 묶음마다 서버 생성기와 같다. */
    @SuppressWarnings("unchecked")
    private static void placements(ServerLevel level) throws Exception {
        var engine = NoiseWorldSource.of(((org.domi.furnace.server.plugin.WorldHandle) level.getWorld().furnaceHandle()).handle().worldSource()).structureEngine();
        net.minecraft.resources.ResourceKey<net.minecraft.core.Registry<Object>> key =
                net.minecraft.resources.ResourceKey.createRegistryKey(new net.minecraft.resources.ResourceLocation("worldgen/structure_set"));
        var sets = level.registryAccess().registryOrThrow(key);
        check("structure sets", engine.registry().sets().keySet(), sets.keySet().stream().map(Object::toString).collect(java.util.stream.Collectors.toSet()));
        Object state = go(level.getChunkSource(), "getGeneratorState");
        check("one state per level", true, state == go(level.getChunkSource(), "getGeneratorState"));
        check("level seed", SEED, go(state, "getLevelSeed"));
        List<net.minecraft.core.Holder<Object>> possible = (List<net.minecraft.core.Holder<Object>>) go(state, "possibleStructureSets");
        var names = new ArrayList<String>();
        for (var h : possible) names.add(setName(engine, h));
        check("overworld sets", List.of(true, false, false), List.of(names.contains("minecraft:villages"), names.contains("minecraft:nether_complexes"), names.contains("minecraft:end_cities")));
        int placed = 0;
        for (var holder : possible) {
            String name = setName(engine, holder);
            var def = engine.registry().sets().get(name);
            if (def.spread() == null) {   // 요새 고리
                Object placement = go(holder.value(), "placement");
                var rings = new java.util.TreeSet<String>();
                for (var c : (List<net.minecraft.world.level.ChunkPos>) go(state, "getRingPositionsFor", placement)) rings.add(c.x + "," + c.z);
                var expected = new java.util.TreeSet<String>();
                for (long r : engine.ringPositions(def)) expected.add((int) (r >> 32) + "," + (int) r);
                check("ring positions", expected, rings);
                continue;
            }
            for (int x = -50; x < 50; x++) {
                for (int z = -50; z < 50; z++) {
                    boolean want = engine.isStructureChunk(def, x, z);
                    if (want) placed++;
                    if (want != (boolean) go(state, "hasStructureChunkInRange", holder, x, z, 0)) check(name + " at " + x + "," + z, want, !want);
                }
            }
        }
        check("some placements compared", true, placed > 100);
    }

    /** 플러그인이 만든 노이즈 생성기로 플러그인이 만든 청크를 채우면 서버가 만드는 지형과 같다. */
    private static void noiseGenerator(ServerLevel level) throws Exception {
        ChunkGenerator own = level.getChunkSource().getGenerator();
        var source = NoiseWorldSource.of(((org.domi.furnace.server.plugin.WorldHandle) level.getWorld().furnaceHandle()).handle().worldSource());
        var settings = ((NoiseBasedChunkGenerator) own).settings;
        check("noise settings of the server generator", "minecraft:overworld", settings == null ? null : settings.unwrapKey().orElseThrow().location().toString());
        check("generatorSettings", settings, go(own, "generatorSettings"));
        ChunkGenerator made = make(NoiseBasedChunkGenerator.class, own.getBiomeSource(), settings);
        var random = level.getChunkSource().randomState();
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        var structureManager = level.structureManager();

        check("sea level", own.getSeaLevel(), made.getSeaLevel());
        check("min y", own.getMinY(), made.getMinY());
        check("depth", own.getGenDepth(), made.getGenDepth());
        java.util.Random pick = new java.util.Random(7);
        for (int i = 0; i < 12; i++) {
            int x = pick.nextInt(4000) - 2000, z = pick.nextInt(4000) - 2000;
            for (var type : List.of(Heightmap.Types.WORLD_SURFACE_WG, Heightmap.Types.OCEAN_FLOOR_WG)) {
                check("base height at " + x + "," + z, own.getBaseHeight(x, z, type, level, random), made.getBaseHeight(x, z, type, level, random));
            }
            var a = own.getBaseColumn(x, z, level, random);
            var b = made.getBaseColumn(x, z, level, random);
            for (int y = -64; y < 320; y += 7) check("base column at " + x + "," + y + "," + z, a.getBlock(y), b.getBlock(y));
        }

        for (ChunkPos pos : List.of(new ChunkPos(40, -30), new ChunkPos(-200, 75))) {
            ProtoChunk chunk = new ProtoChunk(pos, UpgradeData.EMPTY, level, biomes, null);
            CompletableFuture<ChunkAccess> f = go(made, "createBiomes", (java.util.concurrent.Executor) Runnable::run, random, noBlending(), structureManager, chunk);
            check("biome step returns the chunk", chunk, f.get(60, TimeUnit.SECONDS));
            check("noise step returns the chunk", chunk, made.fillFromNoise(Runnable::run, noBlending(), random, structureManager, chunk).get(60, TimeUnit.SECONDS));
            Object context = make(Class.forName("net.minecraft.world.level.levelgen.WorldGenerationContext"), made, level);
            go(made, "buildSurface", chunk, context, random, structureManager, level.getBiomeManager(), biomes, noBlending());
            var expected = source.generateWorldChunk(pos.x, pos.z);
            int wrong = 0, solid = 0;
            var at = new BlockPos.MutableBlockPos();
            for (int y = -64; y < 320; y++) {
                for (int i = 0; i < 256; i++) {
                    at.set(pos.getMinBlockX() + (i & 15), y, pos.getMinBlockZ() + (i >> 4));
                    int want = expected.col().getBlock(i & 15, y, i >> 4), got = chunk.getBlockState(at).furnaceStateId();
                    if (want != 0) solid++;
                    if (want != got && wrong++ < 3) check("block at " + at.toShortString(), want, got);
                }
            }
            check("wrong blocks in " + pos, 0, wrong);
            check("terrain in " + pos, true, solid > 10_000);
        }
    }

    /** 청크 단계({@code ChunkStatus#generate})를 플러그인이 만든 청크로 처음부터 돌린다: 표면까지는 서버가 만드는 지형과 같고, 장식 단계는 광석을 놓는다. */
    private static void stages(ServerLevel level) throws Exception {
        final int far = 10, size = 2 * far + 1;
        ChunkPos center = new ChunkPos(300, -120);
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        ChunkAccess[] all = new ChunkAccess[size * size];
        for (int i = 0; i < all.length; i++) all[i] = new ProtoChunk(new ChunkPos(center.x - far + i % size, center.z - far + i / size), UpgradeData.EMPTY, level, biomes, null);

        Object[][] steps = {{"structure_starts", far}, {"structure_references", 1}, {"biomes", 2}, {"noise", 1}, {"surface", 1}};
        for (Object[] step : steps) stage(level, all, size, (String) step[0], (int) step[1]);
        ChunkAccess chunk = all[far * size + far];
        check("status after the surface step", "minecraft:surface", chunk.getStatus().toString());

        var source = NoiseWorldSource.of(((org.domi.furnace.server.plugin.WorldHandle) level.getWorld().furnaceHandle()).handle().worldSource());
        var expected = source.generateWorldChunk(center.x, center.z);
        int wrong = 0, solid = 0;
        var at = new BlockPos.MutableBlockPos();
        for (int y = -64; y < 320; y++) {
            for (int i = 0; i < 256; i++) {
                at.set(center.getMinBlockX() + (i & 15), y, center.getMinBlockZ() + (i >> 4));
                int want = expected.col().getBlock(i & 15, y, i >> 4), got = chunk.getBlockState(at).furnaceStateId();
                if (want != 0) solid++;
                if (want != got && wrong++ < 3) check("stage block at " + at.toShortString(), want, got);
            }
        }
        check("wrong blocks after the surface step", 0, wrong);
        check("terrain after the surface step", true, solid > 10_000);

        stage(level, all, size, "carvers", 1);
        int before = count(chunk, Blocks.COAL_ORE) + count(chunk, Blocks.DEEPSLATE_REDSTONE_ORE);
        stage(level, all, size, "features", 0);
        check("status after the feature step", "minecraft:features", chunk.getStatus().toString());
        check("ores before and after the feature step", List.of(0, true), List.of(before, count(chunk, Blocks.COAL_ORE) + count(chunk, Blocks.DEEPSLATE_REDSTONE_ORE) > 10));

        // 저장된 청크를 읽는 쪽: 이 단계까지 만든 청크를 그대로 돌려준다
        CompletableFuture<com.mojang.datafixers.util.Either<ChunkAccess, Object>> loaded = go(status("noise"), "load", level, level.getStructureManager(), level.getChunkSource().getLightEngine(),
                (java.util.function.Function<ChunkAccess, Object>) c -> null, chunk);
        check("load returns the chunk", chunk, loaded.get(60, TimeUnit.SECONDS).left().orElse(null));
    }

    private static net.minecraft.world.level.chunk.ChunkStatus status(String name) { return net.minecraft.world.level.chunk.ChunkStatus.byName(name); }

    private static int count(ChunkAccess chunk, Block block) {
        int n = 0;
        var at = new BlockPos.MutableBlockPos();
        for (int y = -64; y < 320; y++) for (int i = 0; i < 256; i++) if (chunk.getBlockState(at.set(i & 15, y, i >> 4)).is(block)) n++;
        return n;
    }

    /** 가운데에서 radius 안의 청크마다 그 단계를 돌린다(이웃은 그 단계의 거리만큼 정사각형으로 넘긴다). */
    private static void stage(ServerLevel level, ChunkAccess[] all, int size, String name, int radius) throws Exception {
        var status = status(name);
        int range = status.getRange(), mid = size / 2;
        for (int z = mid - radius; z <= mid + radius; z++) {
            for (int x = mid - radius; x <= mid + radius; x++) {
                List<ChunkAccess> near = new ArrayList<>();
                int r = Math.min(range, Math.min(Math.min(x, z), Math.min(size - 1 - x, size - 1 - z)));
                check(name + " has its neighbours", range, r);
                for (int dz = -r; dz <= r; dz++) for (int dx = -r; dx <= r; dx++) near.add(all[(z + dz) * size + x + dx]);
                CompletableFuture<com.mojang.datafixers.util.Either<ChunkAccess, Object>> done = go(status, "generate", (java.util.concurrent.Executor) Runnable::run, level,
                        level.getChunkSource().getGenerator(), level.getStructureManager(), level.getChunkSource().getLightEngine(), (java.util.function.Function<ChunkAccess, Object>) c -> null, near);
                check(name + " returns the chunk", all[z * size + x], done.get(60, TimeUnit.SECONDS).left().orElse(null));
            }
        }
    }

    private static Blender noBlending() throws Exception { return (Blender) Blender.class.getMethod("empty").invoke(null); }

    /** 플러그인이 만든 평지 생성기. */
    private static void flatGenerator(ServerLevel level) throws Exception {
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        Class<?> settingsType = Class.forName("net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings");
        Class<?> layerType = Class.forName("net.minecraft.world.level.levelgen.flat.FlatLayerInfo");
        var plains = biomes.getHolder(net.minecraft.resources.ResourceKey.create(biomes.key(), new ResourceLocation("minecraft:plains"))).orElseThrow();
        Object settings = make(settingsType, Optional.empty(), plains, List.of());
        List<Object> layers = go(settings, "getLayersInfo");
        layers.add(make(layerType, 1, Blocks.BEDROCK));
        layers.add(make(layerType, 3, Blocks.DIRT));
        layers.add(make(layerType, 1, Blocks.GRASS_BLOCK));
        go(settings, "updateLayers");
        ChunkGenerator flat = (ChunkGenerator) make(Class.forName("net.minecraft.world.level.levelgen.FlatLevelSource"), settings);
        check("flat settings", settings, go(flat, "settings"));
        ChunkPos pos = new ChunkPos(5, 6);
        ProtoChunk chunk = new ProtoChunk(pos, UpgradeData.EMPTY, level, biomes, null);
        flat.fillFromNoise(Runnable::run, noBlending(), level.getChunkSource().randomState(), level.structureManager(), chunk).get(60, TimeUnit.SECONDS);
        Block[] want = {Blocks.BEDROCK, Blocks.DIRT, Blocks.DIRT, Blocks.DIRT, Blocks.GRASS_BLOCK, Blocks.AIR};
        for (int i = 0; i < want.length; i++) check("flat layer " + i, want[i].defaultBlockState(), chunk.getBlockState(new BlockPos(87, -64 + i, 100)));
        check("flat base height", -59, flat.getBaseHeight(0, 0, Heightmap.Types.WORLD_SURFACE_WG, level, level.getChunkSource().randomState()));
    }

    private static Structure structure(String id) { return NmsWorldgen.structures().get(new ResourceLocation(id)); }

    private static void structures(FurnaceTestServer server, CraftWorld w, ServerLevel level) throws Exception {
        Structure treasure = structure("minecraft:buried_treasure"), village = structure("minecraft:village_plains"), outpost = structure("minecraft:pillager_outpost");
        check("village adaptation", "BEARD_THIN", village.terrainAdaptation().name());
        check("treasure adaptation", "NONE", treasure.terrainAdaptation().name());
        check("treasure step", "UNDERGROUND_STRUCTURES", treasure.step().name());
        check("village biomes", true, village.biomes().stream().anyMatch(h -> h.unwrapKey().orElseThrow().location().getPath().equals("plains")));
        check("village spawns", true, village.spawnOverrides().isEmpty());
        check("outpost spawns", true, outpost.spawnOverrides().containsKey(net.minecraft.world.entity.MobCategory.MONSTER));

        var found = w.locateNearestStructure(new Location(w, 0, 64, 0), org.bukkit.generator.structure.Structure.BURIED_TREASURE, 100, false);
        ChunkGenerator own = level.getChunkSource().getGenerator();
        var nearest = own.findNearestMapStructure(level, HolderSet.direct(List.of(Holder.direct(treasure))), new BlockPos(0, 64, 0), 100, false);
        check("nearest treasure", found.getLocation().getBlockX() + "," + found.getLocation().getBlockZ(), nearest.getFirst().getX() + "," + nearest.getFirst().getZ());
        check("nearest treasure structure", treasure, nearest.getSecond().value());
        int cx = found.getLocation().getBlockX() >> 4, cz = found.getLocation().getBlockZ() >> 4;
        ChunkPos pos = new ChunkPos(cx, cz);
        w.setChunkForceLoaded(cx, cz, true);
        for (long end = System.nanoTime() + 90_000_000_000L; !w.isChunkLoaded(cx, cz) && System.nanoTime() < end; ) {
            server.tick(1);
            Thread.sleep(20);
        }
        check("treasure chunk is loaded", true, w.isChunkLoaded(cx, cz));
        var sm = level.structureManager();
        check("generates structures", true, go(sm, "shouldGenerateStructures"));
        check("same registry access", level.registryAccess(), go(sm, "registryAccess"));
        check("presence", "START_PRESENT", go(sm, "checkStructurePresence", pos, treasure, false).toString());
        check("absence", "START_NOT_PRESENT", go(sm, "checkStructurePresence", pos, village, false).toString());

        String errors = w.furnaceHandle().scheduler(new org.domi.furnace.api.world.BlockPos(cx << 4, 64, cz << 4)).submit(() -> {
            try {
                startsOnOwner(level, treasure, pos);
                return "";
            } catch (Throwable t) {
                var sw = new java.io.StringWriter();
                t.printStackTrace(new java.io.PrintWriter(sw));
                return sw.toString();
            }
        }).get(60, TimeUnit.SECONDS);
        check("starts on the owner thread", "", errors);

        // 가리킨 것으로 적으면 건너뛰는 찾기에서는 없다
        StructureStart start = level.getChunk(cx, cz).getStartForStructure(treasure);
        go(sm, "addReference", start);
        check("referenced start is skipped", "START_NOT_PRESENT", go(sm, "checkStructurePresence", pos, treasure, true).toString());
        check("referenced start is present", "START_PRESENT", go(sm, "checkStructurePresence", pos, treasure, false).toString());
    }

    private static void startsOnOwner(ServerLevel level, Structure treasure, ChunkPos pos) throws Exception {
        StructureStart start = level.getChunk(pos.x, pos.z).getStartForStructure(treasure);
        check("has pieces", false, start.getPieces().isEmpty());
        var piece = start.getPieces().get(0);

        var server = net.minecraft.server.MinecraftServer.getServer();
        var context = new StructurePieceSerializationContext(new org.domi.furnace.compat.nms.NmsCurrentResources(), server.registryAccess(), server.getStructureManager());
        CompoundTag tag = start.createTag(context, pos);
        check("tag id", "minecraft:buried_treasure", tag.getString("id"));
        check("tag pieces", start.getPieces().size(), tag.getList("Children", 10).size());

        // 저장 꼴로 플러그인이 다시 만든 시작
        StructureStart made = (StructureStart) StructureStart.class.getMethod("loadStaticStart", StructurePieceSerializationContext.class, CompoundTag.class, long.class)
                .invoke(null, context, tag, level.getSeed());
        check("made start is valid", true, made.isValid());
        check("made start structure", treasure, made.getStructure());
        check("made start tag", tag, made.createTag(context, pos));
        check("made start piece box", piece.getBoundingBox(), made.getPieces().get(0).getBoundingBox());
        check("made start box", piece.getBoundingBox(), made.getBoundingBox());
        BlockPos chest = new BlockPos(piece.getBoundingBox().minX(), piece.getBoundingBox().minY(), piece.getBoundingBox().minZ());
        check("the server's chest", Blocks.CHEST, level.getBlockState(chest).getBlock());
        level.setBlock(chest, Blocks.SANDSTONE.defaultBlockState(), 2);
        // 묻힌 보물은 놓을 때 표면에서 내려가며 자리를 찾는다 — 상자는 다시 그 기둥 안에 놓인다
        made.placeInChunk(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(1L),
                new net.minecraft.world.level.levelgen.structure.BoundingBox(pos.getMinBlockX(), -64, pos.getMinBlockZ(), pos.getMaxBlockX(), 319, pos.getMaxBlockZ()), pos);
        BlockPos placed = null;
        for (int y = 319; y >= -64 && placed == null; y--) if (level.getBlockState(chest.atY(y)).is(Blocks.CHEST)) placed = chest.atY(y);
        check("made start places its chest", true, placed != null);
        check("invalid start", false, StructureStart.INVALID_START.isValid());
        check("invalid start tag", "INVALID", StructureStart.INVALID_START.createTag(context, pos).getString("id"));
        check("invalid start pieces", List.of(), StructureStart.INVALID_START.getPieces());
    }


    /** 구조물 상자 방향·나무 자리 판정: Paper 몸통이 서버 레벨을 읽는다. */
    private static void cellRules(FurnaceTestServer server) throws Exception {
        ServerLevel level = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle();
        server.loadChunk(0, 0);
        // 1.20.1 의 CraftBukkit 에는 감싼 레벨(TransformerGeneratorAccess)이 없어 서버 레벨만 본다
        var reorient = net.minecraft.world.level.levelgen.structure.StructurePiece.class.getMethod("reorient", net.minecraft.world.level.BlockGetter.class, BlockPos.class,
                net.minecraft.world.level.block.state.BlockState.class);
        Class<?> tree = Class.forName("net.minecraft.world.level.levelgen.feature.TreeFeature");
        var airOrLeaves = tree.getMethod("isAirOrLeaves", net.minecraft.world.level.LevelSimulatedReader.class, BlockPos.class);
        var validTreePos = tree.getMethod("validTreePos", net.minecraft.world.level.LevelSimulatedReader.class, BlockPos.class);
        String error = server.onRegion(new org.domi.furnace.api.world.BlockPos(8, 100, 8), () -> {
            try {
                BlockPos c = new BlockPos(8, 100, 8);
                BlockPos[] around = {c.north(), c.east(), c.south(), c.west()};
                // {주변 칸 네 개(s=돌, c=상자, .=공기), 기대 방향}: 상자가 있으면 그대로(north), 돌이 하나면 그 반대쪽, 둘 이상이면 원래 방향에서 막힌 만큼
                String[][] cases = {{"....", "north"}, {".s..", "west"}, {"..s.", "north"}, {"s...", "south"}, {".s.s", "north"}, {"c.s.", "north"}, {"s.s.", "west"}};
                for (String[] k : cases) {
                    for (int d = 0; d < 4; d++) {
                        Block b = switch (k[0].charAt(d)) { case 's' -> Blocks.STONE; case 'c' -> Blocks.CHEST; default -> Blocks.AIR; };
                        level.setBlock(around[d], b.defaultBlockState(), 2);
                    }
                    for (Object on : new Object[]{level}) {
                        var got = (net.minecraft.world.level.block.state.BlockState) reorient.invoke(null, on, c, Blocks.CHEST.defaultBlockState());
                        check("chest facing with neighbours " + k[0] + " on " + on.getClass().getSimpleName(), k[1],
                                org.domi.furnace.server.block.B.prop("facing").valueName(got.furnaceStateId()));
                    }
                }
                Object[][] cells = {{Blocks.AIR, true, true}, {Blocks.OAK_LEAVES, true, true}, {Blocks.GRASS, false, true}, {Blocks.STONE, false, false},
                        {Blocks.WATER, false, true}, {Blocks.VINE, false, true}};
                for (Object[] k : cells) {
                    level.setBlock(c, ((Block) k[0]).defaultBlockState(), 2);
                    for (Object on : new Object[]{level}) {
                        check("isAirOrLeaves " + k[0], k[1], airOrLeaves.invoke(null, on, c));
                        check("validTreePos " + k[0], k[2], validTreePos.invoke(null, on, c));
                    }
                }
                return "";
            } catch (Throwable t) {
                var sw = new java.io.StringWriter();
                t.printStackTrace(new java.io.PrintWriter(sw));
                return sw.toString();
            }
        });
        check("cell rules", "", error);
    }
}
