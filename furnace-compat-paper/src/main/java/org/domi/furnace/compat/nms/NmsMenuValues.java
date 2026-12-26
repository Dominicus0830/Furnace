package org.domi.furnace.compat.nms;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

/** 서버 창이 이름으로 주는 값을 NMS 값으로 바꾼다(빈 글 = 없음). */
public final class NmsMenuValues {
    private NmsMenuValues() {}

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Holder effect(String name) {
        if (name.isEmpty()) return null;
        net.minecraft.core.Registry r = BuiltInRegistries.MOB_EFFECT;
        return (Holder) r.furnaceHolder(new ResourceLocation(name)).orElseThrow();
    }

    public static String effectName(java.util.Optional<?> effect) {
        return effect.isEmpty() ? "" : ((Holder<?>) effect.get()).unwrapKey().orElseThrow().location().toString();
    }
}
