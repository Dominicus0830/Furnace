// 엔더 상자 창: 모양·동작은 3줄 상자 창(바닐라 ChestMenu)과 같고, 이벤트·API 가 창 종류를 minecraft:ender_chest 로 알아보도록 클래스만 따로 둔다.
package org.domi.furnace.server.menu;

public final class EnderChestMenu extends ChestMenu {

    public EnderChestMenu(int containerId, Container playerInventory, Container enderChest, int[] blockPos, MenuPlayer opener) {
        super("minecraft:generic_9x3", containerId, playerInventory, enderChest, 3, blockPos, opener);
    }

    /** 이 엔더 상자의 다른 쓰기와 겹치지 않게 돌린다. */
    @Override
    public boolean runClick(Runnable body) {
        if (container() instanceof org.domi.furnace.server.world.EnderChestContainer c) return c.click(body);
        body.run();
        return true;
    }
}
