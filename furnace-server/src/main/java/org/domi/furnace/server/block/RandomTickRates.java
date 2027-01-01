// furnace.yml growth·block-changes: 무작위 틱을 블록 종류마다 몇 번 돌릴지. 식물의 성장과 그 밖의 변화(풀 번짐·구리 녹슮·얼음 녹음…)로 나눈다.
package org.domi.furnace.server.block;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.block.types.BambooSaplingBlock;
import org.domi.furnace.server.block.types.BambooStalkBlock;
import org.domi.furnace.server.block.types.CactusBlock;
import org.domi.furnace.server.block.types.ChorusFlowerBlock;
import org.domi.furnace.server.block.types.CocoaBlock;
import org.domi.furnace.server.block.types.CropBlock;
import org.domi.furnace.server.block.types.GrowingPlantBlock;
import org.domi.furnace.server.block.types.MushroomBlock;
import org.domi.furnace.server.block.types.NetherWartBlock;
import org.domi.furnace.server.block.types.PitcherCropBlock;
import org.domi.furnace.server.block.types.SaplingBlock;
import org.domi.furnace.server.block.types.StemBlock;
import org.domi.furnace.server.block.types.SugarCaneBlock;
import org.domi.furnace.server.block.types.SweetBerryBushBlock;
import org.domi.furnace.server.block.types.VineBlock;
import org.domi.furnace.server.config.game.GameKeys;
import org.domi.furnace.server.config.game.GameValues;

public final class RandomTickRates {

    private RandomTickRates() {}

    /** 블록 번호 → 그 블록이 드는 표의 순번. 식물이면 PLANT, 그 밖에 무작위 틱을 받는 블록이면 CHANGE, 둘 다 아니면 -1. */
    private static final int[] INDEX = new int[B.BLOCKS.blockCount()];
    private static final boolean[] PLANT = new boolean[INDEX.length];
    private static final List<String> PLANTS = new ArrayList<>(), CHANGES = new ArrayList<>();

    static {
        for (int block = 0; block < INDEX.length; block++) {
            INDEX[block] = -1;
            BlockBehavior b = BlockBehaviors.ofBlock(block);
            boolean ticks = false;
            for (int s = B.BLOCKS.firstState(block), end = s + B.BLOCKS.stateCountOf(block); s < end && !ticks; s++) {
                ticks = b.isRandomlyTicking(s) || Fluids.isLava(b.getFluidState(s));
            }
            if (!ticks) continue;
            PLANT[block] = isPlant(b);
            List<String> names = PLANT[block] ? PLANTS : CHANGES;
            INDEX[block] = names.size();
            names.add(B.BLOCKS.name(block));
        }
    }

    private static boolean isPlant(BlockBehavior b) {
        return b instanceof CropBlock || b instanceof StemBlock || b instanceof PitcherCropBlock || b instanceof CocoaBlock || b instanceof NetherWartBlock
                || b instanceof SweetBerryBushBlock || b instanceof BambooSaplingBlock || b instanceof BambooStalkBlock || b instanceof SaplingBlock
                || b instanceof SugarCaneBlock || b instanceof CactusBlock || b instanceof ChorusFlowerBlock || b instanceof GrowingPlantBlock
                || b instanceof MushroomBlock || b instanceof VineBlock;
    }

    /** 자라는 블록 이름(growth.by-block 의 순서). */
    public static List<String> plants() { return PLANTS; }

    /** 자라는 것 말고 무작위 틱으로 바뀌는 블록 이름(block-changes.by-block 의 순서). */
    public static List<String> changes() { return CHANGES; }

    /** 바닐라와 다른 비율을 하나라도 정했는가. 아니면 늘 하던 길(난수를 더 쓰지 않는다). */
    static boolean scaled(GameValues g) {
        return g.typed(GameKeys.GROWTH_SPEED) || g.typed(GameKeys.CHANGE_SPEED) || g.d(GameKeys.GROWTH_SPEED) != 100.0 || g.d(GameKeys.CHANGE_SPEED) != 100.0;
    }

    /** 이번에 뽑힌 칸의 무작위 틱을 몇 번 돌릴지: 100% 마다 한 번, 나머지는 확률로 한 번 더. */
    static int runs(GameValues g, int state, RandomSource random) {
        int block = B.block(state), i = INDEX[block];
        if (i < 0) return 1;
        double times = g.d(PLANT[block] ? GameKeys.GROWTH_SPEED : GameKeys.CHANGE_SPEED, i) / 100.0;
        int whole = (int) times;
        double rest = times - whole;
        return rest > 0 && random.nextDouble() < rest ? whole + 1 : whole;
    }
}
