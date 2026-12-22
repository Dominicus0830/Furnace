// 플러그인 마법부여 효과(공개 API EnchantmentBehaviors)의 서버 입구. ItemBehaviorHooks 와 같은 자리에서 불리고, 걸린 효과가 없으면 null.
package org.domi.furnace.server.block;

import org.domi.furnace.server.entity.ItemStack;

public final class EnchantmentHooks {

    /** 모두 그 플레이어를 가진 region 스레드에서 불린다. */
    public interface Handler {
        /** 근접 공격으로 생물(target)을 맞힌 뒤. */
        void attack(org.domi.furnace.server.entity.Player attacker, org.domi.furnace.server.entity.Targetable target, ItemStack weapon);

        /** 블록을 캔 뒤(크리에이티브 제외). state 는 부수기 전 상태. */
        void mine(BlockLevel level, BlockActor actor, Pos pos, int state, ItemStack tool);

        /** 플레이어 틱: 손·방어구 칸의 마법부여마다. */
        void tick(org.domi.furnace.server.entity.Player p);
    }

    private static volatile Handler handler;

    private EnchantmentHooks() {}

    public static Handler get() { return handler; }

    public static void install(Handler h) { handler = h; }

    /** 지금 끼운 것이 h 일 때만 뺀다. */
    public static void uninstall(Handler h) { if (handler == h) handler = null; }
}
