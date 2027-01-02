package net.minecraft.core.particles;

/** 세기를 갖는 입자(Mojang 이름 shim, 1.21.9: dragon_breath). */
public class PowerParticleOption implements ParticleOptions {

    private final ParticleType<PowerParticleOption> type;
    private final float power;

    private PowerParticleOption(ParticleType<PowerParticleOption> type, float power) {
        this.type = type;
        this.power = power;
    }

    @Override
    public ParticleType<PowerParticleOption> getType() { return type; }

    public float getPower() { return power; }

    public static PowerParticleOption create(ParticleType<PowerParticleOption> type, float power) { return new PowerParticleOption(type, power); }
}
