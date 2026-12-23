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
        } finally {
            server.close();
        }
        return out;
    }
}
