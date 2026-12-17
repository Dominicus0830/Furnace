package org.bukkit.craftbukkit.util;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.LevelStem;

/** Paper CraftDimensionUtil: 레벨의 차원 종류가 기본 차원이면 그 기본 차원 키, 아니면 레벨 자신의 키. */
public class CraftDimensionUtil {

    private CraftDimensionUtil() {}

    public static ResourceKey<Level> getMainDimensionKey(Level world) {
        ResourceKey<LevelStem> typeKey = world.getTypeKey();
        if (typeKey == LevelStem.OVERWORLD) {
            return Level.OVERWORLD;
        } else if (typeKey == LevelStem.NETHER) {
            return Level.NETHER;
        } else if (typeKey == LevelStem.END) {
            return Level.END;
        }
        return world.dimension();
    }
}
