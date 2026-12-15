package org.bukkit.craftbukkit.map;

import java.util.Locale;
import org.bukkit.NamespacedKey;
import org.bukkit.map.MapCursor;

/** Paper CraftMapCursor: 지도 표식 종류({@link CraftType}) 를 모은 자리. */
public final class CraftMapCursor {

    public CraftMapCursor() {}

    /** 바닐라 map_decoration_type 레지스트리의 키(번호 = 선언 순서 = 와이어 번호). 1.21.1 은 데이터 팩이 더하지 못한다. */
    public static final java.util.List<String> NAMES = java.util.List.of("player", "frame", "red_marker", "blue_marker", "target_x", "target_point",
            "player_off_map", "player_off_limits", "mansion", "monument", "banner_white", "banner_orange", "banner_magenta", "banner_light_blue",
            "banner_yellow", "banner_lime", "banner_pink", "banner_gray", "banner_light_gray", "banner_cyan", "banner_purple", "banner_blue",
            "banner_brown", "banner_green", "banner_red", "banner_black", "red_x", "village_desert", "village_plains", "village_savanna",
            "village_snowy", "village_taiga", "jungle_temple", "swamp_hut", "trial_chambers");

    /** Paper CraftMapCursor.CraftType: 표식 종류 하나. 키마다 한 객체({@link org.domi.furnace.compat.paper.KeyedValueRegistry}). */
    public static final class CraftType implements MapCursor.Type, org.bukkit.craftbukkit.util.Handleable<net.minecraft.world.level.saveddata.maps.MapDecorationType> {

        private static int count;
        private final NamespacedKey key;
        private final net.minecraft.world.level.saveddata.maps.MapDecorationType mapDecorationType;
        private final String name;
        private final int ordinal;

        /** 서버 표식 종류 이름(minecraft:player) → Bukkit 종류. */
        public static MapCursor.Type fromName(String type) {
            return org.bukkit.Registry.MAP_DECORATION_TYPE.getOrThrow(NamespacedKey.fromString(type));
        }

        /** Bukkit 종류 → 서버 표식 종류 이름(minecraft:player). */
        public static String toName(MapCursor.Type type) { return type.getKey().toString(); }

        public CraftType(NamespacedKey key, net.minecraft.world.level.saveddata.maps.MapDecorationType mapDecorationType) {
            this.key = key;
            this.mapDecorationType = mapDecorationType;
            this.name = NamespacedKey.MINECRAFT.equals(key.getNamespace()) ? key.getKey().toUpperCase(Locale.ROOT) : key.toString();
            this.ordinal = count++;
        }

        @Override
        public net.minecraft.world.level.saveddata.maps.MapDecorationType getHandle() {
            if (mapDecorationType != null) return mapDecorationType;
            return (net.minecraft.world.level.saveddata.maps.MapDecorationType) org.domi.furnace.compat.nms.CraftConvert.bukkitToMinecraft(this,
                    net.minecraft.core.registries.Registries.MAP_DECORATION_TYPE, "CraftMapCursor.CraftType#getHandle");
        }

        @Override
        public NamespacedKey getKey() { return key; }

        @Override
        public byte getValue() { return (byte) NAMES.indexOf(key.getKey()); }

        @Override
        public int compareTo(MapCursor.Type other) { return ordinal - other.ordinal(); }

        @Override
        public String name() { return name; }

        @Override
        public int ordinal() { return ordinal; }

        @Override
        public String toString() { return name; }

        @Override
        public boolean equals(Object other) { return this == other || other instanceof CraftType t && key.equals(t.key); }

        @Override
        public int hashCode() { return key.hashCode(); }
    }
}
