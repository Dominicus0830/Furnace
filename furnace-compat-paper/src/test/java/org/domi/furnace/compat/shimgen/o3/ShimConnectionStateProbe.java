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
        } finally {
            server.close();
        }
        return out;
    }

    static void connection(List<String> out, FurnaceTestServer server) throws Exception {
        server.join("CloseProbe");
        server.awaitPlayersTicking();
        Object listener = ((CraftPlayer) Bukkit.getPlayerExact("CloseProbe")).getHandle().connection;

        check(out, "awaiting teleport", false, (boolean) call(listener, "updateAwaitingTeleport"));
        var suggestion = new net.minecraft.network.protocol.game.ServerboundCommandSuggestionPacket(1, "/he");
        call(listener, "sendServerSuggestions", suggestion, new com.mojang.brigadier.StringReader("/he"));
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

        long now = System.nanoTime() / 1_000_000L;
        check(out, "open", true, (boolean) call(listener, "checkIfClosed", now));
        call(listener, "close");
        check(out, "closing", false, (boolean) call(listener, "checkIfClosed", now));
        call(listener, "keepConnectionAlive");
        server.tick(3);
        check(out, "still online before the timeout", true, Bukkit.getPlayerExact("CloseProbe") != null);
        call(listener, "checkIfClosed", now + 60_000L);
        for (int i = 0; i < 100 && Bukkit.getPlayerExact("CloseProbe") != null; i++) {
            server.tick(1);
            Thread.sleep(20);
        }
        check(out, "timed out", null, Bukkit.getPlayerExact("CloseProbe"));
    }
}
