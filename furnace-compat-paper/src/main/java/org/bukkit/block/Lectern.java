package org.bukkit.block;

/** Paper 1.21.1 Lectern 의 형(종류 가르기용). */
public interface Lectern extends io.papermc.paper.block.TileStateInventoryHolder {

    /** 펼친 쪽(0부터). */
    int getPage();

    void setPage(int page);
}
