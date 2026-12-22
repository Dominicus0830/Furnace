package net.minecraft.world.inventory;

/** 독서대 창. 서버가 연 창의 보기와 플러그인이 만든 창 모두 칸 순서가 바닐라와 같아 칸 번호로 읽는다. */
class LecternMenu {

    public net.minecraft.world.item.ItemStack getBook() { return getSlot(0).getItem(); }
}
