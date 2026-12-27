package org.domi.furnace.compat.nms;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;

/** 서버 창이 이름으로 주는 값을 NMS 값으로 바꾼다(빈 글 = 없음). */
public final class NmsMenuValues {
    private NmsMenuValues() {}

    public static MobEffect effect(String name) {
        return name.isEmpty() ? null : java.util.Objects.requireNonNull(BuiltInRegistries.MOB_EFFECT.get(new ResourceLocation(name)), name);
    }

    public static String effectName(java.util.Optional<?> effect) {
        return effect.isEmpty() ? "" : BuiltInRegistries.MOB_EFFECT.getKey((MobEffect) effect.get()).toString();
    }
}
