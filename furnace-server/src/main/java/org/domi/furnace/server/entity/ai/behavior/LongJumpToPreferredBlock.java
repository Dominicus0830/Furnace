// 바닐라 LongJumpToPreferredBlock: 긴 점프 후보 중 선호 블록(태그) 위 칸을 확률(preferredBlockChance)로 먼저 고른다.
package org.domi.furnace.server.entity.ai.behavior;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Function;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.PathfinderMob;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.ai.behavior.LongJumpToPreferredBlock")
public class LongJumpToPreferredBlock<E extends PathfinderMob> extends LongJumpToRandomPos<E> {
    private final String preferredBlockTag;
    private final float preferredBlocksChance;
    private final List<Pos> notPrefferedJumpCandidates = new ArrayList<>();
    private boolean currentlyWantingPreferredOnes;

    public LongJumpToPreferredBlock(UniformInt time, int height, int width, float vel, Function<E, String> sound, String preferredTag, float chance, BiPredicate<E, Pos> acceptable) {
        super(time, height, width, vel, sound, acceptable);
        this.preferredBlockTag = preferredTag;
        this.preferredBlocksChance = chance;
    }

    @Override
    protected void start(ChunkLevel level, E mob, long gameTime) {
        super.start(level, mob, gameTime);
        notPrefferedJumpCandidates.clear();
        currentlyWantingPreferredOnes = mob.random().nextFloat() < preferredBlocksChance;
    }

    @Override
    protected Pos getJumpCandidate(ChunkLevel level) {
        if (!currentlyWantingPreferredOnes) return super.getJumpCandidate(level);
        while (!jumpCandidates.isEmpty()) {
            Pos j = super.getJumpCandidate(level);
            if (j != null) {
                if (B.isTag(level.getBlockState(j.below()), preferredBlockTag)) return j;
                notPrefferedJumpCandidates.add(j);
            }
        }
        return !notPrefferedJumpCandidates.isEmpty() ? notPrefferedJumpCandidates.remove(0) : null;
    }
}
