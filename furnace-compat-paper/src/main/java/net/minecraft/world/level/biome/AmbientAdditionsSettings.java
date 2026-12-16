package net.minecraft.world.level.biome;

import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;

/** 바이옴 덧소리(Mojang 이름 shim, 바닐라 1.21.1 모양). */
public class AmbientAdditionsSettings {

    private final Holder<SoundEvent> soundEvent;
    private final double tickChance;

    public AmbientAdditionsSettings(Holder<SoundEvent> soundEvent, double tickChance) {
        this.soundEvent = soundEvent;
        this.tickChance = tickChance;
    }

    public Holder<SoundEvent> getSoundEvent() { return soundEvent; }

    public double getTickChance() { return tickChance; }
}
