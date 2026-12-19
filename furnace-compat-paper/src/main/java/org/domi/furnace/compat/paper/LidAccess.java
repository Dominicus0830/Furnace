package org.domi.furnace.compat.paper;

import org.bukkit.block.BlockState;

/** Lidded 의 open/close/isOpen 을 서버 블록 엔티티의 열림 표시로 잇는다(Paper CraftChest 등: 놓인 상태는 진짜 블록 엔티티를 바로 건드림). */
public final class LidAccess {
    private LidAccess() {}

    public static void set(Object lidded, boolean open) {
        var st = (BlockState) lidded;
        if (!st.isPlaced()) throw new IllegalStateException("The blockState must be placed to call this method");
        world(st).setLidOpenNow(pos(st), open);
    }

    public static boolean get(Object lidded) {
        var st = (BlockState) lidded;
        if (!st.isPlaced()) return false;
        return world(st).lidOpenNow(pos(st)).orElse(false);
    }

    private static org.domi.furnace.api.world.World world(BlockState st) {
        return Compat.furnace().world(((org.bukkit.craftbukkit.CraftWorld) st.getWorld()).furnaceHandle().dimension());
    }

    private static org.domi.furnace.api.world.BlockPos pos(BlockState st) {
        return new org.domi.furnace.api.world.BlockPos(st.getX(), st.getY(), st.getZ());
    }
}
