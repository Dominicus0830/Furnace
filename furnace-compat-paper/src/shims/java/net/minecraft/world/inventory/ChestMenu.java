package net.minecraft.world.inventory;

/** 상자 창. 서버가 연 창의 보기와 플러그인이 만든 창 모두 칸 순서가 바닐라와 같아 칸 번호로 읽는다. */
class ChestMenu {

    /** 바닐라: 이 창이 비추는 컨테이너(첫 칸의 것). */
    public net.minecraft.world.Container getContainer() { return getSlot(0).container; }
}
