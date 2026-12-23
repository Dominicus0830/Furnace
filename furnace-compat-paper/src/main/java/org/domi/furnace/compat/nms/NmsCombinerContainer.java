package org.domi.furnace.compat.nms;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.AbstractContainerMenu;

/** Paper ItemCombinerMenu.createContainer 의 입력 칸 컨테이너: 바뀌면 그 창의 {@code slotsChanged}. */
public final class NmsCombinerContainer extends SimpleContainer {

    private final AbstractContainerMenu menu;

    public NmsCombinerContainer(AbstractContainerMenu menu, int size) {
        super(size);
        this.menu = menu;
    }

    @Override
    public void setChanged() {
        super.setChanged();
        menu.slotsChanged(this);
    }
}
