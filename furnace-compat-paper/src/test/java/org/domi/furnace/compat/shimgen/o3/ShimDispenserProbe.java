package org.domi.furnace.compat.shimgen.o3;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.world.item.Items;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Dispenser;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 발사기 동작 표(2026-12-20) — 전체 껍데기 쪽. {@link DispenserRegistryShellTest} 가 전체 껍데기 로더에 올려 부른다.
 * DispenserBlock.DISPENSER_REGISTRY 에 플러그인이 넣은 동작이 서버 발사기에서 불리고 돌려준 스택이 그 칸에 남는지,
 * 넣지 않은 아이템은 서버 동작(던지기)이 도는지, get 이 서버 동작 감싸개를 주는지 본다.
 */
public final class ShimDispenserProbe {
    private ShimDispenserProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static List<String> run() throws Exception {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            World w = Bukkit.getWorlds().get(0);
            server.loadChunk(0, 0);
            Class<?> blockClass = Class.forName("net.minecraft.world.level.block.DispenserBlock");
            Class<?> behavior = Class.forName("net.minecraft.core.dispenser.DispenseItemBehavior");
            Map registry = (Map) blockClass.getField("DISPENSER_REGISTRY").get(null);
            AtomicInteger calls = new AtomicInteger();
            AtomicInteger slotSeen = new AtomicInteger(-2);
            Object plugin = Proxy.newProxyInstance(behavior.getClassLoader(), new Class<?>[] {behavior}, (self, m, args) -> {
                if (!m.getName().equals("dispense")) return m.isDefault() ? java.lang.reflect.InvocationHandler.invokeDefault(self, m, args) : null;
                calls.incrementAndGet();
                net.minecraft.world.item.ItemStack in = (net.minecraft.world.item.ItemStack) args[1];
                slotSeen.set(in.getCount());
                return in.getItem() == Items.ARROW ? net.minecraft.world.item.ItemStack.EMPTY : in;
            });
            Object before = registry.get(Items.ARROW);
            check(out, "get wraps a server behavior", true, before != null && behavior.isInstance(before));
            registry.put(Items.ARROW, plugin);
            check(out, "get returns the plugin behavior", true, registry.get(Items.ARROW) == plugin);
            server.onRegion(new org.domi.furnace.api.world.BlockPos(3, 120, 3), () -> {
                org.bukkit.block.Block b = w.getBlockAt(3, 120, 3);
                b.setType(Material.DISPENSER);
                ((Dispenser) b.getState()).getInventory().setItem(0, new ItemStack(Material.ARROW, 5));
                w.getBlockAt(3, 120, 4).setType(Material.REDSTONE_BLOCK);
                return null;
            });
            server.tick(8);
            check(out, "plugin behavior ran once", 1, calls.get());
            check(out, "plugin saw the stack", 5, slotSeen.get());
            server.onRegion(new org.domi.furnace.api.world.BlockPos(3, 120, 3), () -> {
                check(out, "slot holds the returned stack", Material.AIR, ((Dispenser) w.getBlockAt(3, 120, 3).getState()).getInventory().getItem(0) == null
                        ? Material.AIR : ((Dispenser) w.getBlockAt(3, 120, 3).getState()).getInventory().getItem(0).getType());
                return null;
            });
            registry.remove(Items.ARROW);
        } finally {
            server.close();
        }
        return out;
    }
}
