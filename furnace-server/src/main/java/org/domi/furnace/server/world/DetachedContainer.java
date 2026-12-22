// 블록 없이 연 창(Paper MenuType#create 의 화로·양조대·제작기)의 용기: 월드에 안 놓인 블록 엔티티의 칸을 그대로 쓰되 region·월드를 건드리지 않는다
// (저장 표시·여는 수·거리 검사 없음 — Paper 의 이런 창이 SimpleContainer 로 하는 것과 같다).
package org.domi.furnace.server.world;

import org.domi.furnace.server.block.entity.ContainerBlockEntity;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.menu.MenuPlayer;

public final class DetachedContainer extends BlockEntityContainer {

    public DetachedContainer(ContainerBlockEntity be) { super(be, null); }

    @Override public void set(int index, ItemStack stack) { be.items[index] = stack == null ? ItemStack.EMPTY : stack; }

    @Override public void setChanged() { }

    @Override public void startOpen(MenuPlayer player) { }

    @Override public void stopOpen(MenuPlayer player) { }

    @Override public boolean stillValid(MenuPlayer player) { return true; }
}
