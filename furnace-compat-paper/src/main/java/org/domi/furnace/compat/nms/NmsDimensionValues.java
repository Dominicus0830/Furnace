package org.domi.furnace.compat.nms;

import java.util.OptionalLong;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.dimension.DimensionType;

/** 플러그인이 직접 만든 차원 타입의 값(바닐라 레코드 칸 그대로) — 서버 월드에서 읽는 것과 달리 {@link DimensionType} 이 이것을 그대로 돌려준다. */
public record NmsDimensionValues(OptionalLong fixedTime, boolean hasSkyLight, boolean hasCeiling, boolean ultraWarm, boolean natural, double coordinateScale,
                                 boolean bedWorks, boolean respawnAnchorWorks, int minY, int height, int logicalHeight, TagKey<Block> infiniburn,
                                 ResourceLocation effectsLocation, float ambientLight, DimensionType.MonsterSettings monsterSettings) {

    /** 바닐라 {@code DimensionType.MAX_Y + 1}: 위치를 묶은 수의 y 칸(12비트)에서 위아래 여유 16칸씩을 뺀 범위의 끝. */
    private static final int TOP = ((1 << 12) - 32) / 2;

    public NmsDimensionValues {
        if (height < 16) throw new IllegalStateException("height has to be at least 16");
        if (minY + height > TOP) throw new IllegalStateException("min_y + height cannot be higher than: " + TOP);
        if (logicalHeight > height) throw new IllegalStateException("logical_height cannot be higher than height");
        if (height % 16 != 0) throw new IllegalStateException("height has to be multiple of 16");
        if (minY % 16 != 0) throw new IllegalStateException("min_y has to be a multiple of 16");
    }

    /** 바닐라 timeOfDay: 고정 시각이 있으면 그 값, 아니면 dayTime 의 하늘 각도(0~1). */
    public float timeOfDay(long dayTime) {
        double d = fixedTime.orElse(dayTime) / 24000.0 - 0.25;
        double part = d - Math.floor(d);
        return (float) (part * 2.0 + (0.5 - Math.cos(part * Math.PI) / 2.0)) / 3.0F;
    }
}
