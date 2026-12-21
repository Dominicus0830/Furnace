package org.domi.furnace.api.menu;

/**
 * 바닐라 작업 창의 종류 — {@code Player#openBlockMenu} 로 연다. 앞의 여덟은 블록에 매인 창(force 가 아니면 그 칸의 블록이 있어야 한다).
 * 뒤의 일곱({@link #FURNACE} 부터)은 블록 없이 여는 창이다(Paper MenuType#create 의 창): 서버가 안 놓인 블록 엔티티 하나를 창에 붙여 열고,
 * 항상 force 와 같다(거리·블록을 보지 않는다). 좌표는 창이 매이는 region 을 정하는 데만 쓴다(보통 플레이어 자리).
 */
public enum BlockMenu {
    CRAFTING_TABLE, ANVIL, LOOM, GRINDSTONE, STONECUTTER, CARTOGRAPHY_TABLE, SMITHING_TABLE, ENCHANTING_TABLE,
    FURNACE, BLAST_FURNACE, SMOKER, BREWING_STAND, BEACON, LECTERN, CRAFTER
}
