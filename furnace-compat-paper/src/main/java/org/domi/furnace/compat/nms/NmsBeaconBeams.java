package org.domi.furnace.compat.nms;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * 신호기 광선 구간. 서버에는 색 구간이 없어(클라이언트가 그린다) 플러그인이 물을 때만 바닐라 {@code BeaconBlockEntity#tick} 의 훑기를 그 자리에서 돈다.
 * 바닐라는 여러 틱에 나눠 훑은 마지막 결과를 주고 여기서는 지금 블록의 결과를 준다.
 */
public final class NmsBeaconBeams {
    private NmsBeaconBeams() {}

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static List sections(BlockEntity be) {
        List out = new ArrayList();
        Level level = be.getLevel();
        if (level == null) return out;
        BlockPos pos = be.getBlockPos();
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ());
        Object section = null;
        int color = 0;
        for (BlockPos p = pos; p.getY() <= top; p = p.above()) {
            var state = level.getBlockState(p);
            DyeColor dye = beamColor(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath());
            if (dye != null) {
                int next = dye.getTextureDiffuseColor();
                if (out.size() > 1 && next == color) grow(section);
                else {
                    color = out.size() <= 1 ? next : average(color, next);
                    section = new BeaconBlockEntity.BeaconBeamSection(color);
                    out.add(section);
                }
            } else if (section != null && (state.getLightBlock(level, p) < 15 || state.is(Blocks.BEDROCK))) {
                grow(section);
            } else {
                out.clear();
                break;
            }
        }
        return out;
    }

    /** 바닐라 BeaconBeamBlock: 신호기(흰색)와 색유리·색유리판. */
    static DyeColor beamColor(String block) {
        if (block.equals("beacon")) return DyeColor.WHITE;
        int cut = block.endsWith("_stained_glass") ? block.length() - "_stained_glass".length()
            : block.endsWith("_stained_glass_pane") ? block.length() - "_stained_glass_pane".length() : -1;
        return cut < 0 ? null : DyeColor.byName(block.substring(0, cut), null);
    }

    static int average(int a, int b) {
        int out = 0;
        for (int shift = 0; shift < 32; shift += 8) out |= (((a >>> shift & 255) + (b >>> shift & 255)) / 2) << shift;
        return out;
    }

    private static void grow(Object section) {
        try {
            var m = section.getClass().getDeclaredMethod("increaseHeight");
            m.setAccessible(true);
            m.invoke(section);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("BeaconBeamSection#increaseHeight", e);
        }
    }
}
