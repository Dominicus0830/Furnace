package org.bukkit;

/** 블록 소리 묶음(바닐라 SoundType): 크기·높이와 다섯 소리. */
public interface SoundGroup {

    float getVolume();

    float getPitch();

    Sound getBreakSound();

    Sound getStepSound();

    Sound getPlaceSound();

    Sound getHitSound();

    Sound getFallSound();
}
