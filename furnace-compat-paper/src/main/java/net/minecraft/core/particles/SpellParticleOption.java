package net.minecraft.core.particles;

/** 색(0xRRGGBB)과 세기를 갖는 물약 입자(Mojang 이름 shim, 1.21.9: effect·instant_effect). */
public class SpellParticleOption implements ParticleOptions {

    private final ParticleType<SpellParticleOption> type;
    public final int color;
    private final float power;

    private SpellParticleOption(ParticleType<SpellParticleOption> type, int color, float power) {
        this.type = type;
        this.color = color;
        this.power = power;
    }

    @Override
    public ParticleType<SpellParticleOption> getType() { return type; }

    public float getRed() { return (color >> 16 & 255) / 255.0F; }

    public float getGreen() { return (color >> 8 & 255) / 255.0F; }

    public float getBlue() { return (color & 255) / 255.0F; }

    public float getPower() { return power; }

    public static SpellParticleOption create(ParticleType<SpellParticleOption> type, int color, float power) { return new SpellParticleOption(type, color, power); }

    /** 바닐라 ARGB.colorFromFloat(1, r, g, b): 채널마다 floor(x * 255). */
    public static SpellParticleOption create(ParticleType<SpellParticleOption> type, float red, float green, float blue, float power) {
        return create(type, 255 << 24 | channel(red) << 16 | channel(green) << 8 | channel(blue), power);
    }

    private static int channel(float f) { return net.minecraft.util.Mth.floor(f * 255.0F); }
}
