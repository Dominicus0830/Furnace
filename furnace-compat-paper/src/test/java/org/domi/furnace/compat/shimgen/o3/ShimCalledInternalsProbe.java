package org.domi.furnace.compat.shimgen.o3;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.block.CraftBrewingStand;
import org.bukkit.craftbukkit.block.CraftChest;
import org.bukkit.craftbukkit.block.CraftSign;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.inventory.CraftInventorySmithing;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.server.data.DataPackManager;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.Difficulty;
import org.domi.furnace.server.world.GameMode;
import org.domi.furnace.server.world.storage.LevelData;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;

/** 플러그인이 부르는 내부 메서드들을 켜진 서버에서 불러 본다(껍데기 로더 안). 손 클래스에 없는 이름은 리플렉션으로. */
public final class ShimCalledInternalsProbe {
    private ShimCalledInternalsProbe() {}

    private static final List<String> OUT = new ArrayList<>();

    private interface Part { void run() throws Throwable; }

    /** 한 가지가 던져도 나머지를 본다. */
    private static void part(String name, Part body) {
        try {
            body.run();
        } catch (Throwable t) {
            Throwable c = t instanceof java.lang.reflect.InvocationTargetException && t.getCause() != null ? t.getCause() : t;
            StackTraceElement[] at = c.getStackTrace();
            OUT.add(name + ": " + c + (at.length > 0 ? " @ " + at[0] : ""));
        }
    }

    private static void same(String what, Object want, Object got) { if (!Objects.equals(want, got)) OUT.add(what + ": want " + want + " got " + got); }

    private static Class<?> type(String name) throws ClassNotFoundException { return Class.forName(name); }

    private static Object stat(String owner, String name, Class<?>[] types, Object... args) throws Exception { return type(owner).getMethod(name, types).invoke(null, args); }

    private static Object call(Object target, String name) throws Exception {
        Method m = target.getClass().getMethod(name);
        m.setAccessible(true);
        return m.invoke(target);
    }

    /** 문맥 로더(Furnace 에서는 시스템 로더)로 서버 클래스를 찾기 — Paper 처럼 보여야 하고(Spigot 이름도), 없는 이름은 그대로 ClassNotFoundException. */
    private static void contextLoader() throws Exception {
        ClassLoader system = ClassLoader.getSystemClassLoader();
        // 시험의 시스템 로더에는 손 클래스가 있으므로 껍데기에만 있는 클래스로 본다(서버에서는 모든 호환 클래스가 안 보인다)
        var gui = type("net.minecraft.server.gui.MinecraftServerGui");
        same("forName", gui, org.domi.furnace.compat.nms.CraftNames.forName("net.minecraft.server.gui.ServerGUI", false, system, "Order"));
        same("loadClass", gui, org.domi.furnace.compat.nms.CraftNames.loadClass(system, "net.minecraft.server.gui.MinecraftServerGui", "Order"));
        try {
            OUT.add("a missing class was found: " + org.domi.furnace.compat.nms.CraftNames.loadClass(system, "net.minecraft.world.inventory.NoSuchMenu", "Order"));
        } catch (ClassNotFoundException expected) {
            // Paper 와 같다
        }
    }

