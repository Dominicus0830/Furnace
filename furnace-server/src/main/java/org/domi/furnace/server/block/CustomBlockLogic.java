// 사용자 블록 블록 엔티티(CustomContainerBlockEntity·CustomTickingBlockEntity)가 플러그인 동작에 묻는 입구. 플러그인 층이 종류(등록)마다 하나 만든다.
// 모두 그 칸을 가진 region 스레드에서 불린다.
package org.domi.furnace.server.block;

import org.domi.furnace.server.entity.ItemStack;

public interface CustomBlockLogic {

    /** 면이 없는 쪽(플레이어 창). */
    int NO_FACE = -1;

    /** 매 틱을 받는 종류인가. */
    boolean ticking();

    /** 바닐라 BlockEntityTicker.tick 자리. */
    void blockTick(BlockLevel level, Pos pos);

    /** face: 넣는 면(Dir) 또는 {@link #NO_FACE}. */
    boolean canInsert(BlockLevel level, Pos pos, int slot, ItemStack stack, int face);

    boolean canExtract(BlockLevel level, Pos pos, int slot, ItemStack stack, int face);

    /** 아이템 칸이 바뀌었다. */
    void inventoryChanged(BlockLevel level, Pos pos);

    /** 창의 minecraft:menu 이름(칸 수와 맞는 것). */
    String menuType();

    org.domi.furnace.api.text.Text title();

    /** 오른쪽 클릭으로 여는가. */
    boolean openOnUse();
}
