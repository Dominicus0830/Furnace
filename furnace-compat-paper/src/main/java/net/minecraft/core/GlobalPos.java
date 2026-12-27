package net.minecraft.core;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/**
 * 차원 + 블록 좌표(Mojang 이름 shim, 엔티티 데이터 칸 optional_global_pos). 바닐라 1.20.1 처럼 보통 클래스이고 toString 은 "차원키 좌표".
 * 코덱 필드는 껍데기 합치기가 더한다.
 */
public final class GlobalPos {

    private final ResourceKey<Level> dimension;
    private final BlockPos pos;

    private GlobalPos(ResourceKey<Level> dimension, BlockPos pos) {
        this.dimension = dimension;
        this.pos = pos;
    }

    public static GlobalPos of(ResourceKey<Level> dimension, BlockPos pos) { return new GlobalPos(dimension, pos); }

    public ResourceKey<Level> dimension() { return dimension; }

    public BlockPos pos() { return pos; }

    @Override
    public boolean equals(Object o) {
        return this == o || o instanceof GlobalPos g && java.util.Objects.equals(dimension, g.dimension) && java.util.Objects.equals(pos, g.pos);
    }

    @Override
    public int hashCode() { return java.util.Objects.hash(dimension, pos); }

    @Override
    public String toString() { return dimension + " " + pos; }

    /** 호환 모듈 전용: Furnace 값으로. */
    public org.domi.furnace.api.world.GlobalPos furnace() { return new org.domi.furnace.api.world.GlobalPos(dimension.location().toString(), pos.furnace()); }

    /** 호환 모듈 전용: Furnace 값에서. */
    public static GlobalPos fromFurnace(org.domi.furnace.api.world.GlobalPos p) {
        return new GlobalPos(ResourceKey.create(Registries.DIMENSION, new ResourceLocation(p.dimension())), BlockPos.fromFurnace(p.pos()));
    }
}
