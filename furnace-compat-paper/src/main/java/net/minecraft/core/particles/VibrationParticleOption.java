package net.minecraft.core.particles;

import net.minecraft.world.level.gameevent.PositionSource;

/**
 * 진동 입자(Mojang 이름 shim): 목적지와 도착 틱. 목적지 형식({@code PositionSource})의 몸통은 전체 껍데기에 있다. Furnace 입자 값과 바꾸는 쪽
 * ({@link org.domi.furnace.compat.nms.NmsParticles})은 아직 이 종류를 받지 않는다.
 */
public class VibrationParticleOption implements ParticleOptions {

    public static final ParticleOptions.Deserializer<VibrationParticleOption> DESERIALIZER = new ParticleOptions.Deserializer<>() {
        @Override
        public VibrationParticleOption fromCommand(ParticleType<VibrationParticleOption> type, com.mojang.brigadier.StringReader reader) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
            reader.expect(' ');
            float x = (float) reader.readDouble();
            reader.expect(' ');
            float y = (float) reader.readDouble();
            reader.expect(' ');
            float z = (float) reader.readDouble();
            reader.expect(' ');
            int ticks = reader.readInt();
            return new VibrationParticleOption(new net.minecraft.world.level.gameevent.BlockPositionSource(net.minecraft.core.BlockPos.containing(x, y, z)), ticks);
        }

        @Override
        public VibrationParticleOption fromNetwork(ParticleType<VibrationParticleOption> type, net.minecraft.network.FriendlyByteBuf buf) {
            PositionSource destination = net.minecraft.world.level.gameevent.PositionSourceType.fromNetwork(buf);
            return new VibrationParticleOption(destination, buf.readVarInt());
        }
    };

    private final PositionSource destination;
    private final int arrivalInTicks;

    public VibrationParticleOption(PositionSource destination, int arrivalInTicks) {
        this.destination = destination;
        this.arrivalInTicks = arrivalInTicks;
    }

    @Override
    public ParticleType<VibrationParticleOption> getType() { return ParticleTypes.VIBRATION; }

    public PositionSource getDestination() { return destination; }

    public int getArrivalInTicks() { return arrivalInTicks; }

    @Override
    public void writeToNetwork(net.minecraft.network.FriendlyByteBuf buf) {
        net.minecraft.world.level.gameevent.PositionSourceType.toNetwork(destination, buf);
        buf.writeVarInt(arrivalInTicks);
    }

    @Override
    public String writeToString() {
        net.minecraft.world.phys.Vec3 at = destination.getPosition(null).get();
        return String.format(java.util.Locale.ROOT, "%s %.2f %.2f %.2f %d", net.minecraft.core.registries.BuiltInRegistries.PARTICLE_TYPE.getKey(getType()), at.x(), at.y(), at.z(), arrivalInTicks);
    }
}
