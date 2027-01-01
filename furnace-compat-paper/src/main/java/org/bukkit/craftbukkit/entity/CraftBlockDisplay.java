package org.bukkit.craftbukkit.entity;

import com.google.common.base.Preconditions;
import org.domi.furnace.api.entity.DisplayState;
import org.domi.furnace.compat.paper.EntityStates;

/** BLOCK_DISPLAY 의 감싸개(Paper CraftBlockDisplay). */
public class CraftBlockDisplay extends org.bukkit.craftbukkit.entity.CraftDisplay implements org.bukkit.entity.BlockDisplay {

    public CraftBlockDisplay(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftBlockDisplay(server, entity)}. */
    public CraftBlockDisplay(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.Display.BlockDisplay entity) { super(server, entity); }

    @Override
    public String toString() { return "CraftBlockDisplay"; }

    @Override
    public org.bukkit.block.data.BlockData getBlock() {
        return org.domi.furnace.compat.paper.CompatBlockData.of(EntityStates.read(furnaceHandle(), S, DisplayState::blockDisplayBlock, null, "BlockDisplay#getBlock"));
    }

    @Override
    public void setBlock(org.bukkit.block.data.BlockData block) {
        Preconditions.checkArgument(block != null, "Block cannot be null");
        org.domi.furnace.api.world.BlockData d = ((org.bukkit.craftbukkit.block.data.CraftBlockData) block).furnace();
        EntityStates.write(furnaceHandle(), S, s -> s.setBlockDisplayBlock(d), "BlockDisplay#setBlock");
    }
}
