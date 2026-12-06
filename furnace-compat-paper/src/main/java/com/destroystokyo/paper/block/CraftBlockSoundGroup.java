package com.destroystokyo.paper.block;

import org.bukkit.Sound;
import org.bukkit.SoundGroup;

/** Paper CraftBlockSoundGroup: 같은 소리 묶음의 다섯 소리. Paper 생성자는 NMS SoundType 을 받아 서명이 달라 정적 of 로 만든다. */
@SuppressWarnings("deprecation")
public class CraftBlockSoundGroup implements BlockSoundGroup {

    private final SoundGroup group;

    private CraftBlockSoundGroup(SoundGroup group) { this.group = group; }

    public static CraftBlockSoundGroup of(SoundGroup group) { return new CraftBlockSoundGroup(group); }

    @Override
    public Sound getBreakSound() { return group.getBreakSound(); }

    @Override
    public Sound getStepSound() { return group.getStepSound(); }

    @Override
    public Sound getPlaceSound() { return group.getPlaceSound(); }

    @Override
    public Sound getHitSound() { return group.getHitSound(); }

    @Override
    public Sound getFallSound() { return group.getFallSound(); }
}