    /** 틀린 점 목록(비면 통과). */
    public static List<String> run(String vanillaRoot) throws Exception {
        OUT.clear();
        var jar = org.domi.furnace.compat.paper.fixtures.Jars.bukkit(Files.createTempDirectory("called").resolve("order.jar"), "plugin.yml", """
                name: Order
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.OrderPlugin
                api-version: '1.20'
                """, org.domi.furnace.compat.paper.fixtures.OrderPlugin.class);
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start();
        DataPackManager packs = null;
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            Path world = Files.createTempDirectory("o3-called-internals");
            packs = DataPackManager.start(Path.of(vanillaRoot), world,
                    LevelData.create("world", 1L, true, false, GameMode.SURVIVAL, false, Difficulty.EASY, List.of("vanilla"), List.of()),
                    RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"), true, List.of("vanilla"), List.of());
            server.internals().dataPacks(packs);
            TestPlayer t = server.join("Smith");
            server.tick(3);
            server.awaitPlayersTicking();
            CraftPlayer p = (CraftPlayer) Bukkit.getPlayer(t.uuid());
            valueless();
            part("context loader", ShimCalledInternalsProbe::contextLoader);
            boolean[] ran = {false};
            t.player().scheduler().execute(() -> {
                tables(p);
                ran[0] = true;
            });
            server.tick(3);
            same("ran on the player's region", true, ran[0]);
            var at = p.getLocation().add(1, 0, 0);
            var spot = new org.domi.furnace.api.world.BlockPos(at.getBlockX(), at.getBlockY(), at.getBlockZ());
            server.onRegion(spot, () -> {
                blockStates(at);
                at.getBlock().setType(Material.SMITHING_TABLE);
                return null;
            });
            smithing(server, t, p, spot);
            reload(server, p);
            return List.copyOf(OUT);
        } finally {
            if (packs != null) packs.close();
            server.close();
        }
    }

