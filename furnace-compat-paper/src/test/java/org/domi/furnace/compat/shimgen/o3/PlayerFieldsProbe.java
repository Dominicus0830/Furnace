package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/** ServerPlayer 필드 리다이렉트(ServerPlayer server·camera·chatVisibility·language, MinecraftServer onlineMode·singleplayerProfile) — 전체 껍데기 로더에서({@link PlayerFieldsShimTest}). */
public final class PlayerFieldsProbe {
    private PlayerFieldsProbe() {}

    public static List<String> run() {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var tp = server.join("FieldsProbe");
            server.tick(3);
            ServerPlayer sp = ((org.bukkit.craftbukkit.entity.CraftPlayer) Compat.player(tp.player())).getHandle();
            if (FieldRedirects.get$ServerPlayer$server(sp) != MinecraftServer.getServer()) out.add("server field");
            if (FieldRedirects.get$ServerPlayer$camera(sp) != sp) out.add("camera must be the player itself when not spectating");
            check(out, "chatVisibility", "FULL", String.valueOf(FieldRedirects.get$ServerPlayer$chatVisibility(sp)));
            check(out, "onlineMode", Compat.furnace().onlineMode(), FieldRedirects.get$MinecraftServer$onlineMode(MinecraftServer.getServer()));
            check(out, "singleplayerProfile", null, FieldRedirects.get$MinecraftServer$singleplayerProfile(MinecraftServer.getServer()));
            String lang = FieldRedirects.get$ServerPlayer$language(sp);
            check(out, "language", sp.getBukkitEntity().getLocale(), lang);
        } finally {
            server.close();
        }
        return out;
    }

    private static void check(List<String> out, String what, Object expected, Object actual) {
        if (!java.util.Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }
}
