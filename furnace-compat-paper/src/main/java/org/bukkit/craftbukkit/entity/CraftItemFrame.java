package org.bukkit.craftbukkit.entity;

import org.bukkit.Rotation;
import org.domi.furnace.api.entity.ObjectState;
import org.domi.furnace.compat.paper.EntityStates;

/** ITEM_FRAME 의 감싸개(Paper CraftItemFrame). */
public class CraftItemFrame extends org.bukkit.craftbukkit.entity.CraftHanging implements org.bukkit.entity.ItemFrame {

    private static final Rotation[] ROTATIONS = {Rotation.NONE, Rotation.CLOCKWISE_45, Rotation.CLOCKWISE, Rotation.CLOCKWISE_135,
            Rotation.FLIPPED, Rotation.FLIPPED_45, Rotation.COUNTER_CLOCKWISE, Rotation.COUNTER_CLOCKWISE_45};

    public CraftItemFrame(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftItemFrame(server, entity)}. */
    public CraftItemFrame(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.decoration.ItemFrame entity) { super(server, entity); }

    @Override
    public void setItem(org.bukkit.inventory.ItemStack item) { setItem(item, true); }

    @Override
    public void setItem(org.bukkit.inventory.ItemStack item, boolean playSound) {
        org.domi.furnace.api.item.ItemStack f = item == null ? org.domi.furnace.api.item.ItemStack.EMPTY : org.domi.furnace.compat.paper.CompatItems.toFurnace(item);
        EntityStates.write(furnaceHandle(), O, s -> s.setFrameItem(f, playSound), "ItemFrame#setItem");
    }

    @Override
    public org.bukkit.inventory.ItemStack getItem() {
        var now = EntityStates.read(furnaceHandle(), O, ObjectState::frameItem, org.domi.furnace.api.item.ItemStack.EMPTY, "ItemFrame#getItem");
        return org.bukkit.craftbukkit.inventory.CraftItemStack.asBukkitCopy(net.minecraft.world.item.ItemStack.fromFurnace(now, now.amount()));
    }

    @Override
    public float getItemDropChance() { return EntityStates.read(furnaceHandle(), O, ObjectState::frameDropChance, 1.0F, "ItemFrame#getItemDropChance"); }

    @Override
    public void setItemDropChance(float chance) {
        com.google.common.base.Preconditions.checkArgument(0.0 <= chance && chance <= 1.0, "Chance (%s) outside range [0, 1]", chance);
        EntityStates.write(furnaceHandle(), O, s -> s.setFrameDropChance(chance), "ItemFrame#setItemDropChance");
    }

    @Override
    public Rotation getRotation() {
        int r = EntityStates.read(furnaceHandle(), O, ObjectState::frameRotation, 0, "ItemFrame#getRotation");
        if (r < 0 || r >= ROTATIONS.length) throw new AssertionError("Unknown rotation " + r + " for " + this);
        return ROTATIONS[r];
    }

    @Override
    public void setRotation(Rotation rotation) {
        com.google.common.base.Preconditions.checkArgument(rotation != null, "Rotation cannot be null");
        int r = rotation.ordinal();
        EntityStates.write(furnaceHandle(), O, s -> s.setFrameRotation(r), "ItemFrame#setRotation");
    }

    @Override
    public boolean isVisible() { return !EntityStates.read(furnaceHandle(), org.domi.furnace.api.entity.EntityState.class, org.domi.furnace.api.entity.EntityState::isInvisible, false, "ItemFrame#isVisible"); }

    @Override
    public void setVisible(boolean visible) { EntityStates.write(furnaceHandle(), org.domi.furnace.api.entity.EntityState.class, s -> s.setInvisible(!visible), "ItemFrame#setVisible"); }

    @Override
    public boolean isFixed() { return EntityStates.read(furnaceHandle(), O, ObjectState::frameFixed, false, "ItemFrame#isFixed"); }

    @Override
    public void setFixed(boolean fixed) { EntityStates.write(furnaceHandle(), O, s -> s.setFrameFixed(fixed), "ItemFrame#setFixed"); }

    @Override
    public String toString() { return "CraftItemFrame{item=" + getItem() + ", rotation=" + getRotation() + "}"; }
}