    private static void tables(CraftPlayer p) {
        part("CraftSound", () -> {
            Class<?> event = type("net.minecraft.sounds.SoundEvent");
            Object bell = type("net.minecraft.sounds.SoundEvents").getField("ANVIL_LAND").get(null);
            same("sound", org.bukkit.Sound.BLOCK_ANVIL_LAND, stat("org.bukkit.craftbukkit.CraftSound", "getBukkit", new Class<?>[] {event}, bell));
        });
        part("CraftParticle", () -> {
            Class<?> options = type("net.minecraft.core.particles.ParticleOptions");
            for (org.bukkit.Particle kind : List.of(org.bukkit.Particle.FLAME, org.bukkit.Particle.HEART, org.bukkit.Particle.CLOUD)) {
                Object nms = stat("org.bukkit.craftbukkit.CraftParticle", "toNMS", new Class<?>[] {org.bukkit.Particle.class}, kind);
                same("particle", kind, stat("org.bukkit.craftbukkit.CraftParticle", "toBukkit", new Class<?>[] {options}, nms));
            }
            Object dust = stat("org.bukkit.craftbukkit.CraftParticle", "toNMS", new Class<?>[] {org.bukkit.Particle.class, Object.class},
                    org.bukkit.Particle.REDSTONE, new org.bukkit.Particle.DustOptions(org.bukkit.Color.fromRGB(255, 0, 0), 2F));
            same("dust", "minecraft:dust 1.00 0.00 0.00 2.00", dust.getClass().getMethod("writeToString").invoke(dust));
            Object block = stat("org.bukkit.craftbukkit.CraftParticle", "toNMS", new Class<?>[] {org.bukkit.Particle.class, Object.class},
                    org.bukkit.Particle.BLOCK_CRACK, Material.STONE.createBlockData());
            same("block particle", "minecraft:block minecraft:stone", block.getClass().getMethod("writeToString").invoke(block).toString().replace("Block{", "").replace("}", ""));
        });
        part("CraftAttributeMap", () -> {
            for (var a : org.bukkit.attribute.Attribute.values()) {
                Object nms = stat("org.bukkit.craftbukkit.attribute.CraftAttributeMap", "toMinecraft", new Class<?>[] {org.bukkit.attribute.Attribute.class}, a);
                if (nms == null) OUT.add("no attribute for " + a);
            }
            same("attribute", type("net.minecraft.world.entity.ai.attributes.Attributes").getField("MAX_HEALTH").get(null), stat(
                    "org.bukkit.craftbukkit.attribute.CraftAttributeMap", "toMinecraft", new Class<?>[] {org.bukkit.attribute.Attribute.class}, org.bukkit.attribute.Attribute.GENERIC_MAX_HEALTH));
        });
        part("CraftEnchantment", () -> same("enchantment", type("net.minecraft.world.item.enchantment.Enchantments").getField("SHARPNESS").get(null), stat(
                "org.bukkit.craftbukkit.enchantments.CraftEnchantment", "getRaw", new Class<?>[] {org.bukkit.enchantments.Enchantment.class}, org.bukkit.enchantments.Enchantment.DAMAGE_ALL)));
        part("CraftFluidCollisionMode", () -> {
            for (var m : org.bukkit.FluidCollisionMode.values()) {
                Object nms = stat("org.bukkit.craftbukkit.CraftFluidCollisionMode", "toNMS", new Class<?>[] {org.bukkit.FluidCollisionMode.class}, m);
                same("fluid mode", m == org.bukkit.FluidCollisionMode.NEVER ? "NONE" : m.name().replace("ALWAYS", "ANY"), String.valueOf(nms));
            }
        });
        part("ProxiedNativeCommandSender", () -> {
            Object source = call(p.getHandle(), "createCommandSourceStack");
            var made = (org.bukkit.command.ProxiedCommandSender) type("org.bukkit.craftbukkit.command.ProxiedNativeCommandSender")
                    .getConstructor(source.getClass(), org.bukkit.command.CommandSender.class, org.bukkit.command.CommandSender.class)
                    .newInstance(source, p, Bukkit.getConsoleSender());
            same("proxied caller", p, made.getCaller());
            same("proxied callee", Bukkit.getConsoleSender(), made.getCallee());
            same("proxied name", Bukkit.getConsoleSender().getName(), made.getName());
        });
        part("CustomHelpTopic", () -> {
            var topic = (org.bukkit.help.HelpTopic) type("org.bukkit.craftbukkit.help.CustomHelpTopic")
                    .getConstructor(String.class, String.class, String.class, String.class).newInstance("Name", "Short", "Full", "");
            same("topic", "Name", topic.getName());
            same("topic visible", true, topic.canSee(p));
        });
        part("CraftRayTraceResult", () -> {
            var hit = net.minecraft.world.phys.BlockHitResult.class.getConstructor(net.minecraft.world.phys.Vec3.class, net.minecraft.core.Direction.class, net.minecraft.core.BlockPos.class, boolean.class)
                    .newInstance(new net.minecraft.world.phys.Vec3(1.5, 65, 2.5), net.minecraft.core.Direction.UP, new net.minecraft.core.BlockPos(1, 64, 2), false);
            var r = (org.bukkit.util.RayTraceResult) stat("org.bukkit.craftbukkit.util.CraftRayTraceResult", "fromNMS",
                    new Class<?>[] {org.bukkit.World.class, net.minecraft.world.phys.HitResult.class}, p.getWorld(), hit);
            same("hit position", new org.bukkit.util.Vector(1.5, 65, 2.5), r.getHitPosition());
            same("hit face", org.bukkit.block.BlockFace.UP, r.getHitBlockFace());
        });
        part("EntityList", () -> {
            Class<?> list = type("com.destroystokyo.paper.util.maplist.EntityList");
            Object made = list.getConstructor().newInstance();
            list.getMethod("add", net.minecraft.world.entity.Entity.class).invoke(made, p.getHandle());
            Object[] raw = (Object[]) list.getMethod("getRawData").invoke(made);
            same("entity list", p.getHandle(), raw[0]);
        });
        part("dimensionTypeId", () -> same("dimension type", "minecraft:overworld", ((CraftWorld) p.getWorld()).getHandle().dimensionTypeId().location().toString()));
        part("CraftPlayerProfile", () -> {
            var game = new com.mojang.authlib.GameProfile(p.getUniqueId(), "Smith");
            game.getProperties().put("textures", new com.mojang.authlib.properties.Property("textures", "dGV4", "c2ln"));
            var bukkit = new org.bukkit.craftbukkit.profile.CraftPlayerProfile(game);
            same("profile property", "dGV4", bukkit.getProperty("textures").getValue());
            same("profile round trip", p.getUniqueId(), bukkit.buildGameProfile().getId());
            var paper = new com.destroystokyo.paper.profile.CraftPlayerProfile(p.getUniqueId(), "Smith");
            var live = com.destroystokyo.paper.profile.CraftPlayerProfile.asAuthlib(paper);
            live.getProperties().put("textures", new com.mojang.authlib.properties.Property("textures", "eA==", null));
            same("live profile", true, paper.hasProperty("textures"));
            same("same profile", live, com.destroystokyo.paper.profile.CraftPlayerProfile.asAuthlib(paper));
        });
        part("WatchdogThread", () -> {
            Class<?> dog = type("org.spigotmc.WatchdogThread");
            var instance = dog.getDeclaredField("instance");
            instance.setAccessible(true);
            var last = dog.getDeclaredField("lastTick");
            last.setAccessible(true);
            if ((long) last.get(instance.get(null)) == 0) OUT.add("lastTick is 0: WorldEdit would not call tick()");
            dog.getMethod("tick").invoke(null);
        });
    }

