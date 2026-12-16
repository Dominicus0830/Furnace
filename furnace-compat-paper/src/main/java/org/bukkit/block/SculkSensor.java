package org.bukkit.block;

/** Paper 1.21.1 SculkSensor: 스컬크 감지기 블록 상태. 값은 스냅숏의 것이고 {@link #update} 해야 블록에 실린다. */
public interface SculkSensor extends TileState {

    int getLastVibrationFrequency();

    /** 0~15 이어야 한다. */
    void setLastVibrationFrequency(int lastVibrationFrequency);

    /** 듣는 반경(기본 8, 보정된 감지기는 16). */
    int getListenerRange();

    /** 0 보다 커야 한다. */
    void setListenerRange(int range);
}
