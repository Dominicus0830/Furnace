package io.papermc.paper.potion;

import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.Contract;

/** 수상한 스튜에 담기는 효과 한 칸(Paper API 그대로). */
public sealed interface SuspiciousEffectEntry permits SuspiciousEffectEntryImpl {

    /** 효과 종류. */
    PotionEffectType effect();

    /** 지속 시간(틱). */
    int duration();

    /** 새 항목을 만든다. */
    @Contract(value = "_, _ -> new", pure = true)
    static SuspiciousEffectEntry create(final PotionEffectType effectType, final int duration) {
        return new SuspiciousEffectEntryImpl(effectType, duration);
    }
}
