package org.domi.furnace.server.world.gen.feature;

import java.util.List;
import java.util.Set;
import org.domi.furnace.server.world.gen.carver.WorldgenRandom;
import org.domi.furnace.server.world.gen.feature.decorator.TreeDecorator;
import org.domi.furnace.server.world.gen.feature.foliage.FoliagePlacer;
import org.domi.furnace.server.world.gen.feature.root.MangroveRootPlacer;
import org.domi.furnace.server.world.gen.feature.size.FeatureSize;
import org.domi.furnace.server.world.gen.feature.trunk.TrunkPlacer;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.levelgen.feature.configurations.TreeConfiguration")
public record TreeConfig(
    StateProvider trunkProvider,
    StateProvider dirtProvider,
    StateProvider foliageProvider,
    StateProps props,
    TrunkPlacer trunkPlacer,
    FoliagePlacer foliagePlacer,
    MangroveRootPlacer rootPlacer, // mangrove 계열 전용 — 없으면 null
    FeatureSize minimumSize,
    List<TreeDecorator> decorators,
    boolean ignoreVines,
    boolean forceDirt,
    Set<Integer> dirtStates,
    Set<Integer> dirtReplaceExemptStates,
    Set<Integer> replaceableStates,
    Set<Integer> logStates,
    int[] cocoaStates,
    int[] vineStates,
    int beeNestStateId
) {
    /** 바닐라 tryPlaceLeaf: foliageProvider.getState(random, pos) 뒤 WATERLOGGED 속성이 있으면 그 칸이 물인지로 바꾼다. */
    public int leafState(WorldgenRandom random, int replacedStateId, int x, int y, int z) {
        return props.withWaterlogged(foliageProvider.getState(random, x, y, z), TreeFeature.isWater(replacedStateId));
    }

    public int cocoaStateId(TreeFeature.Direction facing, int age) {
        return cocoaStates[age * 4 + facing.horizontalIndex()];
    }

    public int vineStateId(TreeFeature.Direction facing) {
        return vineStates[facing.horizontalIndex()];
    }
}
