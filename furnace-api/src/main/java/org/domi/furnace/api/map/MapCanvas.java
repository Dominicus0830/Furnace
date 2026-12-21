// 서버에 저장되는 지도 하나(바닐라 MapItemSavedData). 칸을 칠하면 그 지도를 든 사람에게 바뀐 사각형만 간다(바닐라와 같다).
package org.domi.furnace.api.map;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.item.ItemStack;

/** 칸 읽기·쓰기는 아무 스레드. 그리기 도구는 보는 사람의 region 스레드에서 불린다. */
public interface MapCanvas {

    int id();

    int centerX();

    int centerZ();

    String dimension();

    /** 배율(0~4). */
    int scale();

    boolean locked();

    /** (x, y) 칸의 색(0~127). */
    byte pixel(int x, int y);

    /** 칸을 칠한다. 저장되고, 든 사람에게는 바뀐 사각형만 다시 간다. */
    void setPixel(int x, int y, byte color);

    /** 전부 한 색으로. */
    default void fill(byte color) {
        for (int y = 0; y < MapFrame.SIZE; y++) for (int x = 0; x < MapFrame.SIZE; x++) setPixel(x, y, color);
    }

    /**
     * 사람마다 다른 그림(Bukkit MapRenderer 와 같은 자리, 보낼 때마다 불린다). null 이면 서버 그림(칠한 칸)으로 돌아간다.
     * 그리기 도구는 저장되지 않는다 — 서버가 다시 켜지면 다시 건다.
     */
    void setRenderer(PlayerMapRenderer renderer);

    /** 이 지도를 보여 주는 지도 아이템(minecraft:filled_map + map_id). */
    default ItemStack item() { return ItemStack.of("minecraft:filled_map").withComponent("minecraft:map_id", Integer.toString(id())); }

    /** 이 사람에게만 그림 한 장을 지금 통째로 보낸다(서버 지도는 그대로). 연결이 없으면 아무것도 하지 않는다. */
    void send(Player viewer, MapFrame frame);

    @FunctionalInterface
    interface PlayerMapRenderer {
        MapFrame render(Player viewer);
    }
}
