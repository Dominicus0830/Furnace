package org.bukkit.inventory.meta;

import org.bukkit.DyeColor;

/** 방패: 현수막 무늬와 바탕 색. */
public interface ShieldMeta extends BannerMeta {

    DyeColor getBaseColor();

    void setBaseColor(DyeColor color);
}
