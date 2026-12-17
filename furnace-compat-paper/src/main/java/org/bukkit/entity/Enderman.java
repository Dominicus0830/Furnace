package org.bukkit.entity;

/** Paper 1.21.1 Enderman — 든 블록·비명·쳐다봄·순간이동. 옛 MaterialData 멤버는 MaterialData 형이 아직 없어 없다. */
public interface Enderman extends Monster {

    boolean teleportRandomly();

    org.bukkit.block.data.BlockData getCarriedBlock();

    void setCarriedBlock(org.bukkit.block.data.BlockData blockData);

    boolean teleport();

    boolean teleportTowards(Entity entity);

    boolean isScreaming();

    void setScreaming(boolean screaming);

    boolean hasBeenStaredAt();

    void setHasBeenStaredAt(boolean hasBeenStaredAt);

    @Deprecated
    @org.jetbrains.annotations.NotNull
    org.bukkit.material.MaterialData getCarriedMaterial();

    @Deprecated
    void setCarriedMaterial(@org.jetbrains.annotations.NotNull org.bukkit.material.MaterialData data);
}
