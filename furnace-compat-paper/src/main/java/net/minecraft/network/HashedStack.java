package net.minecraft.network;

import net.minecraft.core.Holder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** 클라이언트가 창 클릭에서 알려 주는 아이템 shim(Mojang 이름, 1.21.5~): 종류·개수와 컴포넌트 해시. */
public interface HashedStack {

    HashedStack EMPTY = new HashedStack() {
        @Override
        public String toString() { return "<empty>"; }

        @Override
        public boolean matches(ItemStack stack, HashedPatchMap.HashGenerator hash) { return stack.isEmpty(); }
    };

    boolean matches(ItemStack stack, HashedPatchMap.HashGenerator hash);

    static HashedStack create(ItemStack stack, HashedPatchMap.HashGenerator hash) {
        return stack.isEmpty() ? EMPTY : new ActualItem(stack.getItemHolder(), stack.getCount(), HashedPatchMap.create(stack.getComponentsPatch(), hash));
    }

    record ActualItem(Holder<Item> item, int count, HashedPatchMap components) implements HashedStack {

        @Override
        public boolean matches(ItemStack stack, HashedPatchMap.HashGenerator hash) {
            return count == stack.getCount() && item.equals(stack.getItemHolder()) && components.matches(stack.getComponentsPatch(), hash);
        }
    }
}
