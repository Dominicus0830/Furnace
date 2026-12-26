package net.minecraft.core.particles;

/**
 * 입자 종류(Mojang 이름 shim). 내장 레지스트리 {@code minecraft:particle_type} 의 값이고 같은 종류는 같은 객체다({@link ParticleTypes}).
 * 코덱: 옵션 없는 종류({@link SimpleParticleType})는 바닐라 단위 코덱, 옵션 있는 종류는 옵션 클래스의 코덱(전체 껍데기에 있다).
 */
public abstract class ParticleType<T extends ParticleOptions> {

    private final boolean alwaysShown;

    private final ParticleOptions.Deserializer<T> optionReader;

    protected ParticleType(boolean overrideLimiter, ParticleOptions.Deserializer<T> deserializer) {
        this.alwaysShown = overrideLimiter;
        this.optionReader = deserializer;
    }

    public boolean getOverrideLimiter() { return alwaysShown; }

    public ParticleOptions.Deserializer<T> getDeserializer() { return optionReader; }

    public abstract com.mojang.serialization.Codec<T> codec();
}
