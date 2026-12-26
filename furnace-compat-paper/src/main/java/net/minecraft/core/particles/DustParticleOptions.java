package net.minecraft.core.particles;

/** 먼지 입자(Mojang 이름 shim): 색(0~1 실수 셋)과 크기. 바닐라처럼 색 벡터를 복사하지 않고 그대로 든다. */
public class DustParticleOptions extends DustParticleOptionsBase {

    public static final org.joml.Vector3f REDSTONE_PARTICLE_COLOR = rgb(0xFF0000);
    public static final DustParticleOptions REDSTONE = new DustParticleOptions(REDSTONE_PARTICLE_COLOR, 1.0F);
    public static final ParticleOptions.Deserializer<DustParticleOptions> DESERIALIZER = new ParticleOptions.Deserializer<>() {
        @Override
        public DustParticleOptions fromCommand(ParticleType<DustParticleOptions> type, com.mojang.brigadier.StringReader reader) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
            org.joml.Vector3f color = readVector3f(reader);
            reader.expect(' ');
            return new DustParticleOptions(color, reader.readFloat());
        }

        @Override
        public DustParticleOptions fromNetwork(ParticleType<DustParticleOptions> type, net.minecraft.network.FriendlyByteBuf buf) {
            return new DustParticleOptions(readVector3f(buf), buf.readFloat());
        }
    };

    public DustParticleOptions(org.joml.Vector3f color, float scale) { super(color, scale); }

    @Override
    public ParticleType<DustParticleOptions> getType() { return ParticleTypes.DUST; }
}
