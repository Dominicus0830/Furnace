package org.bukkit.craftbukkit.block;

import org.domi.furnace.compat.paper.Compat;

/** Lidded 의 open/close/isOpen 을 서버 블록 엔티티의 열림 표시로 잇는다(Paper CraftChest 등: 놓인 상태는 진짜 블록 엔티티를 바로 건드림). */
public final class LidAccess {
    private LidAccess() {}

    public static void set(Object lidded, boolean open) {
        var st = (CraftBlockState) lidded;
        if (!st.isPlaced()) throw new IllegalStateException("The blockState must be placed to call this method");
        Compat.furnace().world(st.dimension()).setLidOpenNow(st.position(), open);
    }

    public static boolean get(Object lidded) {
        var st = (CraftBlockState) lidded;
        if (!st.isPlaced()) return false;
        return Compat.furnace().world(st.dimension()).lidOpenNow(st.position()).orElse(false);
    }
}
