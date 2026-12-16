package net.minecraft.sounds;

import net.minecraft.core.Holder;

/** 배경 음악 설정(Mojang 이름 shim): 소리·최소/최대 지연(틱)·지금 음악을 바꾸는가. 바닐라 1.21.1 과 같은 모양. */
public class Music {

    private final Holder<SoundEvent> event;
    private final int minDelay;
    private final int maxDelay;
    private final boolean replaceCurrentMusic;

    public Music(Holder<SoundEvent> event, int minDelay, int maxDelay, boolean replaceCurrentMusic) {
        this.event = event;
        this.minDelay = minDelay;
        this.maxDelay = maxDelay;
        this.replaceCurrentMusic = replaceCurrentMusic;
    }

    public Holder<SoundEvent> getEvent() { return event; }

    public int getMinDelay() { return minDelay; }

    public int getMaxDelay() { return maxDelay; }

    public boolean replaceCurrentMusic() { return replaceCurrentMusic; }
}
