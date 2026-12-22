package org.domi.furnace.compat.nms;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;

/** 앵무새가 흉내 내는 몹 소리 표(바닐라 1.21.1 Parrot.MOB_SOUND_MAP). 동굴 거미만 거미 소리이고 나머지는 제 이름의 소리다. */
public final class NmsParrotSounds {

    private NmsParrotSounds() {}

    private static final String[] SAME_NAME = {
            "blaze", "bogged", "breeze", "creeper", "drowned", "elder_guardian", "ender_dragon", "endermite", "evoker", "ghast", "guardian", "hoglin",
            "husk", "illusioner", "magma_cube", "phantom", "piglin", "piglin_brute", "pillager", "ravager", "shulker", "silverfish", "skeleton",
            "slime", "spider", "stray", "vex", "vindicator", "warden", "witch", "wither", "wither_skeleton", "zoglin", "zombie", "zombie_villager"};

    public static Map<EntityType<?>, SoundEvent> map() {
        Map<EntityType<?>, SoundEvent> out = new HashMap<>();
        for (String name : SAME_NAME) put(out, name, name);
        put(out, "cave_spider", "spider");
        return out;
    }

    private static void put(Map<EntityType<?>, SoundEvent> out, String mob, String sound) {
        out.put(BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.withDefaultNamespace(mob)),
                BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.withDefaultNamespace("entity.parrot.imitate." + sound)));
    }
}
