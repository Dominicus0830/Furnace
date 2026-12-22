// 엔더 상자 창: 모양·동작은 3줄 상자 창(바닐라 ChestMenu)과 같고, 이벤트·API 가 창 종류를 minecraft:ender_chest 로 알아보도록 클래스만 따로 둔다.
package org.domi.furnace.server.menu;

public final class EnderChestMenu extends ChestMenu {

    public EnderChestMenu(int containerId, Container playerInventory, Container enderChest, int[] blockPos, MenuPlayer opener) {
        super("minecraft:generic_9x3", containerId, playerInventory, enderChest, 3, blockPos, opener);
    }
}
