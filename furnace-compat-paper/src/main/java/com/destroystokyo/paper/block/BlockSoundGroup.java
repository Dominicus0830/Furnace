package com.destroystokyo.paper.block;

import org.bukkit.Sound;

/** @deprecated Paper 옛 블록 소리 묶음 — {@link org.bukkit.SoundGroup} 을 쓸 것. */
@Deprecated
public interface BlockSoundGroup {

    Sound getBreakSound();

    Sound getStepSound();

    Sound getPlaceSound();

    Sound getHitSound();

    Sound getFallSound();
}
