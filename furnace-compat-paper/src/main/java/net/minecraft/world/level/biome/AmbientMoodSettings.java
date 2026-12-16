package net.minecraft.world.level.biome;

import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;

/** 바이옴 어두운 곳 분위기 소리(Mojang 이름 shim, 바닐라 1.21.1 모양). */
public class AmbientMoodSettings {

    public static final AmbientMoodSettings LEGACY_CAVE_SETTINGS = new AmbientMoodSettings(
            org.domi.furnace.compat.nms.NmsBiomeDefs.sound("minecraft:ambient.cave"), 6000, 8, 2.0);

    private final Holder<SoundEvent> soundEvent;
    private final int tickDelay;
    private final int blockSearchExtent;
    private final double soundPositionOffset;

    public AmbientMoodSettings(Holder<SoundEvent> soundEvent, int tickDelay, int blockSearchExtent, double soundPositionOffset) {
        this.soundEvent = soundEvent;
        this.tickDelay = tickDelay;
        this.blockSearchExtent = blockSearchExtent;
        this.soundPositionOffset = soundPositionOffset;
    }

    public Holder<SoundEvent> getSoundEvent() { return soundEvent; }

    public int getTickDelay() { return tickDelay; }

    public int getBlockSearchExtent() { return blockSearchExtent; }

    public double getSoundPositionOffset() { return soundPositionOffset; }
}
