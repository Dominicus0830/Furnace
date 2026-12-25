package net.minecraft.core.particles;

/** 먼지 입자(Mojang 이름 shim): 색(0xRRGGBB)과 크기. */
public class DustParticleOptions extends ScalableParticleOptionsBase {

    public static final int REDSTONE_PARTICLE_COLOR = 0xFF0000;
    public static final DustParticleOptions REDSTONE = new DustParticleOptions(REDSTONE_PARTICLE_COLOR, 1.0F);
    private final int color;

    public DustParticleOptions(int color, float scale) {
        super(scale);
        this.color = color;
    }

    @Override
    public ParticleType<DustParticleOptions> getType() { return ParticleTypes.DUST; }

    /** 채널마다 0~1. 부를 때마다 새 벡터(바닐라와 같다). */
    public org.joml.Vector3f getColor() { return rgb(color); }

    /** 0xRRGGBB 그대로(Furnace 쪽 변환용). */
    public int furnaceColor() { return color; }
}
