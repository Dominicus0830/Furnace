// 플레이어 아이템 내구도 깎기의 플러그인 이벤트 자리(Paper ItemStack.hurtAndBreak 의 PlayerItemDamageEvent·PlayerItemBreakEvent).
package org.domi.furnace.server.entity;

import org.domi.furnace.server.plugin.ClientResync;
import org.domi.furnace.server.plugin.GameEvents;

public final class ItemDamage {

    private ItemDamage() {}

    /**
     * 내구성으로 줄인 피해량 damage(줄이기 전 original)에 대한 PlayerItemDamageEvent. 반환: 실제로 깎을 피해량(0 이하면 안 깎는다), 취소면 -1.
     * Paper 처럼 피해량이 바뀌었거나 취소됐으면 인벤토리를 다시 보낸다. 플레이어가 아닌 살아 있는 개체면 EntityDamageItemEvent, 그 밖엔 그대로.
     */
    public static int fire(GameEvents events, Object holder, ItemStack stack, int damage, int original, org.domi.furnace.api.event.entity.ItemDamageCause cause, Object other) {
        if (holder instanceof Entity e && holder instanceof LivingEntity) return events.entityDamageItem(e, stack, damage, cause, other);   // Paper EntityDamageItemEvent: 플레이어가 아닌 개체
        if (!(holder instanceof Player p)) return damage;
        int r = events.playerItemDamage(p, stack, damage, original, cause, other);
        if (r < 0 || r != damage) ClientResync.inventory(p);
        return r;
    }

    /** 다 닳아 칸의 마지막 한 개가 사라지기 직전(count == 1 일 때만, 플레이어만) PlayerItemBreakEvent. stack 은 내구가 최대에 이른 모습. */
    public static void broken(GameEvents events, Object holder, ItemStack stack) {
        if (holder instanceof Player p && stack.count() == 1) events.playerItemBreak(p, stack);
    }
}
