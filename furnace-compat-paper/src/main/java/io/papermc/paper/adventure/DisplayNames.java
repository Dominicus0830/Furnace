package io.papermc.paper.adventure;

import org.bukkit.craftbukkit.entity.CraftPlayer;

/** Paper DisplayNames: 플레이어 표시 이름의 옛 색 코드 글. Furnace 는 표시 이름을 {@code CraftPlayer#getDisplayName} 한 곳에 둔다. */
public final class DisplayNames {

    private DisplayNames() {}

    public static String getLegacy(CraftPlayer player) { return player.getDisplayName(); }

    public static String getLegacy(net.minecraft.server.level.ServerPlayer player) {
        return ((CraftPlayer) player.getBukkitEntity()).getDisplayName();
    }
}
