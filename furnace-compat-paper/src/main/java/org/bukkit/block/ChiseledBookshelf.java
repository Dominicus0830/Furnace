// 생성됨: tools/compat/gen-bukkit-block-state-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.block;

/** Paper 1.21.1 ChiseledBookshelf 의 형(종류 가르기용). 메서드는 아직 없다. */
public interface ChiseledBookshelf extends io.papermc.paper.block.TileStateInventoryHolder {

    /** 앞면에서 position(0..1 블록 안 좌표)이 가리키는 책 칸(0..5), 앞면이 수평이 아니면 -1. */
    int getSlot(org.bukkit.util.Vector position);
}
