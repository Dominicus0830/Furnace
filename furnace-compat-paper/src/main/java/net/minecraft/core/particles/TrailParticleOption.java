package net.minecraft.core.particles;

import net.minecraft.world.phys.Vec3;

/** 목표로 날아가는 색 입자(Mojang 이름 shim, 1.21.4 의 trail): 목표 자리, 색 0xRRGGBB, 날아가는 틱 수. 코덱 상수는 껍데기 합치기가 더한다. */
public record TrailParticleOption(Vec3 target, int color, int duration) implements ParticleOptions {

    @Override
    public ParticleType<TrailParticleOption> getType() { return ParticleTypes.TRAIL; }
}
