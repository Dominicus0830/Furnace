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
}
