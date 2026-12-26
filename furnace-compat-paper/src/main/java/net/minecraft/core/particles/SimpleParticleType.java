package net.minecraft.core.particles;

/** 옵션 없는 입자 종류(Mojang 이름 shim): 종류 자신이 입자 값이다. */
public class SimpleParticleType extends ParticleType<SimpleParticleType> implements ParticleOptions {

    public static final ParticleOptions.Deserializer<SimpleParticleType> DESERIALIZER = new ParticleOptions.Deserializer<>() {
        @Override
        public SimpleParticleType fromCommand(ParticleType<SimpleParticleType> type, com.mojang.brigadier.StringReader reader) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
            return (SimpleParticleType) type;
        }

        @Override
        public SimpleParticleType fromNetwork(ParticleType<SimpleParticleType> type, net.minecraft.network.FriendlyByteBuf buf) {
            return (SimpleParticleType) type;
        }
    };

    // 바닐라 그대로: 옵션이 없어 코덱은 자기 자신을 읽고 쓰는 단위 코덱. 처음 쓸 때 짓는다
    // (DFU 없는 축소 시험에서도 입자 상수는 만들어져야 한다 — 같은 꼴 코덱 둘이 생겨도 뜻은 같다)
    private volatile com.mojang.serialization.Codec<SimpleParticleType> codec;

    protected SimpleParticleType(boolean overrideLimiter) { super(overrideLimiter, DESERIALIZER); }

    @Override
    public SimpleParticleType getType() { return this; }

    @Override
    public com.mojang.serialization.Codec<SimpleParticleType> codec() {
        var c = codec;
        if (c == null) codec = c = com.mojang.serialization.Codec.unit(this::getType);
        return c;
    }

    @Override
    public void writeToNetwork(net.minecraft.network.FriendlyByteBuf buf) {}

    @Override
    public String writeToString() { return net.minecraft.core.registries.BuiltInRegistries.PARTICLE_TYPE.getKey(getType()).toString(); }
}
