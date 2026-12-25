package net.minecraft.world.level;

import net.minecraft.core.BlockPos;

/** 높이 질의(Mojang 이름, N2a). 바닐라 기본 메서드 그대로 — 섹션 번호 0 = 맨 아래 섹션. */
interface LevelHeightAccessor {

    int getHeight();

    int getMinY();

    /** 가장 높은 칸(포함). 1.21.1 의 최대 높이보다 하나 작다. */
    default int getMaxY() { return getMinY() + getHeight() - 1; }

    default int getSectionsCount() { return getMaxSectionY() - getMinSectionY() + 1; }

    default int getMinSectionY() { return getMinY() >> 4; }

    /** 맨 위 섹션(포함). */
    default int getMaxSectionY() { return getMaxY() >> 4; }

    default boolean isInsideBuildHeight(int y) { return y >= getMinY() && y <= getMaxY(); }

    default boolean isOutsideBuildHeight(BlockPos pos) { return isOutsideBuildHeight(pos.getY()); }

    default boolean isOutsideBuildHeight(int y) { return y < getMinY() || y > getMaxY(); }

    default int getSectionIndex(int y) { return getSectionIndexFromSectionY(y >> 4); }

    default int getSectionIndexFromSectionY(int sectionY) { return sectionY - getMinSectionY(); }

    default int getSectionYFromSectionIndex(int index) { return index + getMinSectionY(); }

    static LevelHeightAccessor create(int minY, int height) {
        return new LevelHeightAccessor() {
            @Override
            public int getHeight() { return height; }

            @Override
            public int getMinY() { return minY; }
        };
    }
}
