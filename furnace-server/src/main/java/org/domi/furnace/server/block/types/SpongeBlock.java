// 바닐라 SpongeBlock: 놓이거나 이웃이 바뀌면 거리 6·최대 64칸의 물을 빨아들이고 젖은 스펀지가 된다.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.Orientation;
import org.domi.furnace.server.entity.ItemStack;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockCapture;
import org.domi.furnace.server.block.BlockBehavior;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Fluids;
import org.domi.furnace.server.block.Pos;

@VanillaPort("net.minecraft.world.level.block.SpongeBlock")
public class SpongeBlock extends BlockBehavior {

    private static final int WET_SPONGE = B.id("wet_sponge"), KELP = B.id("kelp"), KELP_PLANT = B.id("kelp_plant"),
            SEAGRASS = B.id("seagrass"), TALL_SEAGRASS = B.id("tall_seagrass");

    public SpongeBlock(int block) { super(block); }

    @Override
    public void onPlace(int state, BlockLevel level, Pos pos, int oldState, boolean moved) {
        if (!B.is(oldState, block)) tryAbsorbWater(level, pos);
    }

    @Override
    public void neighborChanged(int state, BlockLevel level, Pos pos, int sourceBlock, Orientation orientation, boolean moved) {
        tryAbsorbWater(level, pos);
        super.neighborChanged(state, level, pos, sourceBlock, orientation, moved);
    }

    protected void tryAbsorbWater(BlockLevel level, Pos pos) {
        if (absorb(level, pos)) {
            level.setBlock(pos, B.defaultState(WET_SPONGE), 2);
            level.playSound(null, pos, "minecraft:block.sponge.absorb", "blocks", 1.0F, 1.0F);
        }
    }

    /**
     * 흡수 한 번. 듣는 처리기가 있으면 Paper 처럼 쓰기를 모아(읽기는 옛 월드 — 칸마다 한 번만 보므로 결과가 같다) SpongeAbsorbEvent 를 부른 뒤 적용한다.
     * 해초류의 드롭은 적용할 때 떨군다. 취소되면 거짓.
     */
    private boolean absorb(BlockLevel level, Pos pos) {
        if (level.blockCapture() != null || !level.gameEvents().wantsSpongeAbsorb()) return removeWaterBreadthFirstSearch(level, pos, null);
        var cap = new BlockCapture();
        if (!level.captureInto(cap)) return removeWaterBreadthFirstSearch(level, pos, null);
        Set<Long> plants = new HashSet<>();
        boolean absorbed;
        try {
            absorbed = removeWaterBreadthFirstSearch(level, pos, plants);
        } finally {
            level.captureInto(null);
        }
        if (cap.isEmpty()) return absorbed;
        var chosen = level.gameEvents().spongeAbsorb(level.dimension(), pos, cap.snapshot());
        if (chosen == null) return false;
        for (long[] w : chosen) {
            Pos p = new Pos((int) w[0], (int) w[1], (int) w[2]);
            if (plants.contains(p.asLong())) {
                int now = level.getBlockState(p);
                if (isPlant(B.block(now))) level.dropResources(now, p, INFO.hasBlockEntity(now) ? level.getBlockEntity(p) : null, null, ItemStack.EMPTY);
            }
            cap.apply(level, java.util.List.of(w));
        }
        return absorbed;
    }

    private static boolean isPlant(int block) { return block == KELP || block == KELP_PLANT || block == SEAGRASS || block == TALL_SEAGRASS; }

    /** BlockPos.breadthFirstTraversal(pos, 6, 65, 여섯 방향, 물 지우기) > 1. */
    private static boolean removeWaterBreadthFirstSearch(BlockLevel level, Pos start, Set<Long> deferred) {
        ArrayDeque<Pos> queue = new ArrayDeque<>();
        ArrayDeque<Integer> depth = new ArrayDeque<>();
        Set<Long> seen = new HashSet<>();
        queue.add(start);
        depth.add(0);
        int count = 0;
        while (!queue.isEmpty()) {
            Pos p = queue.poll();
            int d = depth.poll();
            if (seen.add(p.asLong()) && visit(level, start, p, deferred)) {
                if (++count >= 65) return count > 1;
                if (d < 6) {
                    for (int dir : Dir.ALL) {
                        queue.add(p.relative(dir));
                        depth.add(d + 1);
                    }
                }
            }
        }
        return count > 1;
    }

    /** deferred 가 있으면 해초류의 드롭은 여기서 떨구지 않고 자리만 적는다. */
    private static boolean visit(BlockLevel level, Pos start, Pos p, Set<Long> deferred) {
        if (p.equals(start)) return true;
        int state = level.getBlockState(p);
        if (!Fluids.isWater(level.getFluidState(p))) return false;
        if (BucketPickup.is(state) && BucketPickup.pickupBlock(null, level, p, state) != null) return true;
        if (B.isLiquid(state)) {
            level.setBlock(p, B.defaultState("air"), 3);
        } else {
            int b = B.block(state);
            if (!isPlant(b)) return false;
            if (deferred != null) deferred.add(p.asLong());
            else level.dropResources(state, p, INFO.hasBlockEntity(state) ? level.getBlockEntity(p) : null, null, ItemStack.EMPTY);
            level.setBlock(p, B.defaultState("air"), 3);
        }
        return true;
    }
}
