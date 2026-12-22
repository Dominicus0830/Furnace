// 아이템 칸을 가진 사용자 블록의 창: 모양은 바닐라 상자·발사기·깔때기 창 그대로, 칸마다 넣고 빼도 되는지만 플러그인 동작에 묻는다.
package org.domi.furnace.server.menu;

import org.domi.furnace.server.block.CustomBlockLogic;
import org.domi.furnace.server.block.entity.CustomContainerBlockEntity;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.world.MenuBlockContext;

public final class CustomBlockMenu extends ContainerBackedMenu {

    public CustomBlockMenu(int containerId, Container playerInventory, Container container, int[] blockPos, MenuPlayer opener, CustomContainerBlockEntity be) {
        super(be.logic().menuType(), containerId, container, blockPos);
        container.startOpen(opener);
        for (int i = 0; i < container.size(); i++) addSlot(new RuledSlot(container, i, be));
        addPlayerSlots(playerInventory);
    }

    /**
     * shift-클릭. 바닐라 moveItemStackTo 는 이미 같은 아이템이 든 칸에 합칠 때 mayPlace 를 묻지 않아 "빼기만 되는 칸"에도 들어간다 —
     * 여기서는 넣어도 되는 칸에만, 바닐라와 같은 차례(합치기 먼저, 다음 첫 빈 칸)로 넣는다.
     */
    @Override
    public ItemStack quickMoveStack(MenuPlayer player, int index) {
        int n = container.size();
        if (index < n) return super.quickMoveStack(player, index);
        Slot slot = slots.get(index);
        if (slot == null || !slot.hasItem()) return ItemStack.EMPTY;
        ItemStack all = slot.getItem(), rest = all;
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < n && !rest.isEmpty(); i++) {
                Slot to = slots.get(i);
                if (to.hasItem() != (pass == 0) || !to.mayPlace(rest)) continue;
                int before = rest.count();
                rest = moveItemStackTo(rest, i, i + 1, false).remaining();
                if (pass == 1 && rest.count() != before) break;   // 바닐라처럼 빈 칸은 한 번에 하나
            }
        }
        if (rest.count() == all.count()) return ItemStack.EMPTY;
        if (rest.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setCountInPlace(rest);
        return all;
    }

    /** 플러그인 규칙은 그 블록의 region 스레드(메뉴 문맥)에서만 묻는다 — 문맥 밖이면 막는다. */
    private static final class RuledSlot extends Slot {
        private final CustomContainerBlockEntity be;

        RuledSlot(Container container, int slot, CustomContainerBlockEntity be) {
            super(container, slot);
            this.be = be;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            var region = MenuBlockContext.current();
            return region != null && be.logic().canInsert(region.level(), be.pos(), containerIndex(), stack, CustomBlockLogic.NO_FACE);
        }

        @Override
        public boolean mayPickup(MenuPlayer player) {
            var region = MenuBlockContext.current();
            ItemStack s = getItem();
            return region != null && (s.isEmpty() || be.logic().canExtract(region.level(), be.pos(), containerIndex(), s, CustomBlockLogic.NO_FACE));
        }
    }
}
