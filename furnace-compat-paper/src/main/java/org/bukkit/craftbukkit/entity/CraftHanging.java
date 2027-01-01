package org.bukkit.craftbukkit.entity;

import org.bukkit.block.BlockFace;
import org.domi.furnace.api.entity.ObjectState;
import org.domi.furnace.compat.paper.EntityStates;

/** Paper CraftHanging: 걸린 방향(Direction 서수)을 서버 걸이 엔티티에서 읽고 쓴다. */
public class CraftHanging extends org.bukkit.craftbukkit.entity.CraftBlockAttachedEntity implements org.bukkit.entity.Hanging {

    static final Class<ObjectState> O = ObjectState.class;
    /** Direction 서수 순서(DOWN UP NORTH SOUTH WEST EAST). */
    private static final BlockFace[] FACES = {BlockFace.DOWN, BlockFace.UP, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.WEST, BlockFace.EAST};

    public CraftHanging(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftHanging(server, entity)}. */
    public CraftHanging(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.decoration.HangingEntity entity) { super(server, entity); }

    @Override
    public BlockFace getAttachedFace() { return getFacing().getOppositeFace(); }

    @Override
    public void setFacingDirection(BlockFace face) { setFacingDirection(face, false); }

    @Override
    public boolean setFacingDirection(BlockFace face, boolean force) {
        int dir = ordinalOf(face);
        if (dir < 0) throw new IllegalArgumentException(String.format("%s is not a valid facing direction", face));
        return EntityStates.change(furnaceHandle(), O, s -> s.setHangingDirection(dir, force), false, "Hanging#setFacingDirection");
    }

    @Override
    public BlockFace getFacing() {
        return FACES[EntityStates.read(furnaceHandle(), O, ObjectState::hangingDirection, 3, "Hanging#getFacing")];
    }

    static BlockFace face(int ordinal) { return FACES[ordinal]; }

    static int ordinalOf(BlockFace face) {
        if (face == null) return -1;
        for (int i = 0; i < FACES.length; i++) if (FACES[i] == face) return i;
        return -1;
    }
}
