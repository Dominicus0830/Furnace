package org.bukkit.craftbukkit.entity;

import org.domi.furnace.compat.paper.EntityStates;

import org.domi.furnace.api.entity.MobState;

/** SHULKER 의 감싸개(Paper CraftShulker 이름·상위). */
public class CraftShulker extends org.bukkit.craftbukkit.entity.CraftGolem implements org.bukkit.entity.Shulker, org.bukkit.craftbukkit.entity.CraftEnemy {

    public CraftShulker(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftShulker(server, entity)}. */
    public CraftShulker(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.Shulker entity) { super(server, entity); }

    private static final Class<MobState> M = MobState.class;

    private static final org.bukkit.block.BlockFace[] FACES = {org.bukkit.block.BlockFace.DOWN, org.bukkit.block.BlockFace.UP, org.bukkit.block.BlockFace.NORTH,
            org.bukkit.block.BlockFace.SOUTH, org.bukkit.block.BlockFace.WEST, org.bukkit.block.BlockFace.EAST};

    @Override public org.bukkit.DyeColor getColor() { return org.bukkit.DyeColor.getByWoolData((byte) (int) EntityStates.read(furnaceHandle(), M, MobState::shulkerColor, 16, "Shulker#getColor")); }

    @Override
    public void setColor(org.bukkit.DyeColor color) {
        int id = color == null ? 16 : color.getWoolData();
        EntityStates.write(furnaceHandle(), M, s -> s.setShulkerColor(id), "Shulker#setColor");
    }

    @Override public float getPeek() { return EntityStates.read(furnaceHandle(), M, MobState::shulkerPeek, 0, "Shulker#getPeek") / 100.0F; }

    @Override
    public void setPeek(float value) {
        com.google.common.base.Preconditions.checkArgument(value >= 0 && value <= 1, "value needs to be in between or equal to 0 and 1");
        int raw = (int) (value * 100.0F);
        EntityStates.write(furnaceHandle(), M, s -> s.setShulkerPeek(raw), "Shulker#setPeek");
    }

    @Override public org.bukkit.block.BlockFace getAttachedFace() { return FACES[EntityStates.read(furnaceHandle(), M, MobState::shulkerAttachFace, 0, "Shulker#getAttachedFace")]; }

    @Override
    public void setAttachedFace(org.bukkit.block.BlockFace face) {
        com.google.common.base.Preconditions.checkNotNull(face, "face cannot be null");
        com.google.common.base.Preconditions.checkArgument(face.isCartesian(), "%s is not a valid block face to attach a shulker to, a cartesian block face is expected", face);
        int id = java.util.Arrays.asList(FACES).indexOf(face);
        EntityStates.write(furnaceHandle(), M, s -> s.setShulkerAttachFace(id), "Shulker#setAttachedFace");
    }
}
