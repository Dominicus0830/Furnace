package org.domi.furnace.compat.shimgen.o3;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/** 구조물 틀 관리자 — shim 쪽. {@link StructureTemplatesShellTest} 가 따로 된 로더에서 부른다. Paper 몸통에만 있는 멤버는 반사로 부른다. */
public final class ShimStructureTemplatesProbe {
    private ShimStructureTemplatesProbe() {}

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

    private static final Class<?> M = StructureTemplateManager.class, T = StructureTemplate.class;
    private static final Class<?>[] ID = {ResourceLocation.class};

    static ResourceLocation id(String s) { return ResourceLocation.parse(s); }

    static Optional<StructureTemplate> get(StructureTemplateManager m, String id) throws Exception { return call(m, M, "get", ID, id(id)); }

    static StructureTemplate getOrCreate(StructureTemplateManager m, String id) throws Exception { return call(m, M, "getOrCreate", ID, id(id)); }

    static List<String> list(StructureTemplateManager m) throws Exception {
        try (Stream<ResourceLocation> s = call(m, M, "listTemplates", new Class<?>[0])) {
            return s.map(ResourceLocation::toString).toList();
        }
    }

    private static void body(FurnaceTestServer server) throws Exception {
        ServerLevel level = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle();
        var fw = ((CraftWorld) Bukkit.getWorlds().get(0)).furnaceHandle();
        StructureTemplateManager m = level.getStructureManager();
        var structures = Furnace.server().structures();
        check("one manager per server", true, m == level.getServer().getStructureManager());

        // 데이터 팩에 없는 이름은 "없음"을 기억하고, getOrCreate 는 빈 틀을 넣는다
        check("unknown", Optional.empty(), get(m, "probe:none"));
        check("remembered as missing", true, m.structureRepository.containsKey(id("probe:none")));
        StructureTemplate made = getOrCreate(m, "probe:made");
        check("same object", true, made == get(m, "probe:made").orElseThrow());
        check("server has it", true, structures.registeredTemplate(fw, "probe:made").isPresent());

        // NMS 로 채운 내용을 서버가 본다
        var at = new org.domi.furnace.api.world.BlockPos(4, 100, 4);
        server.onRegion(at, () -> {
            level.setBlock(new BlockPos(4, 100, 4), Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(new BlockPos(5, 100, 4), Blocks.OAK_LOG.defaultBlockState(), 2);
            level.setBlock(new BlockPos(5, 101, 4), Blocks.CHEST.defaultBlockState(), 2);
            try {
                call(made, T, "fillFromWorld", new Class<?>[] {Level.class, BlockPos.class, Vec3i.class, boolean.class, Block.class},
                        level, new BlockPos(4, 100, 4), new Vec3i(2, 2, 1), false, Blocks.STRUCTURE_VOID);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
            return null;
        });
        made.setAuthor("probe");
        check("size", new Vec3i(2, 2, 1), made.getSize());
        var info = structures.templateInfo(fw, "probe:made").orElseThrow();
        check("server size", "2,2,1", info.sizeX() + "," + info.sizeY() + "," + info.sizeZ());
        CompoundTag saved = made.save(new CompoundTag());
        check("server nbt", saved, CompoundTag.fromFurnace(structures.registeredTemplate(fw, "probe:made").orElseThrow().toNbt()));
        check("bukkit sees it", 2, Bukkit.getStructureManager().getStructure(new NamespacedKey("probe", "made")).getSize().getBlockX());

        // 서버(Bukkit) 쪽에서 바꾼 것이 같은 NMS 객체에 보인다
        var other = getOrCreate(m, "probe:small");
        server.onRegion(at, () -> {
            level.setBlock(new BlockPos(6, 100, 4), Blocks.GOLD_BLOCK.defaultBlockState(), 2);
            Bukkit.getStructureManager().getStructure(new NamespacedKey("probe", "small"))
                    .fill(new org.bukkit.Location(level.getWorld(), 6, 100, 4), new org.bukkit.util.BlockVector(1, 1, 1), false);
            return null;
        });
        check("same object after a server change", true, other == get(m, "probe:small").orElseThrow());
        check("new size", new Vec3i(1, 1, 1), other.getSize());
        Object first = other.palettes.get(0).blocks().get(0);
        check("new block", Blocks.GOLD_BLOCK.defaultBlockState(), call(first, first.getClass(), "state", new Class<?>[0]));

        // 저장·목록·다시 읽기·지우기
        check("save", true, call(m, M, "save", ID, id("probe:made")));
        check("saved file", true, Files.isRegularFile(structures.templateFile(fw, "probe:made")));
        check("listed", true, list(m).contains("probe:made"));
        call(m, M, "remove", ID, id("probe:made"));
        check("removed on the server", false, structures.registeredTemplate(fw, "probe:made").isPresent());
        StructureTemplate again = get(m, "probe:made").orElseThrow();
        check("read from the file", true, again != made);
        check("same content", saved, again.save(new CompoundTag()));
        check("no author in files", "?", again.getAuthor());

        // 저장소 맵으로 바로 넣고 빼기
        StructureTemplate mine = call(m, M, "readStructure", new Class<?>[] {CompoundTag.class}, saved);
        check("put", null, m.structureRepository.put(id("probe:mine"), Optional.of(mine)));
        check("put is visible", 2, structures.templateInfo(fw, "probe:mine").orElseThrow().sizeX());
        check("same object from the map", true, mine == m.structureRepository.get(id("probe:mine")).orElseThrow());
        check("keys", true, m.structureRepository.keySet().containsAll(List.of(id("probe:mine"), id("probe:made"), id("probe:none"))));
        m.structureRepository.remove(id("probe:mine"));
        check("gone", false, structures.registeredTemplate(fw, "probe:mine").isPresent());

        generatorAccess(server, level);
    }

    /** 구조물 조각이 레벨을 감싸는 것: 변형기가 없으면 모두 안쪽 레벨로 넘긴다. */
    private static void generatorAccess(FurnaceTestServer server, ServerLevel level) throws Exception {
        Class<?> d = Class.forName("org.bukkit.craftbukkit.util.DelegatedGeneratorAccess"), t = Class.forName("org.bukkit.craftbukkit.util.TransformerGeneratorAccess");
        Object access = t.getConstructor().newInstance();
        call(access, d, "setHandle", new Class<?>[] {WorldGenLevel.class}, level);
        check("handle", true, level == call(access, d, "getHandle", new Class<?>[0]));
        LevelAccessor a = (LevelAccessor) access;
        BlockPos gold = new BlockPos(6, 100, 4);
        var at = new org.domi.furnace.api.world.BlockPos(6, 100, 4);
        check("reads through", Blocks.GOLD_BLOCK.defaultBlockState(), server.onRegion(at, () -> a.getBlockState(gold)));
        check("height", level.getMinBuildHeight(), a.getMinBuildHeight());
        check("no transformer", null, call(access, t, "getStructureTransformer", new Class<?>[0]));
        check("writes through", Blocks.DIRT.defaultBlockState(), server.onRegion(at, () -> {
            a.setBlock(gold, Blocks.DIRT.defaultBlockState(), 2);
            return level.getBlockState(gold);
        }));

        // 변형기: 놓을 블록을 플러그인이 바꾸고, 영역으로 그 레벨을 읽고 쓴다
        List<String> seen = new ArrayList<>();
        org.bukkit.util.BlockTransformer swap = (region, x, y, z, current, state) -> {
            seen.add(current.getType() + " over " + state.getWorld().getType() + " in " + region.getType(x, y, z) + " " + region.getCenterChunkX() + "," + region.getCenterChunkZ());
            region.setType(x, y + 1, z, org.bukkit.Material.GLASS);
            var out = current.copy();
            out.setType(org.bukkit.Material.DIAMOND_BLOCK);
            return out;
        };
        Class<?> c = Class.forName("org.bukkit.craftbukkit.util.CraftStructureTransformer");
        Object transformer = c.getConstructor(WorldGenLevel.class, net.minecraft.world.level.ChunkPos.class, java.util.Collection.class, java.util.Collection.class)
                .newInstance(level, new net.minecraft.world.level.ChunkPos(0, 0), List.of(swap), List.of());
        call(access, t, "setStructureTransformer", new Class<?>[] {c}, transformer);
        check("transformed", List.of(Blocks.DIAMOND_BLOCK.defaultBlockState(), Blocks.GLASS.defaultBlockState()), server.onRegion(at, () -> {
            a.setBlock(gold, Blocks.IRON_BLOCK.defaultBlockState(), 2);
            return List.of(level.getBlockState(gold), level.getBlockState(gold.above()));
        }));
        check("transformer saw", List.of("IRON_BLOCK over DIRT in DIRT 0,0"), seen);
        call(transformer, c, "discard", new Class<?>[0]);
    }
}
