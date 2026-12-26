// 거래 값 하나(바닐라 1.20.1 MerchantOffer 의 baseCostA·costB 스택).
package org.domi.furnace.server.trade;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.io.nbt.NbtTags;

@VanillaPort("net.minecraft.world.item.trading.MerchantOffer")
public record ItemCost(ItemStack stack) {

    public ItemCost(String item, int count) { this(new ItemStack(ItemContext.id("minecraft:item", item), count)); }

    public String item() { return ItemTools.itemName(stack); }

    public int count() { return stack.count(); }

    /** isRequiredItem: 둘 다 비었거나, 아이템이 같고 값에 태그가 있으면 그 태그가 모두 같다. */
    public boolean test(ItemStack s) {
        if (stack.isEmpty() && s.isEmpty()) return true;
        return stack.itemId() == s.itemId() && (!stack.tag().present() || s.tag().present() && NbtTags.compareNbt(stack.tag().nbt(), s.tag().nbt(), false));
    }

    public int maxStack() { return org.domi.furnace.server.item.ItemStackCodecs.maxStackSize(stack); }
}
