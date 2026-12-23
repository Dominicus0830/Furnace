// 깔때기(블록, 광산 수레)가 옮길 상대 용기를 찾은 뒤 그 region 스레드에서 불린다(Paper HopperInventorySearchEvent).
// useMenu 로 플러그인의 메뉴 칸을 용기로 쓰게 하거나 useNone 으로 용기가 없는 것처럼 만들 수 있다.
package org.domi.furnace.api.event.inventory;

import java.util.Objects;
import org.domi.furnace.api.event.Event;
import org.domi.furnace.api.inventory.InventorySnapshot;
import org.domi.furnace.api.menu.Menu;
import org.domi.furnace.api.world.BlockPos;

public final class HopperInventorySearchEvent extends Event {

    public enum ContainerType { SOURCE, DESTINATION }

    private final String world;
    private final BlockPos hopper;
    private final BlockPos search;
    private final ContainerType containerType;
    private final InventorySnapshot found;
    private Menu menu;
    private boolean none;

    public HopperInventorySearchEvent(String world, BlockPos hopper, BlockPos search, ContainerType containerType, InventorySnapshot found) {
        this.world = world;
        this.hopper = hopper;
        this.search = search;
        this.containerType = containerType;
        this.found = found;
    }

    public String world() { return world; }

    public BlockPos hopper() { return hopper; }

    public BlockPos searchPos() { return search; }

    public ContainerType containerType() { return containerType; }

    /** 서버가 찾은 용기의 지금 내용, 없으면 null. */
    public InventorySnapshot found() { return found; }

    /** 대신 쓸 메뉴(없으면 null). */
    public Menu menu() { return menu; }

    public boolean isNone() { return none; }

    public void useMenu(Menu menu) {
        this.menu = Objects.requireNonNull(menu, "menu");
        this.none = false;
    }

    public void useNone() {
        this.menu = null;
        this.none = true;
    }
}
