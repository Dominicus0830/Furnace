package org.bukkit.craftbukkit.entity;

import org.bukkit.block.BlockFace;

/** LEASH_KNOT 의 감싸개(Paper CraftLeash 이름·상위). Hanging 멤버는 걸이 상태를 따른다(서버에 매듭 엔티티가 생기면 그대로 이어진다). */
public class CraftLeash extends org.bukkit.craftbukkit.entity.CraftBlockAttachedEntity implements org.bukkit.entity.LeashHitch {

    public CraftLeash(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftLeash(server, entity)}. */
    public CraftLeash(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.decoration.LeashFenceKnotEntity entity) { super(server, entity); }

    @Override
    public BlockFace getAttachedFace() { return getFacing().getOppositeFace(); }

    @Override
    public void setFacingDirection(BlockFace face) { setFacingDirection(face, false); }

    @Override
    public boolean setFacingDirection(BlockFace face, boolean force) {
        int dir = CraftHanging.ordinalOf(face);
        if (dir < 0) throw new IllegalArgumentException(String.format("%s is not a valid facing direction", face));
        return org.domi.furnace.compat.paper.EntityStates.change(furnaceHandle(), CraftHanging.O, s -> s.setHangingDirection(dir, force), false, "Hanging#setFacingDirection");
    }

    @Override
    public BlockFace getFacing() {
        return CraftHanging.face(org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), CraftHanging.O, org.domi.furnace.api.entity.ObjectState::hangingDirection, 3, "Hanging#getFacing"));
    }
}
