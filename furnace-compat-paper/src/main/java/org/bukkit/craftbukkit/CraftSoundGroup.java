package org.bukkit.craftbukkit;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundGroup;

/**
 * Paper CraftSoundGroup: 바닐라 SoundType 하나에 하나(캐시). 이 계층은 서버 블록 소리 표의 한 줄("크기 높이 부서짐 걸음 놓음 침 떨어짐")을 열쇠로 쓴다.
 * Paper 의 getSoundGroup(SoundType) 은 그 상수의 줄로 같은 묶음을 찾고, getHandle 은 줄과 같은 바닐라 상수를 돌려준다.
 */
public class CraftSoundGroup implements SoundGroup {

    private static final Map<String, CraftSoundGroup> SOUND_GROUPS = new ConcurrentHashMap<>();

    private final String row;
    private final float volume, pitch;
    private final Sound breakSound, stepSound, placeSound, hitSound, fallSound;

    private CraftSoundGroup(String row) {
        String[] p = row.split(" ");
        if (p.length != 7) throw new IllegalArgumentException("bad sound type row: " + row);
        this.row = row;
        volume = Float.parseFloat(p[0]);
        pitch = Float.parseFloat(p[1]);
        breakSound = sound(p[2]);
        stepSound = sound(p[3]);
        placeSound = sound(p[4]);
        hitSound = sound(p[5]);
        fallSound = sound(p[6]);
    }

    private static Sound sound(String key) { return org.bukkit.Registry.SOUNDS.get(NamespacedKey.fromString(key)); }

    /** Paper CraftSoundGroup(SoundType). */
    private CraftSoundGroup(net.minecraft.world.level.block.SoundType soundType) { this(row(soundType)); }

    private static String row(net.minecraft.world.level.block.SoundType soundType) {
        return soundType.getVolume() + " " + soundType.getPitch() + " " + soundType.getBreakSound().getLocation() + " " + soundType.getStepSound().getLocation() + " "
                + soundType.getPlaceSound().getLocation() + " " + soundType.getHitSound().getLocation() + " " + soundType.getFallSound().getLocation();
    }

    /** 서버 블록 소리 표 한 줄(BlockStateInternals.blockSoundType)의 묶음. */
    public static SoundGroup of(String row) { return SOUND_GROUPS.computeIfAbsent(row, CraftSoundGroup::new); }

    /** Paper 꼴: 바닐라 SoundType 상수 하나에 묶음 하나. */
    public static SoundGroup getSoundGroup(net.minecraft.world.level.block.SoundType soundType) {
        return of(row(soundType));
    }

    /** 같은 꼴의 바닐라 SoundType 상수. */
    public net.minecraft.world.level.block.SoundType getHandle() { return org.domi.furnace.compat.nms.NmsBlockFields.soundTypeConstant(row); }

    @Override
    public float getVolume() { return volume; }

    @Override
    public float getPitch() { return pitch; }

    @Override
    public Sound getBreakSound() { return breakSound; }

    @Override
    public Sound getStepSound() { return stepSound; }

    @Override
    public Sound getPlaceSound() { return placeSound; }

    @Override
    public Sound getHitSound() { return hitSound; }

    @Override
    public Sound getFallSound() { return fallSound; }
}
