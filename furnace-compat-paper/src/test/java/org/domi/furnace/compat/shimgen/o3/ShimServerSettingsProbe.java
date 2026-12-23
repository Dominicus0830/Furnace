package org.domi.furnace.compat.shimgen.o3;

import com.mojang.authlib.GameProfile;
import java.security.KeyPair;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/** 서버 설정값 세터(MinecraftServer 의 Paper 몸통) — shim 쪽. {@link ServerSettingsShellTest} 가 따로 된 로더에서 부른다. */
public final class ShimServerSettingsProbe {
    private ShimServerSettingsProbe() {}

    private static final List<String> OUT = new ArrayList<>();

    static void check(String what, Object expected, Object actual) {
        if (!Objects.deepEquals(expected, actual)) OUT.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    private static Object call(MinecraftServer s, String name, Class<?>[] types, Object... args) throws ReflectiveOperationException {
        var m = MinecraftServer.class.getDeclaredMethod(name, types);
        m.setAccessible(true);
        return m.invoke(s, args);
    }

    private static void set(MinecraftServer s, String name, Class<?> type, Object value) throws ReflectiveOperationException {
        call(s, name, new Class<?>[] {type}, value);
    }

    private static Object get(MinecraftServer s, String name) throws ReflectiveOperationException { return call(s, name, new Class<?>[0]); }

    public static List<String> run() {
        OUT.clear();
        FurnaceTestServer server = null;
        try {
            server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
            Bukkit.setServer(CraftServer.INSTANCE);
            server.join("Someone");   // 접속 처리가 떠 있어야 로그인 설정이 있다
            MinecraftServer s = ((CraftServer) Bukkit.getServer()).getServer();

            boolean flight = Bukkit.getAllowFlight();
            set(s, "setFlightAllowed", boolean.class, !flight);
            check("flight", !flight, get(s, "isFlightAllowed"));
            check("flight through Bukkit", !flight, Bukkit.getAllowFlight());

            boolean pvp = (boolean) get(s, "isPvpAllowed");
            boolean worldPvp = Bukkit.getWorlds().get(0).getPVP();
            set(s, "setPvpAllowed", boolean.class, !pvp);
            check("pvp", !pvp, get(s, "isPvpAllowed"));
            check("the world keeps its own pvp", worldPvp, Bukkit.getWorlds().get(0).getPVP());

            boolean online = Bukkit.getOnlineMode();
            set(s, "setUsesAuthentication", boolean.class, !online);
            check("online mode", !online, get(s, "usesAuthentication"));
            check("online mode through Bukkit", !online, Bukkit.getOnlineMode());
            set(s, "setUsesAuthentication", boolean.class, online);

            boolean proxies = (boolean) get(s, "getPreventProxyConnections");
            set(s, "setPreventProxyConnections", boolean.class, !proxies);
            check("prevent proxies", !proxies, get(s, "getPreventProxyConnections"));

            set(s, "setPort", int.class, 12345);
            check("port", 12345, get(s, "getPort"));
            set(s, "setLocalIp", String.class, "10.0.0.1");
            check("ip", "10.0.0.1", get(s, "getLocalIp"));

            check("no single player", false, get(s, "isSingleplayer"));
            GameProfile owner = new GameProfile(new UUID(1L, 2L), "Owner");
            set(s, "setSingleplayerProfile", GameProfile.class, owner);
            check("single player profile", owner, get(s, "getSingleplayerProfile"));
            set(s, "setSingleplayerProfile", GameProfile.class, null);
            set(s, "setId", String.class, "id");

            KeyPair before = (KeyPair) get(s, "getKeyPair");
            check("the login key does not change by itself", before, get(s, "getKeyPair"));
            get(s, "initializeKeyPair");
            KeyPair after = (KeyPair) get(s, "getKeyPair");
            check("a new login key", true, after != null && !after.equals(before));
            check("RSA", "RSA", after.getPublic().getAlgorithm());
        } catch (Throwable t) {
            var sw = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(sw));
            OUT.add("threw: " + sw);
        } finally {
            if (server != null) server.close();
        }
        return List.copyOf(OUT);
    }
}