    /** 값이 없는 Paper 내부 필드는 클래스가 초기화돼도 null 이 아니라 표지 예외다(플러그인 코드·리플렉션 둘 다). */
    private static void valueless() {
        part("valueless Paper field", () -> {
            String owner = "com/destroystokyo/paper/io/PaperFileIOThread$Holder";   // 서버가 쓰지 않는 Paper 파일 스레드라 값이 생길 일이 없다
            var w = new org.objectweb.asm.ClassWriter(org.objectweb.asm.ClassWriter.COMPUTE_MAXS);
            w.visit(org.objectweb.asm.Opcodes.V17, org.objectweb.asm.Opcodes.ACC_PUBLIC, "called/Reads", null, "java/lang/Object", null);
            var m = w.visitMethod(org.objectweb.asm.Opcodes.ACC_PUBLIC | org.objectweb.asm.Opcodes.ACC_STATIC, "read", "()Ljava/lang/Object;", null, null);
            m.visitCode();
            m.visitFieldInsn(org.objectweb.asm.Opcodes.GETSTATIC, owner, "INSTANCE", "Lcom/destroystokyo/paper/io/PaperFileIOThread;");
            m.visitInsn(org.objectweb.asm.Opcodes.ARETURN);
            m.visitMaxs(0, 0);
            m.visitEnd();
            w.visitEnd();
            var transformer = org.domi.furnace.compat.nms.NmsClassTransformer.forJar("Called", Path.of("called.jar"), org.domi.furnace.compat.nms.NmsClassTransformer.Options.DEFAULT);
            byte[] plain = w.toByteArray(), changed = transformer.transform("called.Reads", plain);
            Class<?> made = new ClassLoader(ShimCalledInternalsProbe.class.getClassLoader()) {
                Class<?> define(byte[] b) { return defineClass("called.Reads", b, 0, b.length); }
            }.define(changed != null ? changed : plain);
            try {
                OUT.add("read a valueless field: " + made.getMethod("read").invoke(null));
            } catch (java.lang.reflect.InvocationTargetException e) {
                if (!(e.getCause() instanceof org.domi.furnace.compat.nms.UnsupportedNmsLink)) OUT.add("wrong error: " + e.getCause());
            }
            try {
                org.domi.furnace.compat.nms.NmsReflect.beforeFieldGet(type(owner.replace('/', '.')).getField("INSTANCE"), null);
                OUT.add("reflection may read a valueless field");
            } catch (org.domi.furnace.compat.nms.UnsupportedNmsCall expected) {
                // 표지 예외
            }
        });
    }

