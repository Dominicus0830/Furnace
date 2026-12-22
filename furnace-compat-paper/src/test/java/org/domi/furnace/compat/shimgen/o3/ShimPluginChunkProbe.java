package org.domi.furnace.compat.shimgen.o3;

import ca.spottedleaf.moonrise.patches.starlight.light.SWMRNibbleArray;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.chunk.CarvingMask;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkPyramid;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/** 플러그인이 직접 만든 청크 — shim 쪽. {@link PluginChunkShellTest} 가 따로 된 로더에서 부른다. Paper 몸통에만 있는 멤버는 반사로 부른다. */
public final class ShimPluginChunkProbe {
    private ShimPluginChunkProbe() {}

    private static final List<String> OUT = new ArrayList<>();

    static void check(String what, Object expected, Object actual) {
        if (!Objects.deepEquals(expected, actual)) OUT.add(what + ": expected <" + expected + "> but was <" + actual + ">");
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

    public static List<String> run() {
        OUT.clear();
        FurnaceTestServer server = null;
        try {
            server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
            Bukkit.setServer(CraftServer.INSTANCE);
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

    /** 이름과 인자로 공개 메서드를 찾아 부른다(얇은 컴파일 틀에 없는 Paper 멤버). */
    @SuppressWarnings("unchecked")
    static <T> T go(Object self, String name, Object... args) throws Exception {
        search:
        for (Method m : self.getClass().getMethods()) {
            if (!m.getName().equals(name) || m.getParameterCount() != args.length || m.isBridge()) continue;
            for (int i = 0; i < args.length; i++) {
                Class<?> t = java.lang.invoke.MethodType.methodType(m.getParameterTypes()[i]).wrap().returnType();
                if (args[i] != null && !t.isInstance(args[i])) continue search;
            }
            m.setAccessible(true);
            try {
                return (T) m.invoke(self, args);
            } catch (InvocationTargetException e) {
                if (e.getCause() instanceof RuntimeException x) throw x;
                throw e;
            }
        }
        throw new NoSuchMethodException(self.getClass().getName() + "#" + name);
    }

    private static final Class<?>[] NONE = {};
    private static final Class<?> P = ProtoChunk.class, A = ChunkAccess.class;

    private static void body(FurnaceTestServer server) throws Exception {
        CraftWorld world = (CraftWorld) Bukkit.getWorlds().get(0);
        ServerLevel level = world.getHandle();
        Registry<Biome> biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        LevelHeightAccessor height = LevelHeightAccessor.create(-64, 384);
        ChunkPos pos = new ChunkPos(3, -5);
        ProtoChunk c = new ProtoChunk(pos, UpgradeData.EMPTY, height, biomes, null);

        check("pos", pos, c.getPos());
        check("status", ChunkStatus.EMPTY, c.getPersistedStatus());
        check("sections", 24, c.getSections().length);
        check("upgrade data", UpgradeData.EMPTY, call(c, A, "getUpgradeData", NONE));
        blocks(c);
        biomes(c, biomes);
        blockEntities(c);
        carving(c);
        structures(c, level);
        light(c);
        ticksAndMarks(c, level);
        sectionsConstructor(pos, height, biomes);
        steps();

        // 서버의 청크는 그대로다: 플러그인이 만든 청크에 쓴 것이 월드에 닿지 않는다
        server.loadChunk(3, -5);
        LevelChunk real = level.getChunk(3, -5);
        check("world untouched", Blocks.AIR.defaultBlockState(), real.getBlockState(new BlockPos(48 + 1, 200, -80 + 1)));
        check("server light is a copy", 26, real.starlight$getSkyNibbles().length);
        boolean refused = false;
        try {
            real.starlight$setSkyNibbles(c.starlight$getSkyNibbles());
        } catch (UnsupportedOperationException e) {
            refused = true;
        }
        check("server light cannot be replaced", true, refused);
    }

    private static void blocks(ProtoChunk c) throws Exception {
        var stone = Blocks.STONE.defaultBlockState();
        BlockPos low = new BlockPos(48 + 1, 10, -80 + 1), top = new BlockPos(48 + 1, 200, -80 + 1), leaves = new BlockPos(48 + 1, 203, -80 + 1);
        check("old state", Blocks.AIR.defaultBlockState(), go(c, "setBlockState", low, stone, false));
        check("read back", stone, c.getBlockState(low));
        check("old state again", stone, go(c, "setBlockState", low, Blocks.DIRT.defaultBlockState(), false));
        check("outside the height", Blocks.VOID_AIR.defaultBlockState(), go(c, "setBlockState", new BlockPos(48, 400, -80), stone, false));
        go(c, "setBlockState", top, stone, false);
        go(c, "setBlockState", leaves, Blocks.OAK_LEAVES.defaultBlockState(), false);
        // 바닐라: 단계가 적은 하이트맵만 채워진다
        check("worldgen heightmap", 203, c.getHeight(Heightmap.Types.WORLD_SURFACE_WG, 1, 1));
        check("final heightmap is not primed yet", false, c.hasPrimedHeightmap(Heightmap.Types.MOTION_BLOCKING));
        call(c, P, "setPersistedStatus", new Class<?>[] {ChunkStatus.class}, ChunkStatus.FEATURES);
        check("new status", ChunkStatus.FEATURES, c.getPersistedStatus());
        go(c, "setBlockState", low, stone, false);
        check("motion blocking", 203, c.getHeight(Heightmap.Types.MOTION_BLOCKING, 1, 1));
        check("without leaves", 200, c.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 1, 1));
        go(c, "setBlockState", leaves, Blocks.AIR.defaultBlockState(), false);
        check("goes down", 200, c.getHeight(Heightmap.Types.MOTION_BLOCKING, 1, 1));
        check("empty column", -65, c.getHeight(Heightmap.Types.MOTION_BLOCKING, 5, 5));
        long[] raw = c.getOrCreateHeightmapUnprimed(Heightmap.Types.MOTION_BLOCKING).getRawData();
        ProtoChunk other = new ProtoChunk(c.getPos(), UpgradeData.EMPTY, LevelHeightAccessor.create(-64, 384), level().registryAccess().registryOrThrow(Registries.BIOME), null);
        go(other, "setHeightmap", Heightmap.Types.MOTION_BLOCKING, raw);
        check("raw data", 200, other.getHeight(Heightmap.Types.MOTION_BLOCKING, 1, 1));
        check("highest section", 192, call(c, A, "getHighestSectionPosition", NONE));
        check("empty range", true, go(c, "isYSpaceEmpty", 100, 120));
    }

    private static ServerLevel level() { return ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle(); }

    private static void biomes(ProtoChunk c, Registry<Biome> biomes) throws Exception {
        check("default biome", true, c.getNoiseBiome(0, 0, 0).is(Biomes.PLAINS));
        c.setBiome(1, 2, 3, biomes.getHolderOrThrow(Biomes.DESERT));
        check("changed biome", true, c.getNoiseBiome(1, 2, 3).is(Biomes.DESERT));
        check("the next cell stays", true, c.getNoiseBiome(2, 2, 3).is(Biomes.PLAINS));
    }

    private static void blockEntities(ProtoChunk c) throws Exception {
        BlockPos at = new BlockPos(48 + 4, 60, -80 + 4), pending = new BlockPos(48 + 5, 60, -80 + 4);
        var chest = Blocks.CHEST.defaultBlockState();
        go(c, "setBlockState", at, chest, false);
        var be = ((EntityBlock) Blocks.CHEST).newBlockEntity(at, chest);
        go(c, "setBlockEntity", be);
        check("block entity", true, be == c.getBlockEntity(at));
        CompoundTag tag = new CompoundTag();
        tag.putString("id", "minecraft:chest");
        tag.putInt("x", pending.getX());
        tag.putInt("y", pending.getY());
        tag.putInt("z", pending.getZ());
        go(c, "setBlockEntityNbt", tag);
        check("pending nbt", tag, go(c, "getBlockEntityNbt", pending));
        check("positions", Set.of(at, pending), Set.copyOf(c.getBlockEntitiesPos()));
        go(c, "removeBlockEntity", at);
        check("removed", null, c.getBlockEntity(at));
        CompoundTag pig = new CompoundTag();
        pig.putString("id", "minecraft:pig");
        go(c, "addEntity", pig);
        check("entities", List.of(pig), go(c, "getEntities"));
    }

    private static void carving(ProtoChunk c) throws Exception {
        var air = GenerationStep.Carving.AIR;
        Class<?>[] step = {GenerationStep.Carving.class};
        check("no mask", null, call(c, P, "getCarvingMask", step, air));
        CarvingMask mask = call(c, P, "getOrCreateCarvingMask", step, air);
        call(mask, CarvingMask.class, "set", new Class<?>[] {int.class, int.class, int.class}, 3, -20, 9);
        check("same mask", true, mask == call(c, P, "getCarvingMask", step, air));
        check("carved", true, call(mask, CarvingMask.class, "get", new Class<?>[] {int.class, int.class, int.class}, 3, -20, 9));
        check("not carved", false, call(mask, CarvingMask.class, "get", new Class<?>[] {int.class, int.class, int.class}, 3, -21, 9));
    }

    private static void structures(ProtoChunk c, ServerLevel level) throws Exception {
        Registry<Structure> reg = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        Structure village = reg.iterator().next();
        check("no references", false, call(c, A, "hasAnyStructureReferences", NONE));
        c.addReferenceForStructure(village, 77L);
        check("references", Set.of(77L), Set.copyOf(c.getReferencesForStructure(village)));
        check("has references", true, call(c, A, "hasAnyStructureReferences", NONE));
        check("no start", null, c.getStartForStructure(village));
        check("starts", Map.of(), c.getAllStarts());
        check("unsaved", true, c.isUnsaved());
        c.setUnsaved(false);
        check("saved", false, c.isUnsaved());
        c.setInhabitedTime(5);
        c.incrementInhabitedTime(3);
        check("inhabited", 8L, c.getInhabitedTime());
    }

    private static void light(ProtoChunk c) throws Exception {
        SWMRNibbleArray[] sky = c.starlight$getSkyNibbles();
        check("light sections", 26, sky.length);
        check("no light yet", true, call(sky[3], SWMRNibbleArray.class, "isNullNibbleVisible", NONE));
        SWMRNibbleArray[] mine = sky.clone();
        c.starlight$setSkyNibbles(mine);
        check("kept", true, mine == c.starlight$getSkyNibbles());
        boolean[] empty = new boolean[24];
        c.starlight$setBlockEmptinessMap(empty);
        check("emptiness", true, empty == c.starlight$getBlockEmptinessMap());
        c.setLightCorrect(true);
        check("light correct", true, c.isLightCorrect());
    }

    private static void ticksAndMarks(ProtoChunk c, ServerLevel level) throws Exception {
        check("no ticks", 0, (int) go(go(c, "getBlockTicks"), "count"));
        go(c, "markPosForPostprocessing", new BlockPos(48 + 2, 60, -80 + 2));
        check("post processing", 1, ((java.util.List<?>[]) go(c, "getPostProcessing"))[(60 + 64) >> 4].size());
    }

    private static void sectionsConstructor(ChunkPos pos, LevelHeightAccessor height, Registry<Biome> biomes) throws Exception {
        LevelChunkSection[] given = new LevelChunkSection[24];
        given[5] = new LevelChunkSection(biomes);
        given[5].setBlockState(1, 2, 3, Blocks.STONE.defaultBlockState());
        var c = new ProtoChunk(pos, UpgradeData.EMPTY, given, new net.minecraft.world.ticks.ProtoChunkTicks<>(), new net.minecraft.world.ticks.ProtoChunkTicks<>(),
                height, biomes, null);
        check("given section", true, c.getSection(5) == given[5]);
        check("filled section", true, c.getSection(6).hasOnlyAir());
        check("block of the given section", Blocks.STONE.defaultBlockState(), c.getBlockState(new BlockPos(48 + 1, -64 + 5 * 16 + 2, -80 + 3)));
    }

    /** 청크 단계표: 바닐라 값(Paper 의 표와 같다). */
    private static void steps() throws Exception {
        Class<?> s = ChunkStatus.class;
        check("worldgen heightmaps", EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG), call(ChunkStatus.SURFACE, s, "heightmapsAfter", NONE));
        check("final heightmaps", 4, ((EnumSet<?>) call(ChunkStatus.CARVERS, s, "heightmapsAfter", NONE)).size());
        check("next", ChunkStatus.NOISE, call(ChunkStatus.BIOMES, s, "moonrise$getNextStatus", NONE));
        check("last", ChunkStatus.FULL, call(ChunkStatus.FULL, s, "moonrise$getNextStatus", NONE));
        check("type", "LEVELCHUNK", String.valueOf((Object) call(ChunkStatus.FULL, s, "getChunkType", NONE)));
        var features = ChunkPyramid.GENERATION_PYRAMID.getStepTo(ChunkStatus.FEATURES);
        Class<?> k = features.getClass();
        List<String> around = new ArrayList<>();
        for (int r = 0; r <= 9; r++) around.add(call(features, k, "moonrise$getRequiredStatusAtRadius", new Class<?>[] {int.class}, r).toString().substring(10));
        check("required around", List.of("carvers", "carvers", "biomes", "structure_starts", "structure_starts", "structure_starts", "structure_starts", "structure_starts",
                "structure_starts", "structure_starts"), around);
        check("steps", 12, ChunkPyramid.LOADING_PYRAMID.steps().size());
    }
}
