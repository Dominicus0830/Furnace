package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

public final class ShimDemandProbe {
    private ShimDemandProbe() {}

    public static List<String> run() {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var tp = server.join("DemandProbe");
            server.tick(3);
            ServerPlayer sp = ((org.bukkit.craftbukkit.entity.CraftPlayer) Compat.player(tp.player())).getHandle();
            sp.getBukkitEntity().getWorld().setStorm(true);
            server.tick(60);   // 비 세기가 오른다(틱마다 0.01)
            int border = tp.received(PacketTypes.Clientbound.INITIALIZE_BORDER).size();
            int time = tp.received(PacketTypes.Clientbound.SET_TIME).size();
            int spawn = tp.received(PacketTypes.Clientbound.SET_DEFAULT_SPAWN_POSITION).size();
            int events = tp.received(PacketTypes.Clientbound.GAME_EVENT).size();
            Object list = MinecraftServer.class.getMethod("getPlayerList").invoke(MinecraftServer.getServer());
            var level = sp.serverLevel();
            var send = list.getClass().getMethod("sendLevelInfo", ServerPlayer.class, level.getClass());
            var at = new org.domi.furnace.api.world.BlockPos(sp.getBukkitEntity().getLocation().getBlockX(), sp.getBukkitEntity().getLocation().getBlockY(), sp.getBukkitEntity().getLocation().getBlockZ());
            server.onRegion(at, () -> {
                try {
                    send.invoke(list, sp, level);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
                return null;
            });
            server.tick(1);
            if (tp.received(PacketTypes.Clientbound.INITIALIZE_BORDER).size() <= border) out.add("no border packet");
            if (tp.received(PacketTypes.Clientbound.SET_TIME).size() <= time) out.add("no time packet");
            if (tp.received(PacketTypes.Clientbound.SET_DEFAULT_SPAWN_POSITION).size() <= spawn) out.add("no spawn packet");
            var got = tp.received(PacketTypes.Clientbound.GAME_EVENT);
            if (got.size() <= events) out.add("no game event packet");
            definitions(out);
            java.lang.reflect.Method tick = sp.connection.getClass().getMethod("tick");
            server.onRegion(at, () -> {
                try {
                    tick.invoke(sp.connection);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
                return null;
            });
        } catch (Throwable e) {
            Throwable c = e;
            while (c.getCause() != null) c = c.getCause();
            out.add(e + " / " + c + " at " + java.util.Arrays.toString(java.util.Arrays.copyOf(c.getStackTrace(), 6)));
        } finally {
            server.close();
        }
        return out;
    }

    /** 아이템·블록 정의에서 오는 읽기 값(전체 껍데기의 Paper 몸통이 읽는 칸). */
    private static void definitions(List<String> out) throws Exception {
        Object wolf = item("WOLF_ARMOR"), egg = item("COW_SPAWN_EGG");
        check(out, "armor body", "CANINE", wolf.getClass().getMethod("getBodyType").invoke(wolf).toString());
        var byId = egg.getClass().getMethod("byId", Class.forName("net.minecraft.world.entity.EntityType"));
        Object cow = Class.forName("net.minecraft.world.entity.EntityType").getField("COW").get(null);
        check(out, "spawn egg by type", egg, byId.invoke(null, cow));
        check(out, "minecart type", "HOPPER", org.domi.furnace.compat.nms.NmsItemFields.minecartType((net.minecraft.world.item.Item) item("HOPPER_MINECART")).toString());
        check(out, "banner tag", "minecraft:pattern_item/flower",
                org.domi.furnace.compat.nms.NmsItemFields.bannerPattern((net.minecraft.world.item.Item) item("FLOWER_BANNER_PATTERN")).location().toString());
        // 명령 인자의 예시 목록(Paper 정적 초기화의 문자열 상수)
        for (String arg : new String[] {"UuidArgument", "coordinates.Vec3Argument", "TeamArgument"}) {
            var type = Class.forName("net.minecraft.commands.arguments." + arg);
            var field = type.getDeclaredField("EXAMPLES");
            field.setAccessible(true);
            check(out, arg + " examples", false, field.get(null) == null || ((java.util.Collection<?>) field.get(null)).isEmpty());
        }
    }

    private static Object item(String name) throws Exception { return Class.forName("net.minecraft.world.item.Items").getField(name).get(null); }

    private static void check(List<String> out, String what, Object want, Object got) {
        if (!java.util.Objects.equals(want, got)) out.add(what + ": expected " + want + " but was " + got);
    }
}
