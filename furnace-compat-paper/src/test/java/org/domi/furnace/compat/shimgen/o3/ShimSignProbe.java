package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 표지판 앞·뒷면 글과 밀랍(2026-12-20) — 전체 껍데기 쪽. {@link SignShellTest} 가 전체 껍데기 로더에 올려 부른다.
 * NMS {@code SignBlockEntity} 의 frontText·backText·isWaxed 가 서버 표지판(그리고 Bukkit Sign)과 같이 움직이는지, 월드 밖 표지판은 자기 내용으로 도는지 본다.
 */
public final class ShimSignProbe {
    private ShimSignProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    /** 얇은 껍데기로 컴파일하므로 Paper 몸통 메서드는 이름·인자 수로 찾아 부른다. */
    static Object call(Object self, String name, Object... args) throws Exception {
        for (Class<?> c = self.getClass(); c != null; c = c.getSuperclass()) {
            for (java.lang.reflect.Method m : c.getDeclaredMethods()) {
                if (!m.getName().equals(name) || m.getParameterCount() != args.length || m.isSynthetic() || m.isBridge()) continue;
                m.setAccessible(true);
                try {
                    return m.invoke(self, args);
                } catch (java.lang.reflect.InvocationTargetException e) {
                    throw e.getCause() instanceof Exception x ? x : new RuntimeException(e.getCause());
                }
            }
        }
        throw new NoSuchMethodException(self.getClass().getName() + "#" + name + "/" + args.length);
    }

    static String line(Object text, int i) throws Exception { return ((Component) call(text, "getMessage", i, false)).getString(); }

    @SuppressWarnings("deprecation")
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
    @SuppressWarnings("deprecation")
    static void inRegion(List<String> out, World w) throws Exception {
        {
            org.bukkit.block.Block b = w.getBlockAt(3, 120, 3);
            b.setType(Material.OAK_SIGN);
            Sign bs = (Sign) b.getState();
            bs.setLine(0, "Hello");
            bs.update(true);

            ServerLevel level = ((CraftWorld) w).getHandle();
            Object sign = level.getBlockEntity(new BlockPos(3, 120, 3));
            // 서버가 쓴 글이 보인다, 서버 값이 그대로면 같은 객체
            check(out, "front line 0", "Hello", line(call(sign, "getFrontText"), 0));
            check(out, "same front object", true, call(sign, "getFrontText") == call(sign, "getFrontText"));
            check(out, "back empty", "", line(call(sign, "getBackText"), 0));
            // NMS 로 쓴 글이 서버·Bukkit 에 보인다(바닐라 setText: 같은 객체면 거짓)
            Object next = call(call(sign, "getFrontText"), "setMessage", 1, Component.literal("World"));
            check(out, "setText changes", true, call(sign, "setText", next, true));
            check(out, "setText same object", false, call(sign, "setText", next, true));
            check(out, "bukkit sees nms line", "World", ((Sign) b.getState()).getLine(1));
            check(out, "line 0 kept", "Hello", ((Sign) b.getState()).getLine(0));
            Object back = call(call(call(sign, "getBackText"), "setColor", DyeColor.RED), "setHasGlowingText", true);
            check(out, "back color", true, call(sign, "setText", back, false));
            check(out, "bukkit back color", org.bukkit.DyeColor.RED, ((Sign) b.getState()).getSide(Side.BACK).getColor());
            check(out, "bukkit back glow", true, ((Sign) b.getState()).getSide(Side.BACK).isGlowingText());
            // 밀랍
            check(out, "not waxed", false, call(sign, "isWaxed"));
            check(out, "setWaxed", true, call(sign, "setWaxed", true));
            check(out, "setWaxed again", false, call(sign, "setWaxed", true));
            check(out, "bukkit waxed", true, ((Sign) b.getState()).isWaxed());
            // Bukkit 로 바꾼 것이 NMS 에 다시 보인다(새 객체)
            Sign again = (Sign) b.getState();
            again.setLine(2, "Third");
            again.update(true);
            check(out, "nms sees bukkit write", "Third", line(call(sign, "getFrontText"), 2));

            // 월드 밖 표지판: 저장 꼴로 돈다
            Object loose = SignBlockEntity.class.getConstructor(BlockPos.class, net.minecraft.world.level.block.state.BlockState.class)
                    .newInstance(BlockPos.ZERO, Blocks.OAK_SIGN.defaultBlockState());
            check(out, "loose empty", "", line(call(loose, "getFrontText"), 0));
            check(out, "loose set", true, call(loose, "setText", call(call(loose, "getFrontText"), "setMessage", 0, Component.literal("Loose")), true));
            check(out, "loose read back", "Loose", line(call(loose, "getFrontText"), 0));
            check(out, "loose wax", true, call(loose, "setWaxed", true));
            check(out, "loose waxed", true, call(loose, "isWaxed"));
        }
    }
}
