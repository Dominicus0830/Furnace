package net.minecraft.world.level.biome;

import net.minecraft.core.particles.ParticleOptions;

/** 바이옴 떠다니는 입자(Mojang 이름 shim, 바닐라 1.21.1 모양). */
public class AmbientParticleSettings {

    private final ParticleOptions options;
    private final float probability;

    public AmbientParticleSettings(ParticleOptions options, float probability) {
        this.options = options;
        this.probability = probability;
    }

    public ParticleOptions getOptions() { return options; }

    public boolean canSpawn(net.minecraft.util.RandomSource random) { return random.nextFloat() <= probability; }

    /** Furnace: 확률(바닐라는 비공개 필드). */
    public float furnaceProbability() { return probability; }
}
