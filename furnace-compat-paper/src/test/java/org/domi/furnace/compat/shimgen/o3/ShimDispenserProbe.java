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
        var jar = org.domi.furnace.compat.paper.fixtures.Jars.bukkit(java.nio.file.Files.createTempDirectory("dispense").resolve("order.jar"), "plugin.yml", """
                name: Order
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.OrderPlugin
                api-version: '1.20'
                """, org.domi.furnace.compat.paper.fixtures.OrderPlugin.class);
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start();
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
            pluginProjectileBehavior(server, w, registry, behavior, out);
            dispenseEvent(server, w, behavior, out);
        } finally {
            server.close();
        }
        return out;
    }

    /** 플러그인이 AbstractProjectileDispenseBehavior 를 이어 만든 동작(1.20.1 의 눈덩이 동작과 같은 꼴). */
    private static final Map<String, String> SHOOTER = Map.of("dispenseplug.Shooter", """
            package dispenseplug;
            public class Shooter extends net.minecraft.core.dispenser.AbstractProjectileDispenseBehavior {
                @Override protected net.minecraft.world.entity.projectile.Projectile getProjectile(net.minecraft.world.level.Level level, net.minecraft.core.Position at,
                        net.minecraft.world.item.ItemStack stack) {
                    var ball = new net.minecraft.world.entity.projectile.Snowball(net.minecraft.world.entity.EntityType.SNOWBALL, level);
                    ball.moveTo(at.x(), at.y(), at.z(), 0.0F, 0.0F);
                    return ball;
                }
            }
            """,
            // 얇은 틀(시험 컴파일 세계)에 없는 바닐라 모양 — 컴파일에만 쓴다
            "net.minecraft.core.dispenser.AbstractProjectileDispenseBehavior", """
            package net.minecraft.core.dispenser;
            public abstract class AbstractProjectileDispenseBehavior {
                protected abstract net.minecraft.world.entity.projectile.Projectile getProjectile(net.minecraft.world.level.Level level, net.minecraft.core.Position at,
                        net.minecraft.world.item.ItemStack stack);
            }
            """);

    /** 플러그인이 새로 만든 투사체 동작(2026-12-23): 서버 발사기에서 실제로 쏜다(CraftBlockProjectileSource 생성자를 지난다). */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void pluginProjectileBehavior(FurnaceTestServer server, World w, Map registry, Class<?> behavior, List<String> out) throws Exception {
        var jar = org.domi.furnace.compat.paper.fixtures.JarCompiler.jar(java.nio.file.Files.createTempDirectory("dispenseplug").resolve("dispenseplug.jar"),
                "name: DispensePlug\nversion: '1'\nmain: dispenseplug.Shooter\n", SHOOTER, java.util.Set.of("net.minecraft."));
        var loader = new java.net.URLClassLoader(new java.net.URL[] {jar.toUri().toURL()}, ShimDispenserProbe.class.getClassLoader());
        Object shoot = loader.loadClass("dispenseplug.Shooter").getConstructor().newInstance();
        registry.put(Items.SNOWBALL, shoot);
        server.onRegion(new org.domi.furnace.api.world.BlockPos(8, 120, 3), () -> {
            org.bukkit.block.Block b = w.getBlockAt(8, 120, 3);
            b.setType(Material.DISPENSER);
            ((Dispenser) b.getState()).getInventory().setItem(0, new ItemStack(Material.SNOWBALL, 3));
            w.getBlockAt(8, 120, 4).setType(Material.REDSTONE_BLOCK);
            return null;
        });
        server.tick(6);
        server.onRegion(new org.domi.furnace.api.world.BlockPos(8, 120, 3), () -> {
            ItemStack left = ((Dispenser) w.getBlockAt(8, 120, 3).getState()).getInventory().getItem(0);
            check(out, "projectile behavior used one snowball", 2, left == null ? 0 : left.getAmount());
            return null;
        });
        registry.remove(Items.SNOWBALL);
        loader.close();
    }

    /** 발사기 동작 안의 BlockDispenseEvent(CraftEventFactory#handleBlockDispenseEvent): 그대로면 null, 취소하면 원래 스택. */
    private static void dispenseEvent(FurnaceTestServer server, World w, Class<?> behavior, List<String> out) throws Exception {
        boolean[] cancel = {false};
        int[] seen = {0};
        org.bukkit.plugin.Plugin plugin = Bukkit.getPluginManager().getPlugin("Order");
        Bukkit.getPluginManager().registerEvent(org.bukkit.event.block.BlockDispenseEvent.class, new org.bukkit.event.Listener() {},
                org.bukkit.event.EventPriority.NORMAL, (l, e) -> {
                    seen[0]++;
                    if (cancel[0]) ((org.bukkit.event.block.BlockDispenseEvent) e).setCancelled(true);
                }, plugin);
        server.onRegion(new org.domi.furnace.api.world.BlockPos(3, 120, 3), () -> {
            try {
                Object level = ((org.bukkit.craftbukkit.CraftWorld) w).getHandle();
                Class<?> pos = Class.forName("net.minecraft.core.BlockPos");
                Object at = pos.getConstructor(int.class, int.class, int.class).newInstance(3, 120, 3);
                Object to = pos.getConstructor(int.class, int.class, int.class).newInstance(3, 120, 2);
                Class<?> sourceClass = Class.forName("net.minecraft.core.BlockSource");
                Object source = Class.forName("net.minecraft.core.BlockSourceImpl").getConstructors()[0].newInstance(level, at);
                Class<?> stackClass = net.minecraft.world.item.ItemStack.class;
                Object stack = stackClass.getConstructor(Class.forName("net.minecraft.world.level.ItemLike"), int.class).newInstance(Items.HONEYCOMB, 2);
                var handle = Class.forName("org.bukkit.craftbukkit.event.CraftEventFactory").getMethod("handleBlockDispenseEvent", sourceClass, pos, stackClass, behavior);
                check(out, "uncancelled dispense event proceeds", null, handle.invoke(null, source, to, stack, null));
                cancel[0] = true;
                check(out, "cancelled dispense event returns the stack", true, handle.invoke(null, source, to, stack, null) == stack);
                check(out, "dispense event fired", 2, seen[0]);
            } catch (Exception e) {
                out.add("dispense event: " + e + " / " + e.getCause());
            }
            return null;
        });
    }
}
