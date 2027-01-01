package org.bukkit.block;

import org.bukkit.block.structure.Mirror;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.block.structure.UsageMode;
import org.bukkit.entity.LivingEntity;
import org.bukkit.util.BlockVector;
import org.jetbrains.annotations.NotNull;

/** Paper 1.21.1 Structure. */
public interface Structure extends TileState {

    String getStructureName();

    void setStructureName(@NotNull String name);

    String getAuthor();

    void setAuthor(@NotNull String author);

    void setAuthor(@NotNull LivingEntity livingEntity);

    @NotNull
    BlockVector getRelativePosition();

    void setRelativePosition(@NotNull BlockVector vector);

    @NotNull
    BlockVector getStructureSize();

    void setStructureSize(@NotNull BlockVector vector);

    void setMirror(@NotNull Mirror mirror);

    @NotNull
    Mirror getMirror();

    void setRotation(@NotNull StructureRotation rotation);

    @NotNull
    StructureRotation getRotation();

    void setUsageMode(@NotNull UsageMode mode);

    @NotNull
    UsageMode getUsageMode();

    void setIgnoreEntities(boolean ignoreEntities);

    boolean isIgnoreEntities();

    void setShowAir(boolean showAir);

    boolean isShowAir();

    void setBoundingBoxVisible(boolean showBoundingBox);

    boolean isBoundingBoxVisible();

    void setIntegrity(float integrity);

    float getIntegrity();

    void setSeed(long seed);

    long getSeed();

    void setMetadata(@NotNull String metadata);

    @NotNull
    String getMetadata();
}
