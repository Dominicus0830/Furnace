package net.minecraft.core.particles;

/** 스컬크 충전 입자(Mojang 이름 shim): 기울기(라디안). */
public record SculkChargeParticleOptions(float roll) implements ParticleOptions {

    public static final ParticleOptions.Deserializer<SculkChargeParticleOptions> DESERIALIZER = new ParticleOptions.Deserializer<>() {
        @Override
        public SculkChargeParticleOptions fromCommand(ParticleType<SculkChargeParticleOptions> type, com.mojang.brigadier.StringReader reader) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
            reader.expect(' ');
            return new SculkChargeParticleOptions(reader.readFloat());
        }

        @Override
        public SculkChargeParticleOptions fromNetwork(ParticleType<SculkChargeParticleOptions> type, net.minecraft.network.FriendlyByteBuf buf) {
            return new SculkChargeParticleOptions(buf.readFloat());
        }
    };

    @Override
    public ParticleType<SculkChargeParticleOptions> getType() { return ParticleTypes.SCULK_CHARGE; }

    @Override
    public void writeToNetwork(net.minecraft.network.FriendlyByteBuf buf) { buf.writeFloat(roll); }

    @Override
    public String writeToString() { return String.format(java.util.Locale.ROOT, "%s %.2f", net.minecraft.core.registries.BuiltInRegistries.PARTICLE_TYPE.getKey(getType()), roll); }
}
