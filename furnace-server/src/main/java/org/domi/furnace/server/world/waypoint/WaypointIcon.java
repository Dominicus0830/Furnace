package org.domi.furnace.server.world.waypoint;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

/** 바닐라 Waypoint.Icon: 표시 모양(에셋 이름)과 색(없으면 클라이언트가 UUID 로 정한다). 엔티티 NBT {@code locator_bar_icon}. */
@VanillaPort("net.minecraft.world.waypoints.Waypoint")
public record WaypointIcon(String style, Integer color) {

    public static final String DEFAULT_STYLE = "minecraft:default";
    public static final WaypointIcon DEFAULT = new WaypointIcon(DEFAULT_STYLE, null);

    public boolean hasData() {
        return !DEFAULT_STYLE.equals(style) || color != null;
    }

    /** 기본값이면 쓰지 않는다. */
    public void save(NbtCompound tag) {
        if (!hasData()) return;
        NbtCompound icon = new NbtCompound();
        icon.putString("style", style);
        if (color != null) icon.putInt("color", color);
        tag.putCompound("locator_bar_icon", icon);
    }

    public static WaypointIcon load(NbtCompound tag) {
        if (!(tag.tags().get("locator_bar_icon") instanceof NbtCompound icon)) return DEFAULT;
        String style = icon.getString("style");
        if (style == null || style.isEmpty()) return DEFAULT;
        return new WaypointIcon(style.indexOf(':') < 0 ? "minecraft:" + style : style,
                icon.tags().containsKey("color") ? icon.getInt("color") : null);
    }
}
