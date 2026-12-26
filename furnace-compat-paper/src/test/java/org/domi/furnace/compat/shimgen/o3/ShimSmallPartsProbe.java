package org.domi.furnace.compat.shimgen.o3;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.TagTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.FurnaceStructure;
import net.minecraft.world.level.levelgen.structure.FurnaceStructureType;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.NmsWorldgen;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 작은 자리들(2026-12-23) — shim 쪽: 모양의 Paper 전용 계산, NBT 건너뛰기, Mojang 수학, 구조물의 진짜 클래스와 그 클래스의 시작 자리 찾기.
 * {@link SmallPartsShellTest} 가 전체 껍데기 로더에 올려 부른다. 손 shim 컴파일 틀에 없는 멤버는 리플렉션으로 부른다.
 */
public final class ShimSmallPartsProbe {

    private ShimSmallPartsProbe() {}

    private static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    private static Object call(Object self, Class<?> owner, String name, Class<?>[] types, Object... args) throws Exception {
        var m = owner.getMethod(name, types);
        try {
            return m.invoke(self, args);
        } catch (java.lang.reflect.InvocationTargetException e) {
            if (e.getCause() instanceof Exception x) throw x;
            throw (Error) e.getCause();
        }
    }

    public static List<String> run() {
        List<String> out = new ArrayList<>();
        CraftWorld created = null;
        FurnaceTestServer server = null;
        try {
            server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).multiWorld(true).start();
            Bukkit.setServer(CraftServer.INSTANCE);
            shapes(out);
            nbt(out);
            math(out);
            created = (CraftWorld) Bukkit.createWorld(new org.bukkit.WorldCreator("small-parts").seed(0L));
            structures(out, created.getHandle());
            pools(out, created.getHandle());
        } catch (Throwable t) {
            var sw = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(sw));
            out.add("threw: " + sw);
        } finally {
            if (server != null && created != null) {
                try {
                    if (!server.api().unloadWorld(created.furnaceHandle(), false).get(60, java.util.concurrent.TimeUnit.SECONDS)) out.add("world did not unload");
                } catch (Throwable t) {
                    out.add("unload threw: " + t);
                }
            }
            if (server != null) server.close();
        }
        return out;
    }

    /** Paper 가 모양에 더한 계산이 바닐라 격자와 같은 답을 내는가. */
    private static void shapes(List<String> out) throws Exception {
        Class<?>[] six = {double.class, double.class, double.class, double.class, double.class, double.class};
        VoxelShape slab = (VoxelShape) call(null, Shapes.class, "box", six, 0.0, 0.0, 0.0, 1.0, 0.5, 1.0);
        VoxelShape post = (VoxelShape) call(null, Shapes.class, "box", six, 0.25, 0.5, 0.25, 0.75, 1.0, 0.75);
        Class<?>[] two = {VoxelShape.class, VoxelShape.class};
        VoxelShape both = (VoxelShape) call(null, Shapes.class, "or", two, slab, post);
        Class<?>[] none = {};
        // Paper: 격자가 한 칸(1×1×1)일 때만 상자 하나로 적어 둔다 — 반블록은 두 칸 격자라 아니다
        check(out, "block single box", new AABB(0, 0, 0, 1, 1, 1), call(Shapes.block(), VoxelShape.class, "moonrise$getSingleAABBRepresentation", none));
        check(out, "slab has no single box", null, call(slab, VoxelShape.class, "moonrise$getSingleAABBRepresentation", none));
        check(out, "two boxes have no single box", null, call(both, VoxelShape.class, "moonrise$getSingleAABBRepresentation", none));
        check(out, "block is full", true, call(Shapes.block(), VoxelShape.class, "moonrise$isFullBlock", none));
        check(out, "slab is not full", false, call(slab, VoxelShape.class, "moonrise$isFullBlock", none));
        check(out, "block occludes", true, call(Shapes.block(), VoxelShape.class, "moonrise$occludesFullBlock", none));
        check(out, "boxes of the joined shape", List.of(new AABB(0, 0, 0, 1, 0.5, 1), new AABB(0.25, 0.5, 0.25, 0.75, 1, 0.75)).size(),
                ((List<?>) call(both, VoxelShape.class, "toAabbs", none)).size());
        VoxelShape or = (VoxelShape) call(slab, VoxelShape.class, "moonrise$orUnoptimized", new Class<?>[] {VoxelShape.class}, post);
        check(out, "cached or is the same object", true, or == call(slab, VoxelShape.class, "moonrise$orUnoptimized", new Class<?>[] {VoxelShape.class}, post));
        VoxelShape moved = (VoxelShape) call(slab, VoxelShape.class, "move", new Class<?>[] {double.class, double.class, double.class}, 3.0, 4.0, 5.0);
        check(out, "moved offset", List.of(3.0, 4.0, 5.0), List.of(call(moved, VoxelShape.class, "moonrise$offsetX", none),
                call(moved, VoxelShape.class, "moonrise$offsetY", none), call(moved, VoxelShape.class, "moonrise$offsetZ", none)));
        check(out, "moved bounds", new AABB(3, 4, 5, 4, 4.5, 6), call(moved, VoxelShape.class, "bounds", none));
        check(out, "empty joined with empty", true, ((VoxelShape) call(null, Shapes.class, "or", two, Shapes.empty(), Shapes.empty())).isEmpty());
    }

    /** 종류마다 하나를 쓰고 건너뛰면 그 뒤 바이트가 바로 나온다. */
    private static void nbt(List<String> out) throws Exception {
        CompoundTag c = new CompoundTag();
        c.putByte("b", (byte) 1);
        c.putShort("s", (short) 2);
        c.putInt("i", 3);
        c.putLong("l", 4L);
        c.putFloat("f", 5F);
        c.putDouble("d", 6D);
        c.putString("t", "한글 text");
        c.putByteArray("ba", new byte[] {1, 2, 3});
        c.putIntArray("ia", new int[] {1, 2, 3});
        c.putLongArray("la", new long[] {1L, 2L});
        ListTag list = new ListTag();
        for (int i = 0; i < 3; i++) list.add(net.minecraft.nbt.IntTag.valueOf(i));
        c.put("list", list);
        ListTag nested = new ListTag();
        nested.add(c.copy());
        nested.add(new CompoundTag());
        c.put("nested", nested);
        List<String> keys = new ArrayList<>(c.getAllKeys());
        for (String k : keys) skipOne(out, k, c.get(k));
        skipOne(out, "compound", c);
        var in = new DataInputStream(new ByteArrayInputStream(new byte[24]));
        TagTypes.getType(net.minecraft.nbt.Tag.TAG_LONG).skip(in, 3, NbtAccounter.unlimitedHeap());
        check(out, "three longs skipped", 0, in.available());
    }

    private static void skipOne(List<String> out, String what, net.minecraft.nbt.Tag tag) throws Exception {
        var bytes = new ByteArrayOutputStream();
        var data = new DataOutputStream(bytes);
        tag.write(data);
        data.writeInt(0x5AFE);
        var in = new DataInputStream(new ByteArrayInputStream(bytes.toByteArray()));
        TagTypes.getType(tag.getId()).skip(in, NbtAccounter.unlimitedHeap());
        check(out, "skip " + what, 0x5AFE, in.readInt());
    }

    private static void math(List<String> out) throws Exception {
        Class<?> divisor = Class.forName("com.mojang.math.Divisor");
        List<Integer> parts = new ArrayList<>();
        for (Object o : (Iterable<?>) call(null, divisor, "asIterable", new Class<?>[] {int.class, int.class}, 10, 4)) parts.add((Integer) o);
        check(out, "10 split in 4", 10, parts.stream().mapToInt(i -> i).sum());
        check(out, "10 split in 4 count", 4, parts.size());
        Class<?> axis = Class.forName("com.mojang.math.Axis");
        Object yp = axis.getField("YP").get(null);
        Object q = call(yp, axis, "rotationDegrees", new Class<?>[] {float.class}, 90F);
        check(out, "quarter turn", new org.joml.Quaternionf().rotationY((float) Math.toRadians(90)), q);
    }

    /** 서버 구조물이 바닐라와 같은 클래스·종류이고, 그 클래스의 Paper 몸통이 찾은 시작 자리의 조각 상자가 서버가 만든 것과 같다. */
    private static void structures(List<String> out, ServerLevel level) throws Exception {
        var registry = NmsWorldgen.structures();
        var generator = level.getChunkSource().getGenerator();
        Class<?> contextType = Class.forName("net.minecraft.world.level.levelgen.structure.Structure$GenerationContext");
        Class<?> stubType = Class.forName("net.minecraft.world.level.levelgen.structure.Structure$GenerationStub");
        var newContext = contextType.getConstructor(RegistryAccess.class, ChunkGenerator.class, BiomeSource.class, RandomState.class, StructureTemplateManager.class,
                long.class, ChunkPos.class, LevelHeightAccessor.class, Predicate.class);
        Predicate<Holder<net.minecraft.world.level.biome.Biome>> any = b -> true;
        int compared = 0, present = 0;
        for (Structure s : registry) {
            String key = registry.getKey(s).toString();
            check(out, key + " has its own class", false, s instanceof FurnaceStructure);
            check(out, key + " type is the registered one", s.type(), FurnaceStructureType.of(s.furnaceTypeId()));
            check(out, key + " type has a codec", true, s.type().codec() != null);
            for (int i = 0; i < 3; i++) {
                ChunkPos pos = new ChunkPos(17 * i - 9, 23 - 31 * i);
                var start = s.generate(null, level.dimension(), level.registryAccess(), generator, generator.getBiomeSource(), level.getChunkSource().randomState(),
                        level.getStructureManager(), level.getSeed(), pos, 0, level, any);
                Object context = newContext.newInstance(level.registryAccess(), generator, generator.getBiomeSource(), level.getChunkSource().randomState(),
                        level.getStructureManager(), level.getSeed(), pos, level, any);
                Optional<?> stub;
                try {
                    stub = (Optional<?>) call(s, Structure.class, "findValidGenerationPoint", new Class<?>[] {contextType}, context);
                } catch (Exception | Error e) {
                    out.add(key + " " + pos + " threw " + e);
                    break;
                }
                BoundingBox box = null;
                if (stub.isPresent()) {
                    Object builder = call(stub.get(), stubType, "getPiecesBuilder", new Class<?>[0]);
                    Object pieces = call(builder, builder.getClass(), "build", new Class<?>[0]);
                    if (!(boolean) call(pieces, pieces.getClass(), "isEmpty", new Class<?>[0])) {
                        box = (BoundingBox) call(pieces, pieces.getClass(), "calculateBoundingBox", new Class<?>[0]);
                        box = (BoundingBox) call(s, Structure.class, "adjustBoundingBox", new Class<?>[] {BoundingBox.class}, box);
                    }
                }
                check(out, key + " " + pos + " box", start.isValid() ? ShimStructureProbe.box(start.getBoundingBox()) : null, box == null ? null : ShimStructureProbe.box(box));
                compared++;
                if (box != null) present++;
            }
        }
        if (compared < 90 || present < 90) out.add("compared too few: " + compared + ", present " + present);
    }

    /** 구조물 조각 목록 레지스트리: 서버 데이터의 모든 목록이 Paper 값으로 있고, 서로 가리키는 손잡이(fallback)가 레지스트리의 그 손잡이다. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void pools(List<String> out, ServerLevel level) throws Exception {
        net.minecraft.core.Registry<Object> pools = (net.minecraft.core.Registry) level.registryAccess().lookupOrThrow((net.minecraft.resources.ResourceKey)
                net.minecraft.resources.ResourceKey.createRegistryKey(net.minecraft.resources.ResourceLocation.withDefaultNamespace("worldgen/template_pool")));
        check(out, "pool names", org.domi.furnace.api.Furnace.server().gameRegistries().worldgen("minecraft:worldgen/template_pool").keySet(),
                pools.keySet().stream().map(Object::toString).collect(java.util.stream.Collectors.toSet()));
        Class<?> type = Class.forName("net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool");
        for (Object pool : pools) {
            Holder<?> next = (Holder<?>) call(pool, type, "getFallback", new Class<?>[0]);
            check(out, pools.getKey(pool) + " fallback", true, next.isBound() && pools.getKey(next.value()) != null && pools.get(next.unwrapKey().get().location()).get() == next);
        }
        Object empty = pools.getValue(net.minecraft.resources.ResourceLocation.withDefaultNamespace("empty"));
        check(out, "empty pool leads to itself", empty, ((Holder<?>) call(empty, type, "getFallback", new Class<?>[0])).value());
        check(out, "empty pool size", 0, call(empty, type, "size", new Class<?>[0]));
        check(out, "listed among the registries", 1L, level.registryAccess().registries().filter(e -> e.key().location().getPath().equals("worldgen/template_pool")).count());
    }
}
