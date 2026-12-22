package org.bukkit.inventory.meta;

import org.bukkit.DyeColor;

/** Paper 1.21.1 ShieldMeta: 방패의 바탕 색과 무늬 겹. */
public interface ShieldMeta extends BannerMeta {

    /** 바탕 색(없으면 null — 무늬 없는 나무 방패). */
    DyeColor getBaseColor();

    /** 바탕 색을 정한다. null 이면 지운다. */
    void setBaseColor(DyeColor color);
}
