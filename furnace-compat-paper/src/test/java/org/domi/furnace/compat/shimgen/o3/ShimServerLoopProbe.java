package org.domi.furnace.compat.shimgen.o3;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.server.MinecraftServer;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.internal.Internals;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 서버 틱 반복 상태 정답기의 shim 쪽(껍데기 로더 안): Paper {@code MinecraftServer} 몸통(getTickCount·isRunning·getTickTimesNanos 등)이
 * 리다이렉트한 필드로 서버 값을 내는지 "이름=값" 줄로 낸다. 껍데기 메서드는 컴파일 틀에 없어 MethodHandles 로 부른다.
 */
public final class ShimServerLoopProbe {
    static FurnaceTestServer server;

    private ShimServerLoopProbe() {}

    public static void init() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        server.tick(7);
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

    /** Paper 몸통 값과 서버 값이 같은지 줄마다 "이름=맞음/값". */
    public static String values() throws Throwable {
        Class<?>[] none = {};
        var f = Furnace.server();
        StringBuilder out = new StringBuilder();
        out.append("getTickCount=").append((int) call("getTickCount", int.class, none) == (int) f.currentTick()).append('\n');
        out.append("isRunning=").append(call("isRunning", boolean.class, none)).append('\n');
        out.append("hasStopped=").append(call("hasStopped", boolean.class, none)).append('\n');
        out.append("isStopped=").append(call("isStopped", boolean.class, none)).append('\n');
        long[] times = (long[]) call("getTickTimesNanos", long[].class, none);
        out.append("getTickTimesNanos.length=").append(times.length).append('\n');
        long sum = 0;
        for (long n : f.tickControl().tickTimesNanos()) sum += n;
        long avg = (long) call("getAverageTickTimeNanos", long.class, none);
        out.append("getAverageTickTimeNanos=").append(avg == sum / Math.min(100, Math.max(f.currentTick(), 1))).append('\n');
        float smoothed = (float) call("getCurrentSmoothedTickTime", float.class, none);
        out.append("getCurrentSmoothedTickTime=").append(smoothed == (float) f.tickControl().averageTickNanos() / 1_000_000.0F).append('\n');
        out.append("getRunningThread=").append(call("getRunningThread", Thread.class, none) == Internals.get().serverThread()).append('\n');
        out.append("isShutdown=").append(call("isShutdown", boolean.class, none)).append('\n');
        out.append("getNextTickTime=").append((long) call("getNextTickTime", long.class, none) == Internals.get().nextTickNanos()).append('\n');
        return out.toString();
    }

    /** NMS setEnforceWhitelist 가 Bukkit 설정에 들어가고 isEnforceWhitelist 가 그 값을 읽는가. */
    public static String whitelist() throws Throwable {
        boolean before = (boolean) call("isEnforceWhitelist", boolean.class, new Class<?>[0]);
        call("setEnforceWhitelist", void.class, new Class<?>[] {boolean.class}, !before);
        boolean bukkit = Bukkit.isWhitelistEnforced();
        boolean after = (boolean) call("isEnforceWhitelist", boolean.class, new Class<?>[0]);
        call("setEnforceWhitelist", void.class, new Class<?>[] {boolean.class}, before);
        return "flip bukkit=" + (bukkit == !before) + " nms=" + (after == !before);
    }

    /** Paper getCommandStorage 가 서버 명령 저장소를 보는가: NMS 로 넣은 값을 /data 가 고치고, 그 결과를 NMS 로 다시 읽는다. */
    public static String storage() throws Throwable {
        var cs = (net.minecraft.world.level.storage.CommandStorage) call("getCommandStorage", net.minecraft.world.level.storage.CommandStorage.class, new Class<?>[0]);
        var id = net.minecraft.resources.ResourceLocation.parse("furnace:probe");
        var tag = new net.minecraft.nbt.CompoundTag();
        tag.putInt("x", 5);
        cs.set(id, tag);
        boolean server = Internals.get().commandStorageGet("furnace:probe").toString().contains("x");
        boolean cmd = Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "data modify storage furnace:probe y set value 3b");
        server(1);
        var back = cs.get(id);
        boolean keys = cs.keys().anyMatch(id::equals);
        return "x=" + back.getInt("x") + " y=" + back.getByte("y") + " server=" + server + " cmd=" + cmd + " keys=" + keys
                + " same=" + (cs == call("getCommandStorage", net.minecraft.world.level.storage.CommandStorage.class, new Class<?>[0]));
    }

    private static void server(int ticks) { server.tick(ticks); }
}
