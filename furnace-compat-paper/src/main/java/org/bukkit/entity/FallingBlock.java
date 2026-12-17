package org.bukkit.entity;

import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.jetbrains.annotations.NotNull;

/** Paper 1.21.1 FallingBlock. */
public interface FallingBlock extends Entity {

    @Deprecated
    @NotNull
    Material getMaterial();

    @NotNull
    BlockData getBlockData();

    void setBlockData(@NotNull BlockData blockData);

    @NotNull
    org.bukkit.block.BlockState getBlockState();

    void setBlockState(@NotNull org.bukkit.block.BlockState blockState);

    boolean getDropItem();

    void setDropItem(boolean drop);

    boolean getCancelDrop();

    void setCancelDrop(boolean cancelDrop);

    boolean canHurtEntities();

    void setHurtEntities(boolean hurtEntities);

    float getDamagePerBlock();

    void setDamagePerBlock(float damage);

    int getMaxDamage();

    void setMaxDamage(int damage);

    boolean doesAutoExpire();

    void shouldAutoExpire(boolean autoExpires);

    /**
     * 이 FallingBlock 가 만들어진 자리.
     * @deprecated {@link Entity#getOrigin()} 로 바뀌었다.
     */
    @Deprecated
    default org.bukkit.Location getSourceLoc() {
        return this.getOrigin();
    }
}
