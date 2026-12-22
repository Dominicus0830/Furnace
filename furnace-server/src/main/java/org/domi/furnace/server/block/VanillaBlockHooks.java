// 플러그인 바닐라 블록 걸개(공개 API BlockHooks)의 서버 입구. 등록이 없으면 null 이라 자리마다 volatile 읽기 하나로 끝난다.
package org.domi.furnace.server.block;

import org.domi.furnace.server.entity.ItemStack;

public final class VanillaBlockHooks {

    /** 모두 그 칸을 가진 region 스레드에서 불린다. boolean 은 "바닐라를 하지 않는다". */
    public interface Handler {
        /** 이 상태의 블록에 걸개가 있는가(싸게). */
        boolean has(int state);

        boolean randomTick(BlockLevel level, Pos pos, int state);

        boolean scheduledTick(BlockLevel level, Pos pos, int state);

        boolean neighborChanged(BlockLevel level, Pos pos, int state, Pos from);

        /** null 이면 바닐라가 이어간다. */
        InteractionResult use(BlockLevel level, Pos pos, int state, BlockActor player, int hand, ItemStack stack, Hit hit);

        boolean stepOn(BlockLevel level, Pos pos, int state, org.domi.furnace.server.entity.Entity entity);

        boolean playerStepOn(BlockLevel level, Pos pos, int state, org.domi.furnace.server.entity.Player player);
    }

    private static volatile Handler handler;

    private VanillaBlockHooks() {}

    public static void install(Handler h) { handler = h; }

    /** 지금 끼운 것이 h 일 때만 뺀다. */
    public static void uninstall(Handler h) { if (handler == h) handler = null; }

    /** state 에 걸개가 있으면 처리기, 없으면 null. */
    public static Handler of(int state) {
        Handler h = handler;
        return h != null && h.has(state) ? h : null;
    }

    /** {@link #of} 와 같되, 그 칸의 동작 b 가 사용자 블록(CustomBlocks)이면 null. */
    public static Handler of(BlockBehavior b, int state) {
        Handler h = of(state);
        return h == null || b instanceof CustomBlockHooks.Bound ? null : h;
    }
}
