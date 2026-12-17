package org.bukkit.entity;

import org.bukkit.DyeColor;
import org.jetbrains.annotations.NotNull;
/** Paper 1.21.1 TropicalFish. */
public interface TropicalFish extends io.papermc.paper.entity.SchoolableFish {

    /**
     * Enumeration of all different fish patterns. Refer to the
     * <a href="https://minecraft.wiki/w/Fish">Minecraft Wiki</a>
     * for pictures.
     */
    public static enum Pattern {

        KOB,
        SUNSTREAK,
        SNOOPER,
        DASHER,
        BRINELY,
        SPOTTY,
        FLOPPER,
        STRIPEY,
        GLITTER,
        BLOCKFISH,
        BETTY,
        CLAYFISH;
    }

    @NotNull
    DyeColor getPatternColor();

    void setPatternColor(@NotNull DyeColor color);

    @NotNull
    DyeColor getBodyColor();

    void setBodyColor(@NotNull DyeColor color);

    @NotNull
    Pattern getPattern();

    void setPattern(@NotNull Pattern pattern);
}
