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

    /** 처음 쓸 때 채워지는 표 — 클래스 초기화(엔티티 데이터 칸 번호 읽기)는 서버 없이도 되어야 한다. 바닐라처럼 고칠 수 있다. */
    public static Map<EntityType<?>, SoundEvent> map() { return new Table(); }

    private static final class Table extends java.util.AbstractMap<EntityType<?>, SoundEvent> {
        private volatile Map<EntityType<?>, SoundEvent> filled;

        private Map<EntityType<?>, SoundEvent> filled() {
            Map<EntityType<?>, SoundEvent> m = filled;
            if (m != null) return m;
            synchronized (this) {
                if (filled == null) filled = fill();
                return filled;
            }
        }

        @Override
        public java.util.Set<Entry<EntityType<?>, SoundEvent>> entrySet() { return filled().entrySet(); }

        @Override
        public SoundEvent get(Object type) { return filled().get(type); }

        @Override
        public boolean containsKey(Object type) { return filled().containsKey(type); }

        @Override
        public SoundEvent put(EntityType<?> type, SoundEvent sound) { return filled().put(type, sound); }

        @Override
        public SoundEvent remove(Object type) { return filled().remove(type); }
    }

    private static Map<EntityType<?>, SoundEvent> fill() {
        Map<EntityType<?>, SoundEvent> out = new HashMap<>();
        for (String name : SAME_NAME) put(out, name, name);
        put(out, "cave_spider", "spider");
        return out;
    }

    private static void put(Map<EntityType<?>, SoundEvent> out, String mob, String sound) {
        out.put(BuiltInRegistries.ENTITY_TYPE.getValue(ResourceLocation.withDefaultNamespace(mob)),
                BuiltInRegistries.SOUND_EVENT.getValue(ResourceLocation.withDefaultNamespace("entity.parrot.imitate." + sound)));
    }
}
