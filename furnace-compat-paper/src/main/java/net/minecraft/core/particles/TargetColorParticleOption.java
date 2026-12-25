package net.minecraft.core.particles;

import net.minecraft.world.phys.Vec3;

/** 목표로 날아가는 색 입자(Mojang 이름 shim, 1.21.2 의 trail): 목표 자리와 색 0xRRGGBB. 코덱 상수는 껍데기 합치기가 더한다. */
public record TargetColorParticleOption(Vec3 target, int color) implements ParticleOptions {

    @Override
    public ParticleType<TargetColorParticleOption> getType() { return ParticleTypes.TRAIL; }
}
