package org.bukkit.entity;

import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.material.MaterialData;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Paper 1.21.3 Minecart. */
public interface Minecart extends Vehicle, io.papermc.paper.entity.Frictional {

    public void setDamage(double damage);

    public double getDamage();

    public double getMaxSpeed();

    public void setMaxSpeed(double speed);

    public boolean isSlowWhenEmpty();

    public void setSlowWhenEmpty(boolean slow);

    @NotNull
    public Vector getFlyingVelocityMod();

    public void setFlyingVelocityMod(@NotNull Vector flying);

    @NotNull
    public Vector getDerailedVelocityMod();

    public void setDerailedVelocityMod(@NotNull Vector derailed);

    @Deprecated(forRemoval = true, since = "1.13")
    public void setDisplayBlock(@Nullable MaterialData material);

    @NotNull
    @Deprecated(forRemoval = true, since = "1.13")
    public MaterialData getDisplayBlock();

    public void setDisplayBlockData(@Nullable BlockData blockData);

    @NotNull
    public BlockData getDisplayBlockData();

    public void setDisplayBlockOffset(int offset);

    public int getDisplayBlockOffset();

    @NotNull
    public Material getMinecartMaterial();
}
