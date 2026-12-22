package org.bukkit.inventory.meta;

import org.bukkit.entity.Axolotl;

/** 아홀로틀 양동이의 색 변종. */
public interface AxolotlBucketMeta extends ItemMeta {

    Axolotl.Variant getVariant();

    void setVariant(Axolotl.Variant variant);

    boolean hasVariant();

    @Override
    AxolotlBucketMeta clone();
}
