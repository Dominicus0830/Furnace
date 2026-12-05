package org.domi.furnace.compat.nms.port.fake;

/** 시험용: 실제 껍데기(전체 껍데기 jar)와 같은 모양 — 몹 필드 {@code mob} 를 쥐는 추상 내비게이션. */
public abstract class PathNavigation {
    protected final net.minecraft.world.entity.Mob mob;

    protected PathNavigation() { throw new IllegalStateException("shell constructors throw"); }
}
