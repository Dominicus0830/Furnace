// 바닐라 FallenTreeFeature 이식 — 그루터기와 옆으로 누운 통나무(1.21.5+).
package org.domi.furnace.server.world.gen.feature;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.domi.furnace.server.world.BlockAttrs;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.gen.carver.WorldgenRandom;
import org.domi.furnace.server.world.gen.feature.decorator.TreeDecorator;

/** decoratorConfig 는 장식(decorator)이 읽는 상태표만 담은 나무 설정(배치기는 없다). */
@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.levelgen.feature.FallenTreeFeature")
public record FallenTreeFeature(
        TreeIntProvider logLength,
        List<TreeDecorator> stumpDecorators,
        List<TreeDecorator> logDecorators,
        TreeConfig decoratorConfig,
        BlockRegistry registry) implements ConfiguredFeature {

    @Override
    public boolean place(FeatureWorldView view, WorldgenRandom random, int x, int y, int z) {
        BlockPos stump = placeLog(view, random, x, y, z, null);
        decorate(view, random, List.of(stump), stumpDecorators);
        TreeFeature.Direction dir = TreeFeature.getRandomDirection(random);
        int length = logLength.sample(random) - 2;
        int gap = 2 + random.nextInt(2);
        int px = x + dir.dx() * gap, pz = z + dir.dz() * gap;
        int py = groundHeight(view, px, y, pz);
        if (!fits(view, length, px, py, pz, dir)) return true;
        List<BlockPos> logs = new ArrayList<>();
        for (int i = 0; i < length; i++) logs.add(placeLog(view, random, px + dir.dx() * i, py, pz + dir.dz() * i, dir));
        decorate(view, random, logs, logDecorators);
        return true;
    }

    /** 시작 칸 높이: 한 칸 올라가서 놓을 수 있을 때까지 최대 6칸 내려간다. */
    private static int groundHeight(FeatureWorldView view, int x, int y, int z) {
        int cy = y + 1;
        for (int i = 0; i < 6; i++) {
            if (TreeFeature.validTreeState(view.getBlock(x, cy, z)) && overSolidGround(view, x, cy, z)) return cy;
            cy--;
        }
        return cy;
    }

    private static boolean overSolidGround(FeatureWorldView view, int x, int y, int z) {
        return BlockAttrs.get().isFaceSturdy(view.getBlock(x, y - 1, z), BlockAttrs.UP);
    }

    private static boolean fits(FeatureWorldView view, int length, int x, int y, int z, TreeFeature.Direction dir) {
        int hanging = 0;
        for (int i = 0; i < length; i++) {
            int cx = x + dir.dx() * i, cz = z + dir.dz() * i;
            if (!TreeFeature.validTreeState(view.getBlock(cx, y, cz))) return false;
            if (!overSolidGround(view, cx, y, cz)) {
                if (++hanging > 2) return false;
            } else {
                hanging = 0;
            }
        }
        return true;
    }

    private BlockPos placeLog(FeatureWorldView view, WorldgenRandom random, int x, int y, int z, TreeFeature.Direction sideways) {
        int state = decoratorConfig.trunkProvider().getState(random, x, y, z);
        if (sideways != null) {
            String axis = sideways.dx() != 0 ? "x" : "z";
            int turned = BlockStates.trySetValues(registry, state, Map.of("axis", axis));
            if (turned >= 0) state = turned;
        }
        view.setBlock(x, y, z, state);
        view.markAboveForPostProcessing(x, y, z);
        return new BlockPos(x, y, z);
    }

    private void decorate(FeatureWorldView view, WorldgenRandom random, List<BlockPos> logs, List<TreeDecorator> decorators) {
        if (decorators.isEmpty()) return;
        TreeDecorator.Context context = new TreeDecorator.Context(view, random, List.of(),
            TreeFeature.vanillaContextOrder(logs), List.of(), new ArrayList<>(), decoratorConfig);
        for (TreeDecorator decorator : decorators) decorator.place(context);
    }
}
