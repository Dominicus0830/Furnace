package net.minecraft.core.particles;

import net.minecraft.world.level.gameevent.PositionSource;

/**
 * 진동 입자(Mojang 이름 shim): 목적지와 도착 틱. 목적지 형식({@code PositionSource})의 몸통은 전체 껍데기에 있다. Furnace 입자 값과 바꾸는 쪽
 * ({@link org.domi.furnace.compat.nms.NmsParticles})은 아직 이 종류를 받지 않는다.
 */
public class VibrationParticleOption implements ParticleOptions {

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
}
