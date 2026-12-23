package org.domi.furnace.compat.nms;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import org.domi.furnace.api.nbt.NbtCompound;

/** 레벨 데이터의 Paper 코덱 변환(2026-12-23). DataFixerUpper 타입을 직접 쓰므로 {@link NmsLevels} 에서 떼어 놓았다. */
public final class NmsLevelCodecs {
    private NmsLevelCodecs() {}

    /** 서버가 저장한 드래곤 전투(바닐라 EndDragonFight.Data 의 저장 꼴). */
    public static EndDragonFight.Data dragonFight(NbtCompound saved) {
        return EndDragonFight.Data.CODEC.parse(NbtOps.INSTANCE, (Tag) CompoundTag.fromFurnace(saved))
                .getOrThrow(m -> new IllegalStateException("the saved dragon fight does not parse: " + m + " in " + saved));
    }
}
