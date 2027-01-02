package org.domi.furnace.compat.shimgen.o3;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.bossevents.CustomBossEvent;
import net.minecraft.server.bossevents.CustomBossEvents;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.boss.BarColor;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * MinecraftServer.customBossEvents(서버 보스바 목록, 2026-12-18) — 전체 껍데기 로더에서({@link BossEventsShellTest}). NMS 로 만든 보스바가
 * Bukkit {@code getBossBar(키)}·서버 보스바와 같은 것인지, 값·최대·색·이름·대상이 양쪽으로 보이는지, 바닐라처럼 remove 는 맵에서만 빼는지 본다.
 */
public final class BossEventsProbe {
    private BossEventsProbe() {}

    public static List<String> run() throws Throwable {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var tp = server.join("BossProbe");
            server.tick(3);
            ServerPlayer sp = ((org.bukkit.craftbukkit.entity.CraftPlayer) Compat.player(tp.player())).getHandle();
            MinecraftServer ms = MinecraftServer.getServer();
            var events = (CustomBossEvents) MethodHandles.publicLookup()
                    .findVirtual(ms.getClass(), "getCustomBossEvents", MethodType.methodType(CustomBossEvents.class)).bindTo(ms).invoke();
            ResourceLocation id = ResourceLocation.parse("probe:bar");
            NamespacedKey key = new NamespacedKey("probe", "bar");

            var bar = (org.domi.furnace.compat.nms.NmsCustomBossEvent) events.create(id, Component.literal("Boss"));
            var bukkit = Bukkit.getBossBar(key);
            check(out, "bukkit sees the bar", "Boss", bukkit == null ? null : bukkit.getTitle());
            check(out, "same object from get", true, events.get(id) == bar);
            check(out, "ids", List.of(id), new ArrayList<>(events.getIds()));
            check(out, "events", true, events.getEvents().contains(bar));
            check(out, "starts at 0", 0.0F, bar.getProgress());

            Object keyed = MethodHandles.publicLookup()
                    .findVirtual(CustomBossEvent.class, "getBukkitEntity", MethodType.methodType(org.bukkit.boss.KeyedBossBar.class)).bindTo(bar).invoke();
            check(out, "bukkit entity is the same bar", key, ((org.bukkit.boss.KeyedBossBar) keyed).getKey());

            bar.setValue(30);
            bar.setMax(60);
            check(out, "value", 30, bar.getValue());
            check(out, "max", 60, bar.getMax());
            check(out, "progress from value/max (bukkit)", 0.5, bukkit.getProgress());

            bukkit.setColor(BarColor.RED);
            check(out, "color from bukkit", "RED", bar.getColor().name());
            Compat.furnace().serverBossBars().get("probe:bar").name(Text.text("Two"));
            check(out, "name from server", "Two", bar.getName().getString());
            check(out, "name field follows", "Two", bar.name.getString());
            Component display = (Component) MethodHandles.publicLookup().findVirtual(CustomBossEvent.class, "getDisplayName", MethodType.methodType(Component.class)).bindTo(bar).invoke();
            check(out, "display name", "[Two]", display.getString());
            check(out, "id is the server uuid", Compat.furnace().serverBossBars().get("probe:bar").uuid(), bar.getId());

            bar.addPlayer(sp);
            check(out, "players", List.of(sp), new ArrayList<>(bar.getPlayers()));
            check(out, "bukkit players", 1, bukkit.getPlayers().size());
            events.onPlayerDisconnect(sp);
            check(out, "disconnect hides", 0, bar.getPlayers().size());
            CompoundTag saved = events.save(null);
            CompoundTag own = saved.getCompoundOrEmpty("probe:bar");
            check(out, "saved value", 30, own.getInt("Value"));
            check(out, "saved max", 60, own.getInt("Max"));
            check(out, "saved color", "red", own.getString("Color"));
            check(out, "saved keeps offline target", 1, own.getListOrEmpty("Players").size());
            events.onPlayerConnect(sp);
            check(out, "connect shows again", 1, bar.getPlayers().size());

            events.remove(bar);
            check(out, "removed from map", null, events.get(id));
            check(out, "bukkit no longer finds it", null, Bukkit.getBossBar(key));
            check(out, "removed bar still shows (vanilla)", 1, bar.getPlayers().size());
            bar.removeAllPlayers();
            check(out, "removeAllPlayers", 0, bar.getPlayers().size());

            events.load(saved, null);
            var loaded = (org.domi.furnace.compat.nms.NmsCustomBossEvent) events.get(id);
            check(out, "load brings it back", 30, loaded == null ? null : loaded.getValue());
            check(out, "load name", "Two", loaded == null ? null : loaded.getName().getString());
            check(out, "load is a new bar", false, loaded == bar);
        } finally {
            server.close();
        }
        return out;
    }

    private static void check(List<String> out, String what, Object expected, Object actual) {
        if (!java.util.Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }
}
