// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.entity;

import org.bukkit.DyeColor;
import org.jetbrains.annotations.NotNull;
/** Paper 1.21.1 TropicalFish 의 형(종류 가르기용). 메서드는 아직 없다. */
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
}
