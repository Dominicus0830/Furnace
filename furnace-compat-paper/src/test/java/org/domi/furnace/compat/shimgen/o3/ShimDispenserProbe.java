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

    /**
     * 1.20.1 플러그인의 투사체 동작: AbstractProjectileDispenseBehavior 를 이어받아 getProjectile 만 준다(눈덩이). 컴파일 경로의 얇은 껍데기에는
     * 그 모양이 없어 플러그인 jar 처럼 바이트코드를 만들어 올린다.
     */
    private static Object snowballThrow() throws Exception {
        String base = "net/minecraft/core/dispenser/AbstractProjectileDispenseBehavior", name = "org/domi/furnace/compat/shimgen/o3/SnowballThrow";
        String level = "net/minecraft/world/level/Level", position = "net/minecraft/core/Position", snowball = "net/minecraft/world/entity/projectile/Snowball";
        var cw = new org.objectweb.asm.ClassWriter(org.objectweb.asm.ClassWriter.COMPUTE_MAXS);
        cw.visit(org.objectweb.asm.Opcodes.V21, org.objectweb.asm.Opcodes.ACC_PUBLIC, name, null, base, null);
        var init = cw.visitMethod(org.objectweb.asm.Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        init.visitCode();
        init.visitVarInsn(org.objectweb.asm.Opcodes.ALOAD, 0);
        init.visitMethodInsn(org.objectweb.asm.Opcodes.INVOKESPECIAL, base, "<init>", "()V", false);
        init.visitInsn(org.objectweb.asm.Opcodes.RETURN);
        init.visitMaxs(0, 0);
        var get = cw.visitMethod(org.objectweb.asm.Opcodes.ACC_PROTECTED, "getProjectile",
                "(L" + level + ";L" + position + ";Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/entity/projectile/Projectile;", null, null);
        get.visitCode();
        get.visitTypeInsn(org.objectweb.asm.Opcodes.NEW, snowball);
        get.visitInsn(org.objectweb.asm.Opcodes.DUP);
        get.visitVarInsn(org.objectweb.asm.Opcodes.ALOAD, 1);
        for (String axis : new String[] {"x", "y", "z"}) {
            get.visitVarInsn(org.objectweb.asm.Opcodes.ALOAD, 2);
            get.visitMethodInsn(org.objectweb.asm.Opcodes.INVOKEINTERFACE, position, axis, "()D", true);
        }
        get.visitMethodInsn(org.objectweb.asm.Opcodes.INVOKESPECIAL, snowball, "<init>", "(L" + level + ";DDD)V", false);
        get.visitInsn(org.objectweb.asm.Opcodes.ARETURN);
        get.visitMaxs(0, 0);
        cw.visitEnd();
        return java.lang.invoke.MethodHandles.lookup().defineClass(cw.toByteArray()).getConstructor().newInstance();
    }

    /** 플러그인이 새로 만든 투사체 발사 동작: 서버 발사기에서 실제로 쏜다(CraftBlockProjectileSource 생성자를 지난다). */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void pluginProjectileBehavior(FurnaceTestServer server, World w, Map registry, Class<?> behavior, List<String> out) throws Exception {
        registry.put(Items.SNOWBALL, snowballThrow());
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
                Object source = Class.forName("net.minecraft.core.BlockSourceImpl").getConstructor(level.getClass(), pos).newInstance(level, at);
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
