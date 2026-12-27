// 플러그인이 만든 보관함을 상자가 아닌 창 모양(화로·제작대·모루 등)으로 보여 주는 메뉴. 칸은 평범한 보관 칸이고 조합·제련은 하지 않는다
// (Paper 의 CraftContainer 처럼 모양만 빌린다).
package org.domi.furnace.server.menu;

public final class ShapedMenu extends ContainerBackedMenu {

    private final int top;

    @Override protected int topSlots() { return top; }

    public ShapedMenu(String menuType, int containerId, Container playerInventory, Container container, MenuPlayer opener) {
        super(menuType, containerId, container, null);
        container.startOpen(opener);
        boolean player = menuType.equals("minecraft:generic_9x4");   // 41칸 보관함 가운데 36칸만 보인다
        top = player ? 36 : container.size();
        for (int i = 0; i < top; i++) addSlot(new Slot(container, i));
        if (!menuType.equals("minecraft:lectern")) addPlayerSlots(playerInventory);
    }
}