    private static void blockStates(org.bukkit.Location at) {
        part("block states", () -> {
            at.getBlock().setType(Material.CHEST);
            ((org.bukkit.block.Chest) at.getBlock().getState()).getBlockInventory().setItem(3, new org.bukkit.inventory.ItemStack(Material.DIAMOND, 5));
            var level = ((CraftWorld) at.getWorld()).getHandle();
            var pos = new net.minecraft.core.BlockPos(at.getBlockX(), at.getBlockY(), at.getBlockZ());
            var te = level.getBlockEntity(pos);
            var made = CraftChest.class.getConstructor(org.bukkit.World.class, type("net.minecraft.world.level.block.entity.ChestBlockEntity")).newInstance(at.getWorld(), te);
            same("chest type", Material.CHEST, made.getType());
            same("chest location", at.getBlock().getLocation(), made.getLocation());
            same("chest item", 5, made.getSnapshotInventory().getItem(3).getAmount());
            same("chest block entity", te, made.getTileEntity());
            same("placed block entity", te, ((CraftChest) at.getBlock().getState()).getTileEntity());
            // 월드에 놓이지 않은 블록 엔티티(플러그인이 제 것을 싼다)
            Object own = type("net.minecraft.world.level.block.entity.BrewingStandBlockEntity").getConstructor(net.minecraft.core.BlockPos.class, net.minecraft.world.level.block.state.BlockState.class)
                    .newInstance(pos, ((org.bukkit.craftbukkit.block.data.CraftBlockData) Material.BREWING_STAND.createBlockData()).getState());
            var stand = CraftBrewingStand.class.getConstructor(org.bukkit.World.class, own.getClass()).newInstance(null, own);
            same("own stand", Material.BREWING_STAND, stand.getType());
            same("own stand block entity", own, stand.getTileEntity());
            // 앞의 생성자가 남긴 것이 없다
            at.getBlock().setType(Material.OAK_SIGN);
            CraftSign sign = (CraftSign) at.getBlock().getState();
            if (sign.getTileEntity() == own) OUT.add("the adopted block entity leaked into the next state");
            if (sign.getUpdatePacket(at) == null) OUT.add("no update packet");
        });
    }

