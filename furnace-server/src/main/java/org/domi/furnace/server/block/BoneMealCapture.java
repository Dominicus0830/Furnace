// 뼛가루 동작을 BlockCapture 로 감싸 StructureGrowEvent·BlockFertilizeEvent 를 부르고 결과를 적용한다(설계: docs/feature-parity/context-notes/2026-12-19-block-change-capture.md).
// 구독자가 없으면 감싸지 않고 바로 돌린다(바닐라 그대로).
package org.domi.furnace.server.block;

import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import org.domi.furnace.server.entity.Player;

public final class BoneMealCapture {

    private BoneMealCapture() {}

    /**
     * action 을 기록 상자 안에서 돌린다. 끝나고 consumed 이고 기록이 있으면 이벤트를 부르고, 취소가 아니면 처리기가 고친 목록을 적용한다.
     * 뼛가루는 취소돼도 이미 줄어 있다(Paper 와 같음). 이미 기록 중이면(중첩) 그대로 돌린다.
     */
    public static <T> T run(BlockLevel level, Pos clicked, Player who, boolean byPlayer, Supplier<T> action, Predicate<T> consumed) {
        return run(level, clicked, who, byPlayer, action, consumed, () -> { });
    }

    /** 위와 같고, 이벤트가 취소되면 cancelled 를 부른다. */
    static <T> T run(BlockLevel level, Pos clicked, Player who, boolean byPlayer, Supplier<T> action, Predicate<T> consumed, Runnable cancelled) {
        if (level.blockCapture() != null || !level.gameEvents().wantsBonemealGrow()) return action.get();
        var cap = new BlockCapture();
        if (!level.captureInto(cap)) return action.get();
        T result;
        try {
            result = action.get();
        } finally {
            level.captureInto(null);
        }
        if (cap.isEmpty()) return result;
        List<long[]> chosen = consumed.test(result)
                ? level.gameEvents().bonemealGrow(level.dimension(), clicked, cap.treeType, byPlayer, who, cap.snapshot())
                : cap.snapshot();
        if (chosen != null) cap.apply(level, chosen);
        else cancelled.run();
        return result;
    }
}
