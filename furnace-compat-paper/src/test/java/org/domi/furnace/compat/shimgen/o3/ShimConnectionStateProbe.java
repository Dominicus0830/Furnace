package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/** 전체 껍데기 쪽 — {@link ConnectionStateShellTest} 가 전체 껍데기 로더에 올려 부른다. */
public final class ShimConnectionStateProbe {
    private ShimConnectionStateProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) { ShimBlockComponentsProbe.check(out, what, expected, actual); }

    static Object call(Object self, String name, Object... args) throws Exception { return ShimBlockComponentsProbe.call(self, name, args); }

    public static List<String> run() throws Exception {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            ShimBlockEntityStateProbe.part(out, "connection", () -> connection(out, server));
            ShimBlockEntityStateProbe.part(out, "disconnect", () -> disconnect(out, server));
        } finally {
            server.close();
        }
        return out;
    }

    static void connection(List<String> out, FurnaceTestServer server) throws Exception {
        server.join("CloseProbe");
        server.awaitPlayersTicking();
        Object listener = ((CraftPlayer) Bukkit.getPlayerExact("CloseProbe")).getHandle().connection;

        var sign = new net.minecraft.network.protocol.game.ServerboundSignUpdatePacket(new net.minecraft.core.BlockPos(1, 80, 1), true, "a", "b", "c", "d");
        var text = new ArrayList<Object>();
        for (String line : List.of("a", "b", "c", "d")) {
            text.add(Class.forName("net.minecraft.server.network.FilteredText").getMethod("passThrough", String.class).invoke(null, line));
        }
        call(listener, "updateSignText", sign, text);
        server.tick(2);
        check(out, "still online after the requests", true, Bukkit.getPlayerExact("CloseProbe") != null);

        long t = 1_000_000L;
        int accepted = 0;
        for (int i = 0; i < 12; i++) if ((boolean) call(listener, "checkLimit", t)) accepted++;
        check(out, "first and eight more", 9, accepted);

        for (int i = 0; i < 700; i++) call(MinecraftServer.getServer().getPlayerList(), "tick");
    }

    static void disconnect(List<String> out, FurnaceTestServer server) throws Exception {
        server.join("KickProbe");
        server.awaitPlayersTicking();
        Object listener = ((CraftPlayer) Bukkit.getPlayerExact("KickProbe")).getHandle().connection;
        var reason = Class.forName("io.papermc.paper.event.player.PlayerFailMoveEvent$FailReason").getEnumConstants()[0];
        var failed = (io.papermc.paper.event.player.PlayerFailMoveEvent) call(listener, "fireFailMove", reason, 1.0, 90.0, 2.0, 0f, 0f, false);
        check(out, "fail move target", 90.0, failed.getTo().getY());
        Object connection = call(listener, "compatConnection");
        check(out, "no reason while connected", null, call(connection, "getDisconnectedReason"));
        call(listener, "disconnect", net.minecraft.network.chat.Component.literal("bye"));
        for (int i = 0; i < 100 && Bukkit.getPlayerExact("KickProbe") != null; i++) {
            server.tick(1);
            Thread.sleep(20);
        }
        check(out, "gone", null, Bukkit.getPlayerExact("KickProbe"));
        check(out, "reason after closing", true, call(connection, "getDisconnectedReason") != null);
        call(connection, "handleDisconnection");
    }
}