    private static void smithing(FurnaceTestServer server, TestPlayer t, CraftPlayer p, org.domi.furnace.api.world.BlockPos spot) throws Exception {
        List<String> seen = new ArrayList<>();
        Bukkit.getPluginManager().registerEvent(PrepareSmithingEvent.class, new org.bukkit.event.Listener() {}, org.bukkit.event.EventPriority.NORMAL, (l, e) -> {
            var inv = ((PrepareSmithingEvent) e).getInventory();
            var recipe = inv.getRecipe();
            seen.add(inv.getClass().getSimpleName() + " " + (recipe instanceof org.bukkit.Keyed k ? k.getKey() : null) + " " + (inv.getResult() == null ? null : inv.getResult().getType()));
        }, Bukkit.getPluginManager().getPlugin("Order"));
        server.tick(2);
        // 창을 안 연 플레이어의 보기: 인벤토리 클릭 이벤트의 getCurrentItem 이 가는 길(CraftInventoryView → CraftInventoryCrafting.getItem)
        server.onRegion(spot, () -> { part("own crafting grid", () -> {
            var view = p.getOpenInventory();
            var grid = (org.bukkit.craftbukkit.inventory.CraftInventoryCrafting) view.getTopInventory();
            view.setItem(1, new org.bukkit.inventory.ItemStack(Material.STICK, 2));
            same("grid item by view", Material.STICK, view.getItem(1).getType());
            same("grid item", 2, grid.getItem(1).getAmount());
            same("empty grid slot", true, grid.getItem(2) == null || grid.getItem(2).getType() == Material.AIR);
            view.setItem(1, null);
        }); return null; });
        t.sendPacket(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_USE_ITEM_ON, b -> {
            Types.writeVarInt(b, 0);
            b.writeLong(((long) (spot.x() & 0x3FFFFFF) << 38) | ((long) (spot.z() & 0x3FFFFFF) << 12) | (spot.y() & 0xFFF));
            Types.writeVarInt(b, 1);
            b.writeFloat(0.5F); b.writeFloat(1.0F); b.writeFloat(0.5F);
            b.writeBoolean(false);
            Types.writeVarInt(b, 1);
        });
        server.tick(3);
        server.onRegion(spot, () -> {
            part("smithing", () -> {
                ServerPlayer sp = p.getHandle();
                AbstractContainerMenu menu = FieldRedirects.get$Player$containerMenu(sp);
                menu.getSlot(0).set(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, 1));
                menu.getSlot(1).set(new ItemStack(Items.DIAMOND_SWORD, 1));
                menu.getSlot(2).set(new ItemStack(Items.NETHERITE_INGOT, 1));
                var top = p.getOpenInventory().getTopInventory();
                if (!(top instanceof CraftInventorySmithing smith)) {
                    OUT.add("window inventory is " + top.getClass());
                    return;
                }
                same("result", Material.NETHERITE_SWORD, smith.getResult().getType());
                same("recipe", "minecraft:netherite_sword_smithing", ((org.bukkit.Keyed) smith.getRecipe()).getKey().toString());
                var results = smith.getResultInventory();
                same("recipe used", "minecraft:netherite_sword_smithing", call(results.getRecipeUsed(), "getId").toString());
                same("ingredients", 3, smith.getIngredientsInventory().getContainerSize());
                results.setItem(0, new ItemStack(Items.STONE, 1));
                same("written result", Material.STONE, smith.getResult().getType());
                // 플러그인이 만든 창(Paper SmithingMenu.getBukkitView 꼴)
                var own = new CraftInventorySmithing(p.getLocation(), smith.getIngredientsInventory(), results);
                same("own result inventory", results, own.getResultInventory());
                same("own location", p.getLocation(), own.getLocation());
                same("own size", 4, own.getSize());
            });
            return null;
        });
        if (!seen.contains("CraftInventorySmithing minecraft:netherite_sword_smithing NETHERITE_SWORD")) OUT.add("prepare events: " + seen);
    }

    private static void reload(FurnaceTestServer server, CraftPlayer p) {
        int[] events = {0};
        Bukkit.getPluginManager().registerEvent(io.papermc.paper.event.server.ServerResourcesReloadedEvent.class, new org.bukkit.event.Listener() {}, org.bukkit.event.EventPriority.NORMAL,
                (l, e) -> events[0]++, Bukkit.getPluginManager().getPlugin("Order"));
        part("ReloadableServerResources", () -> {
            Object nms = net.minecraft.server.MinecraftServer.getServer();
            Object held = null;
            for (Method m : FieldRedirects.class.getMethods()) if (m.getName().equals("get$MinecraftServer$resources")) held = m.invoke(null, nms);
            var managers = (net.minecraft.server.ReloadableServerResources) call(held, "managers");
            var manager = (net.minecraft.server.packs.resources.ResourceManager) call(held, "resourceManager");
            List<?> listeners = managers.listeners();
            Class<?> resourceManager = net.minecraft.server.packs.resources.ResourceManager.class;
            java.util.concurrent.Executor direct = Runnable::run;
            // CommandAPI 꼴: 바닐라 다시 읽기 틀을 직접 돌린다
            Object instance = type("net.minecraft.server.packs.resources.SimpleReloadInstance").getMethod("create", resourceManager, List.class, java.util.concurrent.Executor.class,
                    java.util.concurrent.Executor.class, CompletableFuture.class, boolean.class)
                    .invoke(null, manager, listeners, direct, direct, CompletableFuture.completedFuture(net.minecraft.util.Unit.INSTANCE), false);
            Method done = type("net.minecraft.server.packs.resources.ReloadInstance").getMethod("done");
            var future = (CompletableFuture<?>) done.invoke(instance);
            for (int i = 0; i < 400 && !future.isDone(); i++) {
                server.tick(1);
                Thread.sleep(10);
            }
            if (!future.isDone()) OUT.add("the reload did not finish");
            else future.join();
            managers.updateRegistryTags(((CraftWorld) p.getWorld()).getHandle().registryAccess());
            server.tick(3);
            same("reload events", 0, events[0]);
        });
    }
}
