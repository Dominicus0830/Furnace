package io.papermc.paper.inventory.recipe;

import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;

/** Paper ItemOrExact(1.21.3): 제작 책 채우기가 세는 단위 — 아이템 종류이거나, 컴포넌트까지 정해진 스택. */
public sealed interface ItemOrExact permits ItemOrExact.Item, ItemOrExact.Exact {

    int getMaxStackSize();

    boolean matches(ItemStack stack);

    /** 아이템 종류 — 컴포넌트를 고치지 않은 스택만 맞는다. */
    record Item(Holder<net.minecraft.world.item.Item> item) implements ItemOrExact {

        public Item(ItemStack stack) { this(stack.getItemHolder()); }

        @Override
        public int getMaxStackSize() { return item.value().getDefaultMaxStackSize(); }

        @Override
        public boolean matches(ItemStack stack) { return stack.is(item) && stack.getComponentsPatch().isEmpty(); }

        @Override
        public boolean equals(Object o) { return o instanceof Item other && item.equals(other.item()); }

        @Override
        public int hashCode() { return item.hashCode(); }
    }

    /** 컴포넌트까지 정해진 스택(개수는 보지 않는다). */
    record Exact(ItemStack stack) implements ItemOrExact {

        @Override
        public int getMaxStackSize() { return stack.getMaxStackSize(); }

        @Override
        public boolean matches(ItemStack other) { return ItemStack.isSameItemSameComponents(stack, other); }

        @Override
        public boolean equals(Object o) { return o instanceof Exact other && ItemStack.isSameItemSameComponents(stack, other.stack); }

        @Override
        public int hashCode() { return ItemStack.hashItemAndComponents(stack); }
    }
}
