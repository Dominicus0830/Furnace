package org.domi.furnace.compat.paper;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.item.ItemStack;

/**
 * 플레이어 커서(열린 창에서 집어 든 아이템)를 비추는 칸. Paper getItemOnCursor 는 NMS 커서 스택의 거울이라
 * 돌려받은 스택을 고치면 커서가 바뀐다 — 같은 모양으로 읽을 때마다 지금 커서를 보고 쓰면 커서에 바로 쓴다.
 */
public final class CursorSlot implements ItemSlot {
    private final Player player;

    public CursorSlot(Player player) { this.player = player; }

    @Override
    public ItemStack get() { return player.cursorItem(); }

    @Override
    public void set(ItemStack stack) { player.setCursorItem(stack); }

    @Override
    public int amount() { return get().amount(); }

    @Override
    public void setAmount(int n) {
        ItemStack cur = get();
        player.setCursorItem(n <= 0 ? ItemStack.EMPTY : cur.withAmount(n));
    }
}
