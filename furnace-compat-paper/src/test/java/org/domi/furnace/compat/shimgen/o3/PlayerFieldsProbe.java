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
            try {
                Class<?> stats = Class.forName("net.minecraft.stats.Stats");
                Object customType = stats.getField("CUSTOM").get(null);
                Object jumpId = stats.getField("JUMP").get(null);
                Object jump = customType.getClass().getMethod("get", Object.class).invoke(customType, jumpId);
                net.minecraft.stats.ServerStatsCounter counter = FieldRedirects.get$ServerPlayer$stats(sp);
                if (counter != FieldRedirects.get$ServerPlayer$stats(sp)) out.add("stats counter must be one per player");
                net.minecraft.stats.Stat<?> jumpStat = (net.minecraft.stats.Stat<?>) jump;
                var bukkit = sp.getBukkitEntity();
                check(out, "stat start", bukkit.getStatistic(org.bukkit.Statistic.JUMP), counter.getValue(jumpStat));
                counter.setValue(sp, jumpStat, 5);
                check(out, "stat after set (server)", 5, bukkit.getStatistic(org.bukkit.Statistic.JUMP));
                check(out, "stat after set (counter)", 5, counter.getValue(jumpStat));
            } catch (ReflectiveOperationException e) {
                out.add("stats: " + e);
            }
            if (FieldRedirects.get$ServerPlayer$textFilter(sp) == null) out.add("textFilter");
            if (FieldRedirects.get$ServerPlayer$chatSession(sp) != null) out.add("chatSession");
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
