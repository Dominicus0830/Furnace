package org.bukkit.craftbukkit.block;

/**
 * Paper CraftSculkSensor: 스컬크 감지기 블록 상태. 값은 사본 NBT(last_vibration_frequency, Paper 는 Paper.ListenerRange)에서 읽고 쓴다.
 * 듣는 반경은 덮어쓴 값이 없으면 기본(보정된 감지기 16, 아니면 8)이다.
 */
public class CraftSculkSensor extends org.bukkit.craftbukkit.block.CraftBlockEntityState implements org.bukkit.block.SculkSensor {

    private static final String RANGE = "Paper.ListenerRange";

    public CraftSculkSensor(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftSculkSensor(org.bukkit.World world, net.minecraft.world.level.block.entity.SculkSensorBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }

    @Override
    public int getLastVibrationFrequency() { return snapshotNbt().getInt("last_vibration_frequency"); }

    @Override
    public void setLastVibrationFrequency(int frequency) {
        if (!(0 <= frequency && frequency <= 15)) throw new IllegalArgumentException("Vibration frequency must be between 0-15");
        snapshotNbt().putInt("last_vibration_frequency", frequency);
    }

    @Override
    public int getListenerRange() {
        if (snapshotNbt().contains(RANGE)) return snapshotNbt().getInt(RANGE);
        return this instanceof org.bukkit.block.CalibratedSculkSensor ? 16 : 8;
    }

    @Override
    public void setListenerRange(int range) {
        if (range <= 0) throw new IllegalArgumentException("Vibration listener range must be greater than 0");
        snapshotNbt().putInt(RANGE, range);
    }
}
