// vanilla minecraft:disk feature — radius IntProvider 샘플 + rule 기반 state provider (byte-exact)
package org.domi.furnace.server.world.gen.feature;

import java.util.List;
import org.domi.furnace.server.world.gen.carver.WorldgenRandom;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.levelgen.feature.DiskFeature")
public final class DiskFeature implements ConfiguredFeature {

    /** rule: 현재 칸에서 if_true 블록 조건(오프셋 포함)이 참이면 then, 아니면 다음 rule/fallback. */
    public record Rule(BlockPredicate condition, StateProvider then) {}

    private final StateProvider fallback;
    private final List<Rule> rules;
    private final TreeIntProvider radius;
    private final int halfHeight;
    private final BlockPredicate target;

    public DiskFeature(StateProvider fallback, List<Rule> rules, TreeIntProvider radius, int halfHeight, BlockPredicate target) {
        this.fallback = fallback;
        this.rules = List.copyOf(rules);
        this.radius = radius;
        this.halfHeight = halfHeight;
        this.target = target;
    }

    @Override
    public boolean place(FeatureWorldView view, WorldgenRandom random, int x, int y, int z) {
        boolean placed = false;
        int maxY = y + halfHeight;
        int minY = y - halfHeight - 1;
        int r = radius.sample(random);
        int radiusSquared = r * r;
        // vanilla BlockPos.betweenClosed 순서: x 바깥, z 안쪽 (y span=0)
        for (int bx = x - r; bx <= x + r; bx++) {
            for (int bz = z - r; bz <= z + r; bz++) {
                int dx = bx - x;
                int dz = bz - z;
                if (dx * dx + dz * dz > radiusSquared) continue;
                boolean previous = false;   // 1.21.3: 이어 놓인 칸 묶음의 첫 칸만 위를 후처리 표시한다
                for (int by = maxY; by > minY; by--) {
                    if (!target.test(view, bx, by, bz)) {
                        previous = false;
                        continue;
                    }
                    view.setBlock(bx, by, bz, stateFor(view, random, bx, by, bz));
                    if (!previous) view.markAboveForPostProcessing(bx, by, bz);
                    placed = true;
                    previous = true;
                }
            }
        }
        return placed;
    }

    private int stateFor(FeatureWorldView view, WorldgenRandom random, int bx, int by, int bz) {
        for (Rule rule : rules) {
            if (rule.condition().test(view, bx, by, bz)) {
                return rule.then().getState(random, bx, by, bz);
            }
        }
        return fallback.getState(random, bx, by, bz);
    }
}
