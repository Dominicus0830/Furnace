package net.minecraft.core.particles;

/** 색이 바뀌는 먼지 입자(Mojang 이름 shim): 시작색·끝색(0xRRGGBB)·크기. */
public class DustColorTransitionOptions extends ScalableParticleOptionsBase {

    public static final int SCULK_PARTICLE_COLOR = 3790560;
    public static final DustColorTransitionOptions SCULK_TO_REDSTONE =
            new DustColorTransitionOptions(SCULK_PARTICLE_COLOR, DustParticleOptions.REDSTONE_PARTICLE_COLOR, 1.0F);
    private final int fromColor;
    private final int toColor;

    public DustColorTransitionOptions(int fromColor, int toColor, float scale) {
        super(scale);
        this.fromColor = fromColor;
        this.toColor = toColor;
    }

    public org.joml.Vector3f getFromColor() { return rgb(fromColor); }

    public org.joml.Vector3f getToColor() { return rgb(toColor); }

    /** 0xRRGGBB 그대로(Furnace 쪽 변환용). */
    public int furnaceFromColor() { return fromColor; }

    public int furnaceToColor() { return toColor; }

    @Override
    public ParticleType<DustColorTransitionOptions> getType() { return ParticleTypes.DUST_COLOR_TRANSITION; }
}
