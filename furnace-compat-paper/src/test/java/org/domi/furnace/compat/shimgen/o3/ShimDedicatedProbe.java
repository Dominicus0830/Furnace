package org.domi.furnace.compat.shimgen.o3;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.server.MinecraftServer;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.api.internal.Internals;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 전용 서버 설정 정답기의 shim 쪽(껍데기 로더 안). 정해 둔 server.properties 로 서버를 띄우고 Paper {@code DedicatedServer} 몸통이 보는 값을
 * "이름=값" 줄로 낸다. 껍데기 메서드는 컴파일 틀에 없어서 MethodHandles 로 부른다.
 */
public final class ShimDedicatedProbe {
    static FurnaceTestServer server;

    /** 시험이 띄우는 server.properties 줄(바닐라 기본값과 다른 값). */
    static final String[][] PROPS = {
            {"spawn-protection", "7"}, {"enable-command-block", "true"}, {"network-compression-threshold", "128"},
            {"op-permission-level", "3"}, {"function-permission-level", "4"}, {"spawn-monsters", "false"},
            {"max-tick-time", "12345"}, {"rate-limit", "17"}, {"entity-broadcast-range-percentage", "150"},
            {"hide-online-players", "true"}, {"enable-status", "false"}, {"max-world-size", "1000"},
            {"max-chained-neighbor-updates", "5000"}, {"log-ips", "false"}, {"accepts-transfers", "true"},
            {"broadcast-rcon-to-ops", "false"}, {"use-native-transport", "false"}, {"spawn-npcs", "false"},
            {"spawn-animals", "false"}, {"hardcore", "true"}, {"white-list", "false"}};

    private ShimDedicatedProbe() {}

    public static void init() throws Exception {
        var b = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class);
        for (String[] p : PROPS) b.serverProperty(p[0], p[1]);
        server = b.start();
        Bukkit.setServer(CraftServer.INSTANCE);
        server.tick(1);
    }

    public static void close() {
        if (server != null) server.close();
        server = null;
    }

    private static Object call(String name, Class<?> ret, Class<?>[] params, Object... args) throws Throwable {
        MinecraftServer s = MinecraftServer.getServer();
        return MethodHandles.publicLookup().findVirtual(s.getClass(), name, MethodType.methodType(ret, params))
                .bindTo(s).invokeWithArguments(args);
    }

    /** Paper 몸통이 내는 값들(줄마다 "이름=값"). */
    public static String values() throws Throwable {
        Class<?>[] none = {};
        StringBuilder out = new StringBuilder();
        for (String n : new String[] {"isCommandBlockEnabled", "isSpawningMonsters", "isSpawningAnimals", "areNpcsEnabled", "hidesOnlinePlayers",
                "repliesToStatus", "logIPs", "acceptsTransfers", "shouldRconBroadcast", "isEpollEnabled", "isHardcore"}) {
            out.append(n).append('=').append(call(n, boolean.class, none)).append('\n');
        }
        for (String n : new String[] {"getSpawnProtectionRadius", "getCompressionThreshold", "getOperatorUserPermissionLevel",
                "getFunctionCompilationLevel", "getRateLimitPacketsPerSecond", "getAbsoluteMaxWorldSize", "getMaxChainedNeighborUpdates"}) {
            out.append(n).append('=').append(call(n, int.class, none)).append('\n');
        }
        out.append("getMaxTickLength=").append(call("getMaxTickLength", long.class, none)).append('\n');
        out.append("getScaledTrackingDistance(64)=").append(call("getScaledTrackingDistance", int.class, new Class<?>[] {int.class}, 64)).append('\n');
        return out.toString();
    }

    /** getProperties() 객체가 값이 그대로면 같은가. */
    public static boolean sameWhileUnchanged() throws Throwable {
        Class<?> dsp = Class.forName("net.minecraft.server.dedicated.DedicatedServerProperties", false, ShimDedicatedProbe.class.getClassLoader());
        return call("getProperties", dsp, new Class<?>[0]) == call("getProperties", dsp, new Class<?>[0]);
    }

    /** NMS 로 잠수 시간·white-list 를 바꾼 뒤 서버 쪽 server.properties 값과 Paper 몸통이 보는 값. */
    public static String writes() throws Throwable {
        call("setPlayerIdleTimeout", void.class, new Class<?>[] {int.class}, 5);
        call("storeUsingWhiteList", void.class, new Class<?>[] {boolean.class}, true);
        var p = Internals.get().serverProperties();
        return "server player-idle-timeout=" + p.getProperty("player-idle-timeout") + " white-list=" + p.getProperty("white-list")
                + " | nms getPlayerIdleTimeout=" + call("getPlayerIdleTimeout", int.class, new Class<?>[0]);
    }
}
