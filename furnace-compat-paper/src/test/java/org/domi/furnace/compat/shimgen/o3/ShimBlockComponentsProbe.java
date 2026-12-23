package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Beehive;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/** 블록 엔티티 components(2026-12-22) — 전체 껍데기 쪽. {@link BlockComponentsShellTest} 가 전체 껍데기 로더에 올려 부른다. */
public final class ShimBlockComponentsProbe {
    private ShimBlockComponentsProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    /** 얇은 껍데기로 컴파일하므로 Paper 몸통 메서드는 이름·인자 수로 찾아 부른다(정적이면 self 는 클래스). */
    static Object call(Object self, String name, Object... args) throws Exception {
        boolean isStatic = self instanceof Class<?>;
        for (Class<?> c = isStatic ? (Class<?>) self : self.getClass(); c != null; c = c.getSuperclass()) {
            for (java.lang.reflect.Method m : c.getDeclaredMethods()) {
                if (!m.getName().equals(name) || m.getParameterCount() != args.length || m.isSynthetic() || m.isBridge() || !accepts(m.getParameterTypes(), args)) continue;
                m.setAccessible(true);
                try {
                    return m.invoke(isStatic ? null : self, args);
                } catch (java.lang.reflect.InvocationTargetException e) {
                    throw e.getCause() instanceof Exception x ? x : new RuntimeException(e.getCause());
                }
            }
        }
        throw new NoSuchMethodException(self + "#" + name + "/" + args.length);
    }

    /** 인자를 받을 수 있는 메서드인가 — 이름과 개수가 같은 메서드가 여럿이면 getDeclaredMethods 순서가 실행마다 달라 형으로 골라야 한다. */
    private static boolean accepts(Class<?>[] types, Object[] args) {
        for (int i = 0; i < types.length; i++) {
            Class<?> t = java.lang.invoke.MethodType.methodType(types[i]).wrap().returnType();
            if (args[i] == null ? types[i].isPrimitive() : !t.isInstance(args[i])) return false;
        }
        return true;
    }

    public static List<String> run() throws Exception {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            World w = Bukkit.getWorlds().get(0);
            server.loadChunk(0, 0);
            server.onRegion(new org.domi.furnace.api.world.BlockPos(3, 120, 3), () -> {
                try {
                    inRegion(out, w);
                } catch (Exception e) {
                    out.add("threw " + e);
                }
                return null;
            });
            server.tick(1);
        } finally {
            server.close();
        }
        return out;
    }

    static void inRegion(List<String> out, World w) throws Exception {
        w.getBlockAt(3, 120, 3).setType(Material.CHEST);
        ServerLevel level = ((CraftWorld) w).getHandle();
        Object be = level.getBlockEntity(new BlockPos(3, 120, 3));
        Object before = call(be, "components");
        check(out, "empty at first", true, ((net.minecraft.core.component.DataComponentMap) before).keySet().isEmpty());

        // 받아 둔 컴포넌트 하나 — 서버 블록 엔티티가 가진다
        var damage = net.minecraft.core.component.DataComponents.DAMAGE;
        var map = new net.minecraft.core.component.DataComponentMap() {
            @Override @SuppressWarnings("unchecked")
            public <T> T get(net.minecraft.core.component.DataComponentType<? extends T> t) { return t == damage ? (T) Integer.valueOf(5) : null; }
            @Override public java.util.Set<net.minecraft.core.component.DataComponentType<?>> keySet() { return java.util.Set.of(damage); }
        };
        var none = new net.minecraft.core.component.DataComponentMap() {
            @Override public <T> T get(net.minecraft.core.component.DataComponentType<? extends T> t) { return null; }
            @Override public java.util.Set<net.minecraft.core.component.DataComponentType<?>> keySet() { return java.util.Set.of(); }
        };
        call(be, "setComponents", map);
        var now = (net.minecraft.core.component.DataComponentMap) call(be, "components");
        check(out, "value follows", 5, now.get(damage));
        check(out, "only the stored kind", 1, now.keySet().size());
        check(out, "server has it", true, org.domi.furnace.compat.nms.NmsChunks.bridge().blockEntityComponentsNow(
                ((net.minecraft.world.level.block.entity.BlockEntity) be).furnaceHandle()).containsKey("minecraft:damage"));

        call(be, "setComponents", none);
        check(out, "cleared", true, ((net.minecraft.core.component.DataComponentMap) call(be, "components")).keySet().isEmpty());

        // 떨어진 블록 엔티티도 받아 둔다
        Object loose = new net.minecraft.world.level.block.entity.ChestBlockEntity(new BlockPos(0, 0, 0), net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
        call(loose, "setComponents", map);
        check(out, "loose value", 5,
                ((net.minecraft.core.component.DataComponentMap) call(loose, "components")).get(damage));
    }
}
