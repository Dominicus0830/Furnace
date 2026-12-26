package net.minecraft.core.particles;

/** 색이 바뀌는 먼지 입자(Mojang 이름 shim): 시작색·끝색·크기. */
public class DustColorTransitionOptions extends DustParticleOptionsBase {

    public static final org.joml.Vector3f SCULK_PARTICLE_COLOR = rgb(3790560);
    public static final DustColorTransitionOptions SCULK_TO_REDSTONE =
            new DustColorTransitionOptions(SCULK_PARTICLE_COLOR, DustParticleOptions.REDSTONE_PARTICLE_COLOR, 1.0F);
    private final org.joml.Vector3f end;

    public static final ParticleOptions.Deserializer<DustColorTransitionOptions> DESERIALIZER = new ParticleOptions.Deserializer<>() {
        @Override
        public DustColorTransitionOptions fromCommand(ParticleType<DustColorTransitionOptions> type, com.mojang.brigadier.StringReader reader) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
            org.joml.Vector3f from = readVector3f(reader);
            reader.expect(' ');
            float scale = reader.readFloat();
            return new DustColorTransitionOptions(from, readVector3f(reader), scale);
        }

        @Override
        public DustColorTransitionOptions fromNetwork(ParticleType<DustColorTransitionOptions> type, net.minecraft.network.FriendlyByteBuf buf) {
            org.joml.Vector3f from = readVector3f(buf);
            float scale = buf.readFloat();
            return new DustColorTransitionOptions(from, readVector3f(buf), scale);
        }
    };

    public DustColorTransitionOptions(org.joml.Vector3f fromColor, org.joml.Vector3f toColor, float scale) {
        super(fromColor, scale);
        this.end = toColor;
    }

    public org.joml.Vector3f getFromColor() { return color; }

    public org.joml.Vector3f getToColor() { return end; }

    @Override
    public ParticleType<DustColorTransitionOptions> getType() { return ParticleTypes.DUST_COLOR_TRANSITION; }

    @Override
    public void writeToNetwork(net.minecraft.network.FriendlyByteBuf buf) {
        super.writeToNetwork(buf);
        buf.writeFloat(end.x());
        buf.writeFloat(end.y());
        buf.writeFloat(end.z());
    }

    @Override
    public String writeToString() {
        return String.format(java.util.Locale.ROOT, "%s %.2f %.2f %.2f %.2f %.2f %.2f %.2f", net.minecraft.core.registries.BuiltInRegistries.PARTICLE_TYPE.getKey(getType()), color.x(), color.y(), color.z(), scale, end.x(), end.y(), end.z());
    }
}
