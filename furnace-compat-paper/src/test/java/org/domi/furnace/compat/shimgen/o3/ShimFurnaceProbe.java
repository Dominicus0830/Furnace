package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Furnace;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 화로 태우기·굽기 필드와 연료 표(2026-12-20) — 전체 껍데기 쪽. {@link FurnaceShellTest} 가 전체 껍데기 로더에 올려 부른다.
 * NMS 화로의 litTime·litDuration·cookingProgress·cookingTotalTime(과 창 숫자 칸 dataAccess)이 서버 화로(그리고 Bukkit Furnace)와 같이 움직이는지,
 * Paper 연료 표(getFuel·getBurnDuration·isFuel)가 바닐라 값인지 본다.
 */
public final class ShimFurnaceProbe {
    private ShimFurnaceProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    /** 얇은 껍데기로 컴파일하므로 Paper 몸통 메서드는 이름·인자 수로 찾아 부른다(정적이면 self 는 클래스). */
    static Object call(Object self, String name, Object... args) throws Exception {
        boolean isStatic = self instanceof Class<?>;
        for (Class<?> c = isStatic ? (Class<?>) self : self.getClass(); c != null; c = c.getSuperclass()) {
            for (java.lang.reflect.Method m : c.getDeclaredMethods()) {
                if (!m.getName().equals(name) || m.getParameterCount() != args.length || m.isSynthetic() || m.isBridge()) continue;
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

    /** 그 칸의 region 스레드에서. */
    static void inRegion(List<String> out, World w) throws Exception {
        Class<?> abs = Class.forName("net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity");
        // 연료 표: Paper getFuel 이 짜는 바닐라 값(태울 수 없는 나무는 빠진다)
        @SuppressWarnings("unchecked") Map<Object, Integer> fuel = (Map<Object, Integer>) call(abs, "getFuel");
        check(out, "same fuel map", true, fuel == call(abs, "getFuel"));
        check(out, "coal", 1600, fuel.get(Items.COAL));
        check(out, "lava bucket", 20000, fuel.get(Items.LAVA_BUCKET));
        check(out, "oak planks", 300, fuel.get(Items.OAK_PLANKS));
        check(out, "stick", 100, fuel.get(Items.STICK));
        check(out, "crimson planks", null, fuel.get(Items.CRIMSON_PLANKS));
        check(out, "isFuel coal", true, call(abs, "isFuel", new ItemStack(Items.COAL)));
        check(out, "isFuel stone", false, call(abs, "isFuel", new ItemStack(Items.STONE)));

        org.bukkit.block.Block b = w.getBlockAt(3, 120, 3);
        b.setType(Material.FURNACE);
        Furnace f = (Furnace) b.getState();
        f.setBurnTime((short) 120);
        f.setCookTime((short) 30);
        f.setCookTimeTotal(200);
        f.update(true);

        ServerLevel level = ((CraftWorld) w).getHandle();
        Object be = level.getBlockEntity(new BlockPos(3, 120, 3));
        check(out, "burn duration coal", 1600, call(be, "getBurnDuration", new ItemStack(Items.COAL)));
        check(out, "burn duration empty", 0, call(be, "getBurnDuration", ItemStack.EMPTY));
        check(out, "isLit", true, call(be, "isLit"));
        // 창 숫자 칸: 서버 값을 읽고, 쓰면 서버·Bukkit 에 보인다
        Object data = call(Class.forName("org.domi.furnace.compat.nms.NmsFurnaceData"), "dataAccess", be);
        check(out, "same data object", true, data == call(Class.forName("org.domi.furnace.compat.nms.NmsFurnaceData"), "dataAccess", be));
        check(out, "data count", 4, call(data, "getCount"));
        check(out, "data litTime", 120, call(data, "get", 0));
        check(out, "data cookingProgress", 30, call(data, "get", 2));
        check(out, "data cookingTotalTime", 200, call(data, "get", 3));
        check(out, "data out of range", 0, call(data, "get", 4));
        call(data, "set", 2, 55);
        call(data, "set", 0, 0);
        check(out, "bukkit cook time", (short) 55, ((Furnace) b.getState()).getCookTime());
        check(out, "bukkit burn time", (short) 0, ((Furnace) b.getState()).getBurnTime());
        check(out, "not lit", false, call(be, "isLit"));
        call(data, "set", 1, 777);
        check(out, "data litDuration", 777, call(data, "get", 1));
    }
}
