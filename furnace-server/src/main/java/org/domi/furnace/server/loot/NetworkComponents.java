// 전리품 스택 ↔ 서버 아이템 스택.
// 만들 때 아이템 코덱이 쓸 레지스트리를 설치한다.
package org.domi.furnace.server.loot;

import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.ItemContext;

public final class NetworkComponents {

    private final TagRegistries regs;

    public NetworkComponents(TagRegistries regs) {
        this.regs = regs;
        ItemContext.install(regs);
    }

    /** 전리품 스택 → 서버 아이템 스택(아이템 id·개수·태그). */
    public ItemStack toItemStack(LootStack s) {
        if (s.isEmpty()) return ItemStack.EMPTY;
        Integer id = regs.id("minecraft:item", ResourceId.parse(s.item()));
        if (id == null) return ItemStack.EMPTY;
        ItemStack out = new ItemStack(id, s.count());
        return s.tag() == null ? out : out.withTag(s.tag().copy());
    }

    /** 서버 아이템 스택 → 전리품 스택. */
    public static LootStack toLootStack(ItemStack s) {
        return s == null || s.isEmpty() ? LootStack.empty() : new LootStack(org.domi.furnace.server.item.ItemTools.itemName(s), s.count(), s.tag().copy());
    }
}
