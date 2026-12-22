package org.bukkit.inventory.meta;

import org.bukkit.DyeColor;
import org.bukkit.entity.TropicalFish;

/** 열대어 양동이에 든 물고기의 모양. */
public interface TropicalFishBucketMeta extends ItemMeta {

    DyeColor getPatternColor();

    void setPatternColor(DyeColor color);

    DyeColor getBodyColor();

    void setBodyColor(DyeColor color);

    TropicalFish.Pattern getPattern();

    void setPattern(TropicalFish.Pattern pattern);

    boolean hasVariant();

    @Override
    TropicalFishBucketMeta clone();
}
