package org.domi.furnace.server.world.gen.feature.trunk;

import java.util.List;
import org.domi.furnace.server.world.gen.carver.WorldgenRandom;
import org.domi.furnace.server.world.gen.feature.BlockPos;
import org.domi.furnace.server.world.gen.feature.FeatureWorldView;
import org.domi.furnace.server.world.gen.feature.TreeConfig;
import org.domi.furnace.server.world.gen.feature.TreeFeature;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.levelgen.feature.trunkplacers.TrunkPlacer")
public abstract class TrunkPlacer {

    protected final int baseHeight;
    protected final int heightRandA;
    protected final int heightRandB;

    protected TrunkPlacer(int baseHeight, int heightRandA, int heightRandB) {
        this.baseHeight = baseHeight;
        this.heightRandA = heightRandA;
        this.heightRandB = heightRandB;
    }

    public final int getTreeHeight(WorldgenRandom random) {
        return baseHeight + random.nextInt(heightRandA + 1) + random.nextInt(heightRandB + 1);
    }

    public abstract List<FoliageAttachment> placeTrunk(
        FeatureWorldView view, WorldgenRandom random, int height, BlockPos origin, TreeConfig config, List<BlockPos> logs);

    protected final boolean placeLog(FeatureWorldView view, WorldgenRandom random, BlockPos pos, TreeConfig config, List<BlockPos> logs) {
        return placeLog(view, random, pos, -1, config, logs);
    }

    // fancy_trunk_placer의 대각선 가지처럼 axis를 정해 심을 때 사용(0=x, 1=y, 2=z, -1 이면 trunk_provider 가 준 그대로).
    protected final boolean placeLog(FeatureWorldView view, WorldgenRandom random, BlockPos pos, int axis, TreeConfig config, List<BlockPos> logs) {
        if (!validTreePos(view, pos, config)) return false;
        int state = config.trunkProvider().getState(random, pos.x(), pos.y(), pos.z());
        view.setBlock(pos.x(), pos.y(), pos.z(), axis < 0 ? state : config.props().withAxis(state, axis));
        logs.add(pos);
        return true;
    }

    protected final void setDirtAt(FeatureWorldView view, WorldgenRandom random, BlockPos pos, TreeConfig config, List<BlockPos> logs) {
        int below = view.getBlock(pos.x(), pos.y() - 1, pos.z());
        if (config.forceDirt() || !TreeFeature.isDirt(below, config)) {
            BlockPos dirtPos = new BlockPos(pos.x(), pos.y() - 1, pos.z());
            view.setBlock(dirtPos.x(), dirtPos.y(), dirtPos.z(), config.dirtProvider().getState(random, dirtPos.x(), dirtPos.y(), dirtPos.z()));
            logs.add(dirtPos);
        }
    }

    /** 줄기가 이 칸에 자랄 수 있는가 — 바닐라처럼 줄기 종류가 넓힐 수 있다. */
    protected boolean validTreePos(FeatureWorldView view, BlockPos pos, TreeConfig config) { return TreeFeature.validTreePos(view, pos, config); }

    public boolean isFree(FeatureWorldView view, BlockPos pos, TreeConfig config) {
        int state = view.getBlock(pos.x(), pos.y(), pos.z());
        return validTreePos(view, pos, config)
            || TreeFeature.isLog(state, config);
    }

    public final boolean isFree(FeatureWorldView view, BlockPos pos) {
        throw new UnsupportedOperationException("TreeConfig-aware isFree must be used");
    }

    public record FoliageAttachment(BlockPos pos, int radiusOffset, boolean doubleTrunk) {}
}
