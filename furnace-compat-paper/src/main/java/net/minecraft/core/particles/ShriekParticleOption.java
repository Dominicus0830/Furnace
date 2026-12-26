package net.minecraft.core.particles;

/** 비명 입자(Mojang 이름 shim): 나타나기까지 지연(틱). */
public class ShriekParticleOption implements ParticleOptions {

    public static final ParticleOptions.Deserializer<ShriekParticleOption> DESERIALIZER = new ParticleOptions.Deserializer<>() {
        @Override
        public ShriekParticleOption fromCommand(ParticleType<ShriekParticleOption> type, com.mojang.brigadier.StringReader reader) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
            reader.expect(' ');
            return new ShriekParticleOption(reader.readInt());
        }

        @Override
        public ShriekParticleOption fromNetwork(ParticleType<ShriekParticleOption> type, net.minecraft.network.FriendlyByteBuf buf) {
            return new ShriekParticleOption(buf.readVarInt());
        }
    };

    private final int ticks;

    public ShriekParticleOption(int delay) { this.ticks = delay; }

    @Override
    public ParticleType<ShriekParticleOption> getType() { return ParticleTypes.SHRIEK; }

    public int getDelay() { return ticks; }

    @Override
    public void writeToNetwork(net.minecraft.network.FriendlyByteBuf buf) { buf.writeVarInt(ticks); }

    @Override
    public String writeToString() { return String.format(java.util.Locale.ROOT, "%s %d", net.minecraft.core.registries.BuiltInRegistries.PARTICLE_TYPE.getKey(getType()), ticks); }
}
