package org.domi.furnace.compat.shimgen.o3;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.server.data.DataPackManager;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.Difficulty;
import org.domi.furnace.server.world.GameMode;
import org.domi.furnace.server.world.storage.LevelData;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;

/** 서버가 연 석재 절단기의 레시피 목록과 거래 창의 거래 목록·지불 칸 옮기기(껍데기 로더 안). */
public final class ShimMenuInnerProbe {
    private ShimMenuInnerProbe() {}

    /** 틀린 점 목록(비면 통과). */
    public static List<String> run(String vanillaRoot) throws Exception {
        List<String> out = new ArrayList<>();
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        DataPackManager packs = null;
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            Path world = Files.createTempDirectory("o3-menu-inner");
            packs = DataPackManager.start(Path.of(vanillaRoot), world,
                    LevelData.create("world", 1L, true, false, GameMode.SURVIVAL, false, Difficulty.EASY, List.of("vanilla"), List.of()),
                    RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"), true, List.of("vanilla"), List.of());
            server.internals().dataPacks(packs);
            TestPlayer t = server.join("Cutter");
            server.tick(3);
            CraftPlayer p = (CraftPlayer) Bukkit.getPlayer(t.uuid());
            ServerPlayer sp = p.getHandle();
            var at = p.getLocation().add(1, 0, 0);
            var spot = new org.domi.furnace.api.world.BlockPos(at.getBlockX(), at.getBlockY(), at.getBlockZ());
            server.onRegion(spot, () -> {
                at.getBlock().setType(Material.STONECUTTER);
                return null;
            });
            server.tick(2);
            t.sendPacket(0x38, b -> {
                Types.writeVarInt(b, 0);
                b.writeLong(((long) (spot.x() & 0x3FFFFFF) << 38) | ((long) (spot.z() & 0x3FFFFFF) << 12) | (spot.y() & 0xFFF));
                Types.writeVarInt(b, 1);
                b.writeFloat(0.5F); b.writeFloat(1.0F); b.writeFloat(0.5F);
                b.writeBoolean(false);
                Types.writeVarInt(b, 1);
            });
            server.tick(3);
            server.onRegion(spot, () -> {
                try {
                    AbstractContainerMenu menu = FieldRedirects.get$Player$containerMenu(sp);
                    menu.getSlot(0).set(new ItemStack(Items.STONE, 4));
                    @SuppressWarnings("unchecked")
                    List<Object> recipes = (List<Object>) call(menu, "getRecipes");
                    if (recipes.size() < 3) out.add("stone recipes: " + recipes.size());
                    if (recipes != call(menu, "getRecipes")) out.add("getRecipes gave another list object");
                    Object manager = call(sp.level(), "getRecipeManager");
                    var byKey = manager.getClass().getMethod("byKey", net.minecraft.resources.ResourceLocation.class);
                    Object first = recipes.get(0);
                    Object looked = ((java.util.Optional<?>) byKey.invoke(manager, call(first, "id"))).orElseThrow();
                    if (looked != first) out.add("recipe element is not the manager's object");
                    Object second = recipes.get(1);
                    int before = recipes.size();
                    recipes.remove(0);
                    if (recipes.size() != before - 1 || recipes.get(0) != second) out.add("remove did not reach the window: " + recipes.size());
                    if (!(boolean) menu.getClass().getMethod("clickMenuButton", net.minecraft.world.entity.player.Player.class, int.class).invoke(menu, sp, 0)) {
                        out.add("button refused");
                    }
                    if (menu.getSlot(1).getItem().isEmpty()) out.add("no result after the button");
                    recipes.clear();
                    if (!recipes.isEmpty()) out.add("clear left " + recipes.size());
                    return null;
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            });
            server.onRegion(spot, () -> {
                AbstractContainerMenu menu = FieldRedirects.get$Player$containerMenu(sp);
                List<String> log = new ArrayList<>();
                var listener = recorder(log);
                menu.addSlotListener(listener);
                log.clear();
                menu.getSlot(0).set(new ItemStack(Items.DIRT, 2));
                menu.broadcastChanges();
                if (!log.contains("slot 0 " + Items.DIRT + " 2")) out.add("server listener missed the change: " + log);
                menu.removeSlotListener(listener);
                log.clear();
                menu.getSlot(0).set(new ItemStack(Items.STONE, 1));
                menu.broadcastChanges();
                if (!log.isEmpty()) out.add("removed listener still called: " + log);
                menu.setSynchronizer(synchronizer(log));
                if (!log.contains("initial " + menu.slots.size())) out.add("server synchronizer got no initial data: " + log);
                log.clear();
                menu.getSlot(0).set(new ItemStack(Items.DIRT, 3));
                menu.broadcastChanges();
                if (!log.contains("sync 0 " + Items.DIRT + " 3")) out.add("server synchronizer missed the change: " + log);
                menu.setSynchronizer(null);
                plugin(out);
                factories(sp, out);
                views(sp, out);
                return null;
            });
            p.closeInventory();
            server.tick(2);
            org.bukkit.inventory.Merchant merchant = Bukkit.createMerchant("t");
            var trade = new org.bukkit.inventory.MerchantRecipe(new org.bukkit.inventory.ItemStack(Material.DIAMOND), 9);
            trade.addIngredient(new org.bukkit.inventory.ItemStack(Material.EMERALD, 3));
            merchant.setRecipes(List.of(trade));
            server.onRegion(spot, () -> p.openMerchant(merchant, true));
            server.tick(3);
            server.onRegion(spot, () -> {
                try {
                    AbstractContainerMenu menu = FieldRedirects.get$Player$containerMenu(sp);
                    Object merchantView = call(menu, "getBukkitView");
                    if (!(merchantView instanceof org.bukkit.inventory.view.MerchantView)) out.add("merchant view: " + merchantView);
                    Object offers = call(menu, "getOffers");
                    if (offers != call(menu, "getOffers")) out.add("getOffers gave another list object");
                    if (((List<?>) offers).size() != 1) out.add("offers: " + ((List<?>) offers).size());
                    Object offer = ((List<?>) offers).get(0);
                    offer.getClass().getField("specialPriceDiff").setInt(offer, 2);
                    call(menu, "getOffers");
                    if (merchant.getRecipe(0).getSpecialPrice() != 2) out.add("edited offer did not reach the merchant: " + merchant.getRecipe(0).getSpecialPrice());
                    p.getInventory().setItem(0, new org.bukkit.inventory.ItemStack(Material.EMERALD, 10));
                    var cost = offer.getClass().getMethod("getItemCostA").invoke(offer);
                    var move = menu.getClass().getDeclaredMethod("moveFromInventoryToPaymentSlot", int.class, Class.forName("net.minecraft.world.item.trading.ItemCost"));
                    move.setAccessible(true);
                    move.invoke(menu, 0, cost);
                    if (menu.getSlot(0).getItem().getCount() != 10 || p.getInventory().getItem(0) != null) {
                        out.add("payment slot " + menu.getSlot(0).getItem().getCount() + ", inventory " + p.getInventory().getItem(0));
                    }
                    return null;
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            });
            p.closeInventory();
            server.tick(2);
            server.onRegion(spot, () -> {
                try {
                    var made = (AbstractContainerMenu) Class.forName("net.minecraft.world.inventory.CrafterMenu")
                            .getConstructor(int.class, net.minecraft.world.entity.player.Inventory.class).newInstance(91, sp.getInventory());
                    on(made, "setSlotState", 3, false);
                    if (!(boolean) on(made, "isSlotDisabled", 3) || (boolean) on(made, "isSlotDisabled", 4) || (boolean) call(made, "isPowered")) out.add("plugin crafter state");
                    Object box = call(made, "getContainer");
                    if (box != made.getSlot(0).container) out.add("plugin crafter container: " + box);
                } catch (Throwable e) {
                    out.add("plugin crafter: " + trace(e));
                }
                at.getBlock().setType(Material.CRAFTER);
                return null;
            });
            server.tick(2);
            t.sendPacket(0x38, b -> {
                Types.writeVarInt(b, 0);
                b.writeLong(((long) (spot.x() & 0x3FFFFFF) << 38) | ((long) (spot.z() & 0x3FFFFFF) << 12) | (spot.y() & 0xFFF));
                Types.writeVarInt(b, 1);
                b.writeFloat(0.5F); b.writeFloat(1.0F); b.writeFloat(0.5F);
                b.writeBoolean(false);
                Types.writeVarInt(b, 2);
            });
            server.tick(3);
            server.onRegion(spot, () -> {
                try {
                    AbstractContainerMenu menu = FieldRedirects.get$Player$containerMenu(sp);
                    on(menu, "setSlotState", 2, false);
                    if (!(boolean) on(menu, "isSlotDisabled", 2) || (boolean) call(menu, "isPowered")) out.add("server crafter state");
                    if (call(menu, "getContainer") != menu.getSlot(0).container) out.add("server crafter container");
                    menu.getSlot(0).set(new ItemStack(Items.OAK_LOG, 1));
                    var pos = new net.minecraft.core.BlockPos(spot.x(), spot.y(), spot.z());
                    Object entity = on(sp.level(), "getBlockEntity", pos);
                    AbstractContainerMenu second = (AbstractContainerMenu) on(entity, "createMenu", 93, sp.getInventory(), sp);
                    if (second.getSlot(45).getItem().getItem() != Items.OAK_PLANKS) out.add("block crafter preview: " + second.getSlot(45).getItem());
                    on(second, "setSlotState", 5, false);
                    if (!(boolean) on(menu, "isSlotDisabled", 5)) out.add("locked slot did not reach the block");
                } catch (Throwable e) {
                    out.add("server crafter: " + trace(e));
                }
                return null;
            });
            p.closeInventory();
            server.tick(2);
            server.onRegion(spot, () -> {
                at.getBlock().setType(Material.SMITHING_TABLE);
                return null;
            });
            server.tick(2);
            t.sendPacket(0x38, b -> {
                Types.writeVarInt(b, 0);
                b.writeLong(((long) (spot.x() & 0x3FFFFFF) << 38) | ((long) (spot.z() & 0x3FFFFFF) << 12) | (spot.y() & 0xFFF));
                Types.writeVarInt(b, 1);
                b.writeFloat(0.5F); b.writeFloat(1.0F); b.writeFloat(0.5F);
                b.writeBoolean(false);
                Types.writeVarInt(b, 3);
            });
            server.tick(3);
            server.onRegion(spot, () -> {
                try {
                    var view = (org.bukkit.inventory.InventoryView) call(FieldRedirects.get$Player$containerMenu(sp), "getBukkitView");
                    if (view.getTopInventory().getType() != org.bukkit.event.inventory.InventoryType.SMITHING) out.add("smithing view: " + view.getTopInventory().getType());
                } catch (Throwable e) {
                    out.add("smithing view: " + trace(e.getCause() == null ? e : e.getCause()));
                }
                return null;
            });
            p.closeInventory();
            server.tick(2);
            sculk(server, sp, spot, at, out);
            values(sp, spot, server, out);
            t.close();
        } finally {
            if (packs != null) packs.close();
            server.close();
        }
        return out;
    }

    /** 바닐라 창 종류마다 MenuType#create. 대장장이 작업대는 플러그인 창이 없어 까닭을 적어 거절된다. */
    private static void factories(ServerPlayer sp, List<String> out) {
        try {
            Class<?> type = Class.forName("net.minecraft.world.inventory.MenuType");
            int id = 100;
            for (var f : type.getFields()) {
                if (f.getType() != type) continue;
                Object value = f.get(null);
                try {
                    var menu = (AbstractContainerMenu) on(value, "create", id++, sp.getInventory());
                    if (menu.slots.isEmpty()) out.add("create " + f.getName() + ": slots " + menu.slots.size());
                    if (f.getName().equals("ANVIL")) {
                        var make = Class.forName("net.minecraft.world.inventory.ItemCombinerMenu").getDeclaredMethod("createContainer", int.class);
                        make.setAccessible(true);
                        Object box = make.invoke(menu, 2);
                        if ((int) call(box, "getContainerSize") != 2) out.add("createContainer size");
                        call(box, "setChanged");
                    }
                } catch (Exception e) {
                    Throwable c = e.getCause() == null ? e : e.getCause();
                    if (!f.getName().equals("SMITHING")) out.add("create " + f.getName() + ": " + c);
                }
            }
        } catch (Exception e) {
            out.add("factories: " + trace(e));
        }
    }

    /** 갑옷 기본 속성, 울타리 가림 모양, 뒤집기 이름. */
    private static void values(ServerPlayer sp, org.domi.furnace.api.world.BlockPos spot, FurnaceTestServer server, List<String> out) {
        server.onRegion(spot, () -> {
            try {
                String armor = String.valueOf(call(Items.NETHERITE_CHESTPLATE, "getDefaultAttributeModifiers"));
                for (String part : new String[] {"armor.chestplate", "amount=8.0", "amount=3.0", "amount=0.1"}) {
                    if (!armor.contains(part)) out.add("netherite chestplate modifiers miss " + part + ": " + armor);
                }
                Class<?> blocks = Class.forName("net.minecraft.world.level.block.Blocks");
                Object fence = blocks.getField("OAK_FENCE").get(null);
                var get = fence.getClass().getDeclaredMethod("getOcclusionShape", net.minecraft.world.level.block.state.BlockState.class,
                        Class.forName("net.minecraft.world.level.BlockGetter"), net.minecraft.core.BlockPos.class);
                get.setAccessible(true);
                Object shape = get.invoke(fence, call(fence, "defaultBlockState"), sp.level(), new net.minecraft.core.BlockPos(0, 64, 0));
                if (shape == null || (boolean) call(shape, "isEmpty")) out.add("fence occlusion shape: " + shape);
                Object mirror = Class.forName("net.minecraft.world.level.block.Mirror").getField("LEFT_RIGHT").get(null);
                String symbol = String.valueOf(call(mirror, "symbol"));
                if (!symbol.contains("mirror.left_right")) out.add("mirror symbol: " + symbol);
            } catch (Throwable e) {
                out.add("values: " + trace(e.getCause() == null ? e : e.getCause()));
            }
            return null;
        });
    }

    /** 스컬크 촉매: 듣는 객체는 늘 같고, 덩어리는 서버 것이며, 서버 틱이 같은 객체를 고친다. 월드 밖 촉매는 덩어리를 제 저장 꼴로 오간다. */
    private static void sculk(FurnaceTestServer server, ServerPlayer sp, org.domi.furnace.api.world.BlockPos spot, org.bukkit.Location at, List<String> out) {
        Object[] held = new Object[2];
        var pos = new net.minecraft.core.BlockPos(spot.x(), spot.y(), spot.z());
        server.onRegion(spot, () -> {
            at.getBlock().setType(Material.SCULK_CATALYST);
            at.clone().add(0, -1, 0).getBlock().setType(Material.DIRT);
            return null;
        });
        server.tick(2);
        server.onRegion(spot, () -> {
            try {
                Object be = on(sp.level(), "getBlockEntity", pos);
                Object listener = call(be, "getListener");
                if (listener != call(be, "getListener")) out.add("listener is not the same object");
                Object spreader = call(listener, "getSculkSpreader");
                on(spreader, "addCursors", new net.minecraft.core.BlockPos(spot.x(), spot.y() - 1, spot.z()), 100);
                List<?> cursors = (List<?>) call(spreader, "getCursors");
                if (cursors.size() != 1) out.add("cursors after add: " + cursors.size());
                Object cursor = cursors.get(0);
                if (cursor != ((List<?>) call(spreader, "getCursors")).get(0)) out.add("cursor is not the same object");
                if ((int) call(cursor, "getCharge") != 100) out.add("charge: " + call(cursor, "getCharge"));
                held[0] = spreader;
                held[1] = cursor;
            } catch (Throwable e) {
                out.add("sculk: " + trace(e.getCause() == null ? e : e.getCause()));
            }
            return null;
        });
        if (held[1] == null) return;
        server.tick(4);
        server.onRegion(spot, () -> {
            try {
                List<?> cursors = (List<?>) call(held[0], "getCursors");
                if (!cursors.isEmpty() && cursors.get(0) != held[1]) out.add("cursor object changed after ticks");
                Object be = on(sp.level(), "getBlockEntity", pos);
                Class<?> catalyst = be.getClass();
                for (var m : catalyst.getMethods()) if (m.getName().equals("serverTick")) m.invoke(null, sp.level(), pos, call(be, "getBlockState"), be);
                call(held[0], "clear");
                if (!((List<?>) call(held[0], "getCursors")).isEmpty()) out.add("clear did not reach the server");

                Object loose = catalyst.getConstructor(net.minecraft.core.BlockPos.class, net.minecraft.world.level.block.state.BlockState.class)
                        .newInstance(new net.minecraft.core.BlockPos(spot.x() + 50, spot.y(), spot.z()), call(be, "getBlockState"));
                Object spreader = call(call(loose, "getListener"), "getSculkSpreader");
                // addCursors 는 Paper 도 월드 없는 촉매에서 던진다(이벤트의 블록) — 목록에 바로 넣는다
                @SuppressWarnings("unchecked")
                List<Object> own = (List<Object>) call(spreader, "getCursors");
                own.add(Class.forName("net.minecraft.world.level.block.SculkSpreader$ChargeCursor")
                        .getConstructor(net.minecraft.core.BlockPos.class, int.class).newInstance(new net.minecraft.core.BlockPos(1, 2, 3), 40));
                if (((List<?>) call(spreader, "getCursors")).size() != 1) out.add("loose cursors: " + call(spreader, "getCursors"));
                Object saved = on(loose, "saveCustomOnly", call(sp.level(), "registryAccess"));
                if (!String.valueOf(saved).contains("cursors")) out.add("loose save has no cursors: " + saved);
            } catch (Throwable e) {
                out.add("sculk ticks: " + trace(e.getCause() == null ? e : e.getCause()));
            }
            return null;
        });
    }

    /** 창의 Bukkit 보기: 인벤토리 창, 플러그인이 만든 상자(한 칸짜리·큰 상자). */
    private static void views(ServerPlayer sp, List<String> out) {
        try {
            var type = Class.forName("net.minecraft.world.inventory.MenuType");
            var chest = (AbstractContainerMenu) on(type.getField("GENERIC_9x3").get(null), "create", 140, sp.getInventory());
            var view = (org.bukkit.inventory.InventoryView) call(chest, "getBukkitView");
            if (view.getTopInventory().getSize() != 27) out.add("chest view size: " + view.getTopInventory().getSize());
            var box = Class.forName("net.minecraft.world.CompoundContainer").getConstructor(net.minecraft.world.Container.class, net.minecraft.world.Container.class)
                    .newInstance(new net.minecraft.world.SimpleContainer(27), new net.minecraft.world.SimpleContainer(27));
            var six = (AbstractContainerMenu) Class.forName("net.minecraft.world.inventory.ChestMenu")
                    .getMethod("sixRows", int.class, net.minecraft.world.entity.player.Inventory.class, net.minecraft.world.Container.class)
                    .invoke(null, 141, sp.getInventory(), box);
            var large = (org.bukkit.inventory.InventoryView) call(six, "getBukkitView");
            if (large.getTopInventory().getSize() != 54 || !(large.getTopInventory() instanceof org.bukkit.inventory.DoubleChestInventory)) {
                out.add("double chest view: " + large.getTopInventory());
            }
            var inventoryMenu = FieldRedirects.get$Player$inventoryMenu(sp);
            var mine = (org.bukkit.inventory.InventoryView) call(inventoryMenu, "getBukkitView");
            if (mine == null) out.add("no inventory view");
        } catch (Throwable e) {
            out.add("views: " + trace(e.getCause() == null ? e : e.getCause()));
        }
    }

    /** 플러그인이 만든(서버 창이 없는) 창: 듣는 이·보내는 이·transferState 를 이 객체가 가진다. */
    private static void plugin(List<String> out) {
        var box = new net.minecraft.world.SimpleContainer(3);
        PluginWindow a = new PluginWindow(box);
        List<String> log = new ArrayList<>();
        a.addSlotListener(recorder(log));
        log.clear();
        box.setItem(1, new ItemStack(Items.STONE, 5));
        a.broadcastChanges();
        if (!log.equals(List.of("slot 1 " + Items.STONE + " 5"))) out.add("plugin listener: " + log);
        log.clear();
        a.setSynchronizer(synchronizer(log));
        if (!log.equals(List.of("initial 3"))) out.add("plugin initial data: " + log);
        log.clear();
        box.setItem(2, new ItemStack(Items.DIRT, 2));
        a.broadcastChanges();
        if (!log.equals(List.of("slot 2 " + Items.DIRT + " 2", "sync 2 " + Items.DIRT + " 2"))) out.add("plugin change: " + log);
        PluginWindow b = new PluginWindow(box);
        b.transferState(a);
        log.clear();
        b.addSlotListener(recorder(log));
        if (!log.isEmpty()) out.add("transferState did not carry the last values: " + log);
        b.initializeContents(7, List.of(new ItemStack(Items.DIRT, 1)), new ItemStack(Items.STONE, 2));
        if (box.getItem(0).getCount() != 1 || b.getCarried().getCount() != 2) out.add("initializeContents: " + box.getItem(0) + " " + b.getCarried());
    }

    private static final class PluginWindow extends AbstractContainerMenu {
        PluginWindow(net.minecraft.world.Container box) {
            super(null, 77);
            for (int i = 0; i < 3; i++) addSlot(new net.minecraft.world.inventory.Slot(box, i, 0, 0));
        }

        @Override
        public ItemStack quickMoveStack(net.minecraft.world.entity.player.Player player, int slot) { return ItemStack.EMPTY; }

        @Override
        public boolean stillValid(net.minecraft.world.entity.player.Player player) { return true; }
    }

    private static net.minecraft.world.inventory.ContainerListener recorder(List<String> log) {
        return new net.minecraft.world.inventory.ContainerListener() {
            @Override
            public void slotChanged(AbstractContainerMenu menu, int slot, ItemStack stack) {
                log.add("slot " + slot + " " + stack.getItem() + " " + stack.getCount());
            }

            @Override
            public void dataChanged(AbstractContainerMenu menu, int id, int value) { log.add("data " + id + " " + value); }
        };
    }

    private static net.minecraft.world.inventory.ContainerSynchronizer synchronizer(List<String> log) {
        return new net.minecraft.world.inventory.ContainerSynchronizer() {
            @Override
            public void sendInitialData(AbstractContainerMenu menu, net.minecraft.core.NonNullList<ItemStack> stacks, ItemStack carried, int[] data) {
                log.add("initial " + stacks.size());
            }

            @Override
            public void sendSlotChange(AbstractContainerMenu menu, int slot, ItemStack stack) {
                log.add("sync " + slot + " " + stack.getItem() + " " + stack.getCount());
            }

            @Override
            public void sendCarriedChange(AbstractContainerMenu menu, ItemStack stack) { log.add("carried " + stack.getCount()); }

            @Override
            public void sendDataChange(AbstractContainerMenu menu, int id, int value) { log.add("syncdata " + id + " " + value); }
        };
    }

    private static String trace(Throwable e) {
        var w = new java.io.StringWriter();
        e.printStackTrace(new java.io.PrintWriter(w));
        return w.toString().substring(0, Math.min(1500, w.getBuffer().length()));
    }

    private static Object on(Object target, String name, Object... args) throws Exception {
        for (var m : target.getClass().getMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == args.length) return m.invoke(target, args);
        }
        throw new NoSuchMethodException(name);
    }

    private static Object call(Object target, String name) throws Exception {
        var m = target.getClass().getMethod(name);
        m.setAccessible(true);
        return m.invoke(target);
    }
}
