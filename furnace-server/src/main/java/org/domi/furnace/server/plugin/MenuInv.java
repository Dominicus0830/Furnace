package org.domi.furnace.server.plugin;

import org.domi.furnace.api.menu.Menu;
import org.domi.furnace.server.block.entity.HopperBlockEntity;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.world.ItemRegistry;

/** 플러그인 메뉴의 칸을 깔때기가 보는 용기로. 메뉴 칸은 어느 스레드에서나 읽고 쓸 수 있다. */
record MenuInv(Menu menu, ItemRegistry items) implements HopperBlockEntity.Inv {

    @Override public int size() { return menu.size(); }

    @Override public ItemStack get(int i) { return ApiConvert.item(menu.item(i), items); }

    @Override public void setItem(int i, ItemStack s) { menu.set(i, ApiConvert.item(s, items)); }

    @Override public void put(int i, ItemStack s) { setItem(i, s); }

    @Override
    public ItemStack removeItem(int i, int n) {
        ItemStack[] out = {ItemStack.EMPTY};
        menu.update(i, cur -> {
            ItemStack has = ApiConvert.item(cur, items);
            if (has.isEmpty()) return cur;
            int take = Math.min(n, has.count());
            out[0] = has.withCount(take);
            return ApiConvert.item(has.withCount(has.count() - take), items);
        });
        return out[0];
    }

    @Override public void setChanged() {}
}
