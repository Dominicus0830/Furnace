package net.minecraft.core.particles;

/** 옵션 없는 입자 종류(Mojang 이름 shim): 종류 자신이 입자 값이다. */
public class SimpleParticleType extends ParticleType<SimpleParticleType> implements ParticleOptions {

    // 바닐라 그대로: 옵션이 없어 코덱은 자기 자신을 읽고 쓰는 단위 코덱. 맵 코덱은 처음 쓸 때 짓는다
    // (DFU 없는 축소 시험에서도 입자 상수는 만들어져야 한다 — 같은 꼴 코덱 둘이 생겨도 뜻은 같다)
    private volatile com.mojang.serialization.MapCodec<SimpleParticleType> codec;
    private final net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, SimpleParticleType> streamCodec =
            net.minecraft.network.codec.StreamCodec.unit(this);

    protected SimpleParticleType(boolean overrideLimiter) { super(overrideLimiter); }

    @Override
    public SimpleParticleType getType() { return this; }

    @Override
    public com.mojang.serialization.MapCodec<SimpleParticleType> codec() {
        var c = codec;
        if (c == null) codec = c = com.mojang.serialization.MapCodec.unit(this::getType);
        return c;
    }

    @Override
    public net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, SimpleParticleType> streamCodec() { return streamCodec; }
}
