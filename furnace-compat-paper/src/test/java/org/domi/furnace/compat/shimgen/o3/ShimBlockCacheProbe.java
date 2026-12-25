package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 블록 상태 캐시 값(2026-12-20) — 전체 껍데기 쪽. {@link BlockCacheShellTest} 가 전체 껍데기 로더에 올려 부른다.
 * 바닐라 Cache 의 propagatesSkylightDown·occlusionShapes·hasCache 가 상태마다 바닐라 값으로 나오는지 본다(값은 바닐라 1.21.1 블록 클래스 규칙).
 */
public final class ShimBlockCacheProbe {
    private ShimBlockCacheProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    static boolean faceEmpty(BlockState s, Direction d) { return s.getFaceOcclusionShape(null, BlockPos.ZERO, d).furnaceBoxes().length == 0; }

    static Object call(Object target, String name, Object... args) throws Exception {
        for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass()) {
            for (var m : c.getDeclaredMethods()) {
                if (m.getName().equals(name) && m.getParameterCount() == args.length) {
                    m.setAccessible(true);
                    return m.invoke(target, args);
                }
            }
        }
        throw new NoSuchMethodException(name);
    }

    @SuppressWarnings("unchecked")
    /** 블록을 그 블록의 코덱으로 쓴 JSON — 코덱의 getter 가 값을 읽는다. */
    private static String encoded(Object block) throws Exception {
        Object codec = call(call(block, "codec"), "codec");
        Object ops = Class.forName("com.mojang.serialization.JsonOps").getField("INSTANCE").get(null);
        var encode = Class.forName("com.mojang.serialization.Encoder").getMethod("encodeStart", Class.forName("com.mojang.serialization.DynamicOps"), Object.class);
        Object result = encode.invoke(codec, ops, block);
        return String.valueOf(Class.forName("com.mojang.serialization.DataResult").getMethod("getOrThrow").invoke(result));
    }

    public static List<String> run() throws Exception {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            server.tick(1);
            check(out, "stone skylight", false, Blocks.STONE.defaultBlockState().propagatesSkylightDown(null, BlockPos.ZERO));
            check(out, "air skylight", true, Blocks.AIR.defaultBlockState().propagatesSkylightDown(null, BlockPos.ZERO));
            check(out, "glass skylight", true, Blocks.GLASS.defaultBlockState().propagatesSkylightDown(null, BlockPos.ZERO));
            check(out, "water skylight", false, Blocks.WATER.defaultBlockState().propagatesSkylightDown(null, BlockPos.ZERO));
            check(out, "stone hasCache", true, Blocks.STONE.defaultBlockState().moonrise$hasCache());
            check(out, "moving piston hasCache", false, Blocks.MOVING_PISTON.defaultBlockState().moonrise$hasCache());
            BlockState stone = Blocks.STONE.defaultBlockState();
            for (Direction d : Direction.values()) check(out, "stone face " + d, false, faceEmpty(stone, d));
            BlockState slab = Blocks.OAK_SLAB.defaultBlockState();   // 바닐라 기본값 type=bottom
            check(out, "bottom slab down", false, faceEmpty(slab, Direction.DOWN));
            check(out, "bottom slab up", true, faceEmpty(slab, Direction.UP));
            // 두 번째 물음은 같은 값(캐시)
            check(out, "stone skylight again", false, stone.propagatesSkylightDown(null, BlockPos.ZERO));
            // 플러그인이 새로 만든 상태: 속성과 블록 성질을 읽을 수 있고 표준 객체는 아니다
            @SuppressWarnings({"unchecked", "rawtypes"})
            var type = (net.minecraft.world.level.block.state.properties.Property) Blocks.OAK_SLAB.getStateDefinition().getProperty("type");
            BlockState top = (BlockState) slab.cycle(type);
            var values = new it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap<net.minecraft.world.level.block.state.properties.Property<?>, Comparable<?>>(top.getValues());
            BlockState made = new BlockState(Blocks.OAK_SLAB, values, null);
            check(out, "made state is new object", false, made == top);
            check(out, "made block", Blocks.OAK_SLAB, made.getBlock());
            check(out, "made type", top.getValue(type), made.getValue(type));
            check(out, "made state id", top.furnaceStateId(), made.furnaceStateId());
            check(out, "made face up", faceEmpty(top, Direction.UP), faceEmpty(made, Direction.UP));
            // 값 메서드(2026-12-23): 속성 번호, 담장 모양 번호, 액체 상태, 표시 이름
            var power = (net.minecraft.world.level.block.state.properties.IntegerProperty) Blocks.REDSTONE_WIRE.getStateDefinition().getProperty("power");
            check(out, "power id", 7, power.getInternalIndex(7));
            check(out, "power id out of range", -1, power.getInternalIndex(16));
            check(out, "slab type id", 2, ((net.minecraft.world.level.block.state.properties.Property<net.minecraft.world.level.block.state.properties.SlabType>)
                    (Object) type).getInternalIndex(net.minecraft.world.level.block.state.properties.SlabType.DOUBLE));
            var north = (net.minecraft.world.level.block.state.properties.Property<Boolean>) (Object) Blocks.OAK_FENCE.getStateDefinition().getProperty("north");
            BlockState fence = Blocks.OAK_FENCE.defaultBlockState().setValue(north, true);
            check(out, "fence index north", 4, call(Blocks.OAK_FENCE, "getAABBIndex", fence));
            var fluid = (net.minecraft.world.level.material.FluidState) call(Blocks.WATER, "getFluidState", Blocks.WATER.defaultBlockState());
            check(out, "water fluid", Blocks.WATER.defaultBlockState().getFluidState(), fluid);
            check(out, "item id", "item.minecraft.apple", call(net.minecraft.world.item.Items.APPLE, "getOrCreateDescriptionId"));
            check(out, "structure mode name", true, net.minecraft.world.level.block.state.properties.StructureMode.SAVE.getDisplayName() != null);
            var spreader = call(Blocks.SCULK_VEIN, "getSpreader");
            var sameSpace = call(Blocks.SCULK_VEIN, "getSameSpaceSpreader");
            check(out, "vein spreaders", true, spreader != null && sameSpace != null && spreader != sameSpace);
            check(out, "vein spreader same object", true, spreader == call(Blocks.SCULK_VEIN, "getSpreader"));
            call(Blocks.STONE.defaultBlockState(), "initCache");
            check(out, "stone skylight after rebuild", false, stone.propagatesSkylightDown(null, BlockPos.ZERO));

            // 블록 코덱: 아무것도 부르지 않은 채 표를 먼저 읽어도 채워져 있어야 한다
            Class<?> cauldron = Class.forName("net.minecraft.core.cauldron.CauldronInteraction");
            var water = cauldron.getField("WATER").get(null);
            var table = (java.util.Map<?, ?>) call(water, "map");
            check(out, "water table filled", true, table.containsKey(net.minecraft.world.item.Items.BUCKET));
            check(out, "water cauldron encodes", true, encoded(Blocks.WATER_CAULDRON).contains("\"interactions\":\"water\""));
            check(out, "sapling encodes", true, encoded(Blocks.OAK_SAPLING).contains("\"tree\":\"oak\""));
            check(out, "sapling codec", true, call(Blocks.OAK_SAPLING, "codec") != null);
            check(out, "propagule codec", true, call(Blocks.MANGROVE_PROPAGULE, "codec") != null);
            check(out, "cauldron codec", true, call(Blocks.WATER_CAULDRON, "codec") != null);
        } finally {
            server.close();
        }
        return out;
    }
}
