// 플러그인 아이템 동작(공개 API ItemBehaviors)의 서버 입구. 플러그인 층이 처리기를 끼우고, 걸린 동작이 없으면 null 이라 입구마다 volatile 읽기 하나로 끝난다.
// 바닐라 아이템은 처리기가 없으면 이 길을 타지 않는다.
package org.domi.furnace.server.block;

import org.domi.furnace.server.entity.ItemStack;

public final class ItemBehaviorHooks {

    /** 모두 그 플레이어를 가진 region 스레드에서 불린다. */
    public interface Handler {
        /** 이 스택에 걸린 동작이 있는가(싸게). */
        boolean handles(ItemStack stack);

        /** 오른쪽 클릭: hit 이 null 이면 허공(Item.use), 아니면 블록(Item.useOn). 손을 바꿨으면 actor 에 써 둔다. 플레이어가 아니거나 동작이 없으면 PASS. */
        InteractionResult use(BlockLevel level, BlockActor actor, int hand, ItemStack stack, Hit hit);

        /** 근접 공격으로 생물(target)을 맞힌 뒤(Item.hurtEnemy 자리). */
        void hurtEnemy(org.domi.furnace.server.entity.Player attacker, org.domi.furnace.server.entity.Targetable target, ItemStack weapon);

        /** 블록을 캔 뒤(Item.mineBlock 자리, 크리에이티브 제외). state 는 부수기 전 상태. */
        void mineBlock(BlockLevel level, BlockActor actor, Pos pos, int state, ItemStack tool);

        /** 플레이어 틱의 Inventory.tick 자리: 인벤토리 칸마다 걸린 동작의 inventoryTick. */
        void inventoryTick(org.domi.furnace.server.entity.Player p);
    }

    private static volatile Handler handler;

    private ItemBehaviorHooks() {}

    /** 걸린 동작이 없으면 null. */
    public static Handler get() { return handler; }

    public static void install(Handler h) { handler = h; }

    /** 지금 끼운 것이 h 일 때만 뺀다(다른 서버 인스턴스가 끼운 것은 그대로). */
    public static void uninstall(Handler h) { if (handler == h) handler = null; }
}
