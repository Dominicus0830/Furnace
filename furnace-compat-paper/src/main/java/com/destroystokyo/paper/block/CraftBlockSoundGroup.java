package com.destroystokyo.paper.block;

import org.bukkit.Sound;
import org.bukkit.SoundGroup;

/** Paper CraftBlockSoundGroup: 같은 소리 묶음의 다섯 소리. Paper 생성자는 NMS SoundType 을 받아 서명이 달라 정적 of 로 만든다. */
@SuppressWarnings("deprecation")
public class CraftBlockSoundGroup implements BlockSoundGroup {

    private final SoundGroup group;
    /** Paper 필드: NMS 소리 묶음으로 만든 것은 읽을 때 옮긴다. */
    private final net.minecraft.world.level.block.SoundType soundEffectType;

    private CraftBlockSoundGroup(SoundGroup group) {
        this.group = group;
        this.soundEffectType = null;
    }

    /** Paper 생성자. */
    public CraftBlockSoundGroup(net.minecraft.world.level.block.SoundType soundEffectType) {
        this.group = null;
        this.soundEffectType = soundEffectType;
    }

    public static CraftBlockSoundGroup of(SoundGroup group) { return new CraftBlockSoundGroup(group); }

    @Override
    public Sound getBreakSound() { return group != null ? group.getBreakSound() : org.bukkit.craftbukkit.CraftSound.minecraftToBukkit(soundEffectType.getBreakSound()); }

    @Override
    public Sound getStepSound() { return group != null ? group.getStepSound() : org.bukkit.craftbukkit.CraftSound.minecraftToBukkit(soundEffectType.getStepSound()); }

    @Override
    public Sound getPlaceSound() { return group != null ? group.getPlaceSound() : org.bukkit.craftbukkit.CraftSound.minecraftToBukkit(soundEffectType.getPlaceSound()); }

    @Override
    public Sound getHitSound() { return group != null ? group.getHitSound() : org.bukkit.craftbukkit.CraftSound.minecraftToBukkit(soundEffectType.getHitSound()); }

    @Override
    public Sound getFallSound() { return group != null ? group.getFallSound() : org.bukkit.craftbukkit.CraftSound.minecraftToBukkit(soundEffectType.getFallSound()); }
}
