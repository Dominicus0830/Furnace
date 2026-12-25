package ca.spottedleaf.moonrise.common.util;

import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;

/** Paper(Moonrise) 월드 높이 계산 모음. 구역 번호의 min·max 는 둘 다 포함하는 범위다. 순수 계산이라 아무 스레드. */
public final class WorldUtil {

    private WorldUtil() {}

    /** 가장 높은 구역 번호(포함). 바닐라 getMaxSection 은 미포함이라 1 뺀다. */
    public static int getMaxSection(final LevelHeightAccessor world) { return world.getMaxSection() - 1; }

    public static int getMaxSection(final Level world) { return world.getMaxSection() - 1; }

    public static int getMinSection(final LevelHeightAccessor world) { return world.getMinSection(); }

    public static int getMinSection(final Level world) { return world.getMinSection(); }

    public static int getMaxLightSection(final LevelHeightAccessor world) { return getMaxSection(world) + 1; }

    public static int getMinLightSection(final LevelHeightAccessor world) { return getMinSection(world) - 1; }

    public static int getTotalSections(final LevelHeightAccessor world) { return getMaxSection(world) - getMinSection(world) + 1; }

    public static int getTotalLightSections(final LevelHeightAccessor world) { return getMaxLightSection(world) - getMinLightSection(world) + 1; }

    public static int getMinBlockY(final LevelHeightAccessor world) { return getMinSection(world) << 4; }

    public static int getMaxBlockY(final LevelHeightAccessor world) { return (getMaxSection(world) << 4) | 15; }

    public static String getWorldName(final Level world) { return world == null ? "null world" : world.getWorld().getName(); }
}
