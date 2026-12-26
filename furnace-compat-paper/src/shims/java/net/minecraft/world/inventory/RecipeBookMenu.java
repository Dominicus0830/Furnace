package net.minecraft.world.inventory;

/**
 * 레시피 책이 붙은 창의 상위(Mojang 이름 shim). 추상 메서드는 명세(containers.spec)가 바닐라와 같이 선언한다. 창 상태는 {@link AbstractContainerMenu} 가 든다.
 */
class RecipeBookMenu {

    public RecipeBookMenu(MenuType<?> menuType, int containerId) {
        super(menuType, containerId);
    }

    /**
     * 바닐라에서는 추상이다. 서버가 연 제작대·화로 창을 바닐라 창 클래스의 객체로 만들 때 생성기는 형식 변수가 든 추상 메서드의 던지는 몸통을 못 만들므로
     * 여기서 던지는 몸통을 둔다(InventoryMenu 가 다시 정의한다) — 레시피 판정은 서버 창이 쥔다.
     */
    public boolean recipeMatches(net.minecraft.world.item.crafting.Recipe<? super C> recipe) {
        throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("RecipeBookMenu#recipeMatches", "recipe matching is handled by the server's own window");
    }
}
