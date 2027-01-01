package org.domi.furnace.compat;

import org.domi.furnace.api.Furnace;

/** 호환 계층이 읽는 furnace.properties 값(서버가 없거나 시험용 가짜면 기본값). */
public final class CompatSettings {
    private CompatSettings() {}

    public static String text(String key, String def) {
        var f = Furnace.serverOrNull();
        if (f == null) return def;
        try {
            return CompatInternals.of(f).paperSettings().getOrDefault(key, def);
        } catch (UnsupportedOperationException noSettings) {
            return def;
        }
    }

    public static boolean flag(String key, boolean def) {
        return Boolean.parseBoolean(text(key, Boolean.toString(def)));
    }

    /** messages.no-permission(& 색 코드)이 있으면 그 글, 비었으면 vanilla. */
    public static String noPermission(String def) {
        String raw = text("messages.no-permission", "");
        return raw.isEmpty() ? def : org.bukkit.ChatColor.translateAlternateColorCodes('&', raw.replace("\\n", "\n"));
    }
}
