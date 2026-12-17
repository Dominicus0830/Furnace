package org.domi.furnace.compat.shimgen.o3;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.border.WorldBorder;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 경계 레벨 필드(2026-12-17) — shim 쪽. {@link BorderShellTest} 가 따로 된 로더(전체 껍데기 jar 가 앞)에 올려 부른다. 서버 경계를 옮긴 뒤
 * Paper {@code ClientboundInitializeBorderPacket(WorldBorder)}·{@code ClientboundSetBorderCenterPacket(WorldBorder)} 가 서버 값 × 차원 비율을 싣는지 본다.
 */
public final class ShimBorderProbe {
    private ShimBorderProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    static Object packet(String name, WorldBorder border) throws Throwable {
        Class<?> c = Class.forName("net.minecraft.network.protocol.game." + name, true, ShimBorderProbe.class.getClassLoader());
        return MethodHandles.publicLookup().findConstructor(c, MethodType.methodType(void.class, WorldBorder.class)).invoke(border);
    }

    static Object get(Object self, String name, Class<?> ret) throws Throwable {
        return MethodHandles.publicLookup().findVirtual(self.getClass(), name, MethodType.methodType(ret)).invoke(self);
    }

    public static List<String> run() {
        List<String> out = new ArrayList<>();
        FurnaceTestServer server = null;
        try {
            server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
            Bukkit.setServer(CraftServer.INSTANCE);
            CraftWorld w = (CraftWorld) Compat.world(server.overworld());
            ServerLevel level = w.getHandle();
            w.getWorldBorder().setCenter(120.5, -64.25);
            w.getWorldBorder().setSize(500);
            WorldBorder border = level.getWorldBorder();
            check(out, "border level", true, border.world == level);
            check(out, "standalone border has no level", null, new WorldBorder().world);
            double scale = level.dimensionType().coordinateScale();
            Object init = packet("ClientboundInitializeBorderPacket", border);
            check(out, "init center x", 120.5 * scale, get(init, "getNewCenterX", double.class));
            check(out, "init center z", -64.25 * scale, get(init, "getNewCenterZ", double.class));
            check(out, "init size", 500.0, get(init, "getNewSize", double.class));
            Object center = packet("ClientboundSetBorderCenterPacket", border);
            check(out, "center packet x", 120.5 * scale, get(center, "getNewCenterX", double.class));
            check(out, "center packet z", -64.25 * scale, get(center, "getNewCenterZ", double.class));
        } catch (Throwable t) {
            var sw = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(sw));
            out.add("threw: " + sw);
        } finally {
            if (server != null) server.close();
        }
        return out;
    }
}
