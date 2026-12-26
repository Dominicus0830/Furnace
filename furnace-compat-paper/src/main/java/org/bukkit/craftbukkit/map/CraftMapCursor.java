package org.bukkit.craftbukkit.map;

import java.util.Locale;
import org.bukkit.map.MapCursor;

/** 지도 표식 종류의 서버 이름(minecraft:player) ↔ Bukkit 1.20.1 {@link MapCursor.Type}(번호 = 와이어 번호). */
public final class CraftMapCursor {

    private CraftMapCursor() {}

    /** 1.20.1 표식 이름(번호 순). */
    public static final java.util.List<String> NAMES = java.util.List.of("player", "frame", "red_marker", "blue_marker", "target_x", "target_point",
            "player_off_map", "player_off_limits", "mansion", "monument", "banner_white", "banner_orange", "banner_magenta", "banner_light_blue",
            "banner_yellow", "banner_lime", "banner_pink", "banner_gray", "banner_light_gray", "banner_cyan", "banner_purple", "banner_blue",
            "banner_brown", "banner_green", "banner_red", "banner_black", "red_x");

    public static MapCursor.Type fromName(String type) {
        int i = NAMES.indexOf(type.toLowerCase(Locale.ROOT).replaceFirst("^minecraft:", ""));
        return i < 0 ? null : MapCursor.Type.byValue((byte) i);
    }

    public static String toName(MapCursor.Type type) { return "minecraft:" + NAMES.get(type.getValue()); }
}
