package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;

/**
 * 플러그인이 만든 바닐라 창(docs/compat/plugin-built-menus-2026-12-21.md) — 전체 껍데기 쪽. {@link PluginChestShellTest} 가 전체 껍데기 로더에 올려 부른다.
 * 1) 서버가 연 상자 창의 보기는 지금처럼 손 상위(서버 창)로 돈다 — Paper 필드를 쓰는 몸통은 가드가 막거나 상위로 넘긴다.
 * 2) 플러그인이 {@code new ChestMenu(...)} 로 만든 창은 Paper 생성자·stillValid·quickMoveStack·removed 몸통으로 돈다(서버 창에 붙인 뒤에도).
 * 3) 플러그인이 만든 화로 창의 데이터 칸(addDataSlots)은 서버 창이 물어 클라이언트에 보낸다.
 */
public final class ShimPluginChestProbe {
    private ShimPluginChestProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!java.util.Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    public static List<String> run(String vanillaRoot) throws Exception {
        List<String> out = new ArrayList<>();
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        org.domi.furnace.server.data.DataPackManager packs = null;
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            packs = VanillaPacks.load(server, vanillaRoot);
            TestPlayer t0 = server.join("ChestMenu");
            server.tick(3);
            TestPlayer t = t0;
            CraftPlayer p = (CraftPlayer) Bukkit.getPlayer(t.uuid());
            ServerPlayer sp = p.getHandle();

            // 1) 서버가 연 창의 보기
            p.openInventory(Bukkit.createInventory(null, 27));
            server.tick(2);
            AbstractContainerMenu view = FieldRedirects.get$Player$containerMenu(sp);
            check(out, "view class", ChestMenu.class, view.getClass());
            check(out, "view stillValid goes to the server window", true, view.stillValid(sp));
            check(out, "view getContainer is the window container", view.getSlot(0).container, ChestMenu.class.getMethod("getContainer").invoke(view));
            p.closeInventory();
            server.tick(2);
            // 서버가 연 창의 종류별 보기: getOpenInventory 와 NMS getBukkitView 가 같은 종류
            var at = p.getLocation().add(1, 0, 0);
            var spot = new org.domi.furnace.api.world.BlockPos(at.getBlockX(), at.getBlockY(), at.getBlockZ());
            CraftPlayer viewer = p;
            server.onRegion(spot, () -> {
                at.getBlock().setType(Material.BREWING_STAND);
                return null;
            });
            server.tick(2);
            // 블록 창은 오른쪽 클릭(use_item_on)으로 연다
            t.sendPacket(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_USE_ITEM_ON, b -> {
                Types.writeVarInt(b, 0);
                b.writeLong(((long) (spot.x() & 0x3FFFFFF) << 38) | ((long) (spot.z() & 0x3FFFFFF) << 12) | (spot.y() & 0xFFF));
                Types.writeVarInt(b, 1);
                b.writeFloat(0.5F); b.writeFloat(1.0F); b.writeFloat(0.5F);
                b.writeBoolean(false); b.writeBoolean(false);
                Types.writeVarInt(b, 1);
            });
            server.tick(3);
            check(out, "server brewing view type", true, p.getOpenInventory() instanceof org.bukkit.inventory.view.BrewingStandView);
            Object serverView = AbstractContainerMenu.class.getMethod("getBukkitView").invoke(FieldRedirects.get$Player$containerMenu(sp));
            check(out, "server brewing NMS view", true, serverView instanceof org.bukkit.inventory.view.BrewingStandView);
            check(out, "server brewing fuel", 0, ((org.bukkit.inventory.view.BrewingStandView) serverView).getFuelLevel());
            p.closeInventory();
            server.tick(2);
            // 서버 창 보기의 값 메서드(furnaceView$…): 베틀 무늬, 신호기 효과, 마법 부여 씨앗, 석재 절단기 번호
            for (Material block : new Material[] {Material.LOOM, Material.BEACON, Material.ENCHANTING_TABLE, Material.STONECUTTER, Material.CRAFTING_TABLE, Material.FURNACE,
                    Material.GRINDSTONE, Material.CARTOGRAPHY_TABLE, Material.SMITHING_TABLE}) {
                server.onRegion(spot, () -> {
                    at.getBlock().setType(block);
                    return null;
                });
                server.tick(2);
                t.sendPacket(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_USE_ITEM_ON, b -> {
                    Types.writeVarInt(b, 0);
                    b.writeLong(((long) (spot.x() & 0x3FFFFFF) << 38) | ((long) (spot.z() & 0x3FFFFFF) << 12) | (spot.y() & 0xFFF));
                    Types.writeVarInt(b, 1);
                    b.writeFloat(0.5F); b.writeFloat(1.0F); b.writeFloat(0.5F);
                    b.writeBoolean(false); b.writeBoolean(false);
                    Types.writeVarInt(b, 1);
                });
                server.tick(3);
                Object menu = FieldRedirects.get$Player$containerMenu(sp);
                if (block == Material.LOOM) {
                    check(out, "server loom index", false, invokeDeclared(menu, "isValidPatternIndex", 0));
                    var loom = (net.minecraft.world.inventory.AbstractContainerMenu) menu;
                    var calls = new java.util.concurrent.atomic.AtomicInteger();
                    declared(menu, "registerUpdateListener", new Class<?>[] {Runnable.class}, (Runnable) calls::incrementAndGet);
                    loom.getSlot(0).set(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.WHITE_BANNER, 1));
                    loom.getSlot(1).set(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.RED_DYE, 1));
                    check(out, "server loom listener", true, calls.get() >= 2);
                    var patterns = (java.util.List<?>) declared(menu, "getSelectablePatterns");
                    // 시험 서버에는 무늬 태그 자료가 없으면 빈 목록이다 — 있으면 무늬를 골라 결과까지 본다
                    check(out, "server loom patterns for no item", patterns, declared(menu, "getSelectablePatterns",
                            new Class<?>[] {net.minecraft.world.item.ItemStack.class}, net.minecraft.world.item.ItemStack.EMPTY));
                    if (!patterns.isEmpty()) {
                        declared(menu, "setupResultSlot", new Class<?>[] {net.minecraft.core.Holder.class}, patterns.get(0));
                        check(out, "server loom result", false, loom.getSlot(3).getItem().isEmpty());
                    }
                } else if (block == Material.BEACON) {
                    check(out, "server beacon effect", null, menu.getClass().getMethod("getPrimaryEffect").invoke(menu));
                    menu.getClass().getMethod("updateEffects", java.util.Optional.class, java.util.Optional.class).invoke(menu, java.util.Optional.empty(), java.util.Optional.empty());
                } else if (block == Material.ENCHANTING_TABLE) {
                    menu.getClass().getMethod("setEnchantmentSeed", int.class).invoke(menu, 1234);
                    check(out, "server enchant seed", 1234, menu.getClass().getMethod("getEnchantmentSeed").invoke(menu));
                } else if (block == Material.CRAFTING_TABLE || block == Material.FURNACE) {
                    var window = (net.minecraft.world.inventory.AbstractContainerMenu) menu;
                    var apple = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.APPLE, 3);
                    window.getSlot(block == Material.FURNACE ? 0 : 1).set(apple);
                    var contents = new net.minecraft.world.entity.player.StackedItemContents();
                    menu.getClass().getMethod("fillCraftSlotsStackedContents", net.minecraft.world.entity.player.StackedItemContents.class).invoke(menu, contents);
                    check(out, "server " + block + " stacked apples", true,
                            counted(contents));
                    if (block == Material.CRAFTING_TABLE) {
                        window.getSlot(1).set(net.minecraft.world.item.ItemStack.EMPTY);
                        check(out, "server crafting cleared", true, window.getSlot(1).getItem().isEmpty());
                    }
                } else if (block == Material.GRINDSTONE) {
                    var window = (net.minecraft.world.inventory.AbstractContainerMenu) menu;
                    declared(menu, "createResult");
                    check(out, "server grindstone empty result", true, window.getSlot(2).getItem().isEmpty());
                } else if (block == Material.CARTOGRAPHY_TABLE) {
                    var empty = net.minecraft.world.item.ItemStack.EMPTY;
                    declared(menu, "setupResultSlot", new Class<?>[] {empty.getClass(), empty.getClass(), empty.getClass()}, empty, empty, empty);
                } else if (block == Material.SMITHING_TABLE) {
                    var dirt = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIRT, 1);
                    check(out, "server smithing no slot for dirt", false, declared(menu, "canMoveIntoInputSlots", new Class<?>[] {dirt.getClass()}, dirt));
                } else {
                    declared(menu, "setupResultSlot", new Class<?>[] {int.class}, 0);
                    var none = net.minecraft.world.item.ItemStack.EMPTY;
                    declared(menu, "setupRecipeList", new Class<?>[] {none.getClass()}, none);
                    check(out, "server stonecutter index", false, invokeDeclared(menu, "isValidRecipeIndex", 0));
                    var calls = new java.util.concurrent.atomic.AtomicInteger();
                    declared(menu, "registerUpdateListener", new Class<?>[] {Runnable.class}, (Runnable) calls::incrementAndGet);
                    ((net.minecraft.world.inventory.AbstractContainerMenu) menu).getSlot(0)
                            .set(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE, 1));
                    check(out, "server stonecutter listener", true, calls.get() >= 1);
                }
                p.closeInventory();
                server.tick(2);
            }

            t.close();
            server.tick(2);
            // NMS 컨테이너를 감싸는 Craft 인벤토리 생성자
            var wrapped = new ShimPluginDrivenProbe.Box();
            Class<?> beacon = Class.forName("org.bukkit.craftbukkit.inventory.CraftInventoryBeacon");
            var beaconInventory = (org.bukkit.inventory.Inventory) beacon.getConstructor(net.minecraft.world.Container.class).newInstance(wrapped);
            check(out, "beacon wrapper type", org.bukkit.event.inventory.InventoryType.BEACON, beaconInventory.getType());
            check(out, "wrapper size is the container's", wrapped.items.length, beaconInventory.getSize());

            // 2) 플러그인이 만든 상자 창(9칸 상자 + 플레이어 36칸) — 새 플레이어로
            t = server.join("ChestMenu2");
            server.tick(3);
            p = (CraftPlayer) Bukkit.getPlayer(t.uuid());
            sp = p.getHandle();
            ShimPluginDrivenProbe.Box box = new ShimPluginDrivenProbe.Box();
            box.items[0] = new ItemStack(Items.DIRT, 5);
            int id = sp.nextContainerCounter();
            // Paper 공개 생성자(가벼운 컴파일 세계에는 생성기 전용 생성자만 보인다)
            ChestMenu menu = ChestMenu.class.getConstructor(MenuType.class, int.class, net.minecraft.world.entity.player.Inventory.class,
                    net.minecraft.world.Container.class, int.class).newInstance(MenuType.GENERIC_9x1, id, sp.getInventory(), box, 1);
            check(out, "plugin slots", 45, menu.slots.size());
            check(out, "plugin container", true, ChestMenu.class.getMethod("getContainer").invoke(menu) == box);
            check(out, "plugin not a view", false, menu.furnaceServerView());
            check(out, "plugin stillValid (Paper body)", true, menu.stillValid(sp));
            FieldRedirects.set$Player$containerMenu(sp, menu);
            sp.initMenu(menu);
            check(out, "open", true, FieldRedirects.get$Player$containerMenu(sp) == menu);
            check(out, "top size", 9, p.getOpenInventory().getTopInventory().getSize());
            int state = menu.getStateId();
            t.sendPacket(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_CONTAINER_CLICK, b -> {
                Types.writeVarInt(b, id); Types.writeVarInt(b, state); b.writeShort(0); b.writeByte(0);
                Types.writeVarInt(b, 1); Types.writeVarInt(b, 0); Types.writeVarInt(b, 0);
            });
            server.tick(2);
            check(out, "shift click moved out of box (Paper quickMoveStack)", true, box.items[0].isEmpty());
            check(out, "shift click moved into inventory", true, p.getInventory().contains(Material.DIRT, 5));
            t.sendPacket(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_CONTAINER_CLOSE, b -> Types.writeVarInt(b, id));
            server.tick(2);
            check(out, "closed", true, FieldRedirects.get$Player$containerMenu(sp) == FieldRedirects.get$Player$inventoryMenu(sp));

            // 3) 플러그인이 만든 화로 창: Paper 생성자의 addDataSlots(4칸) → 서버 창이 그 칸 값을 물어 container_set_data 로 보낸다
            int fid = sp.nextContainerCounter();
            AbstractContainerMenu furnace = (AbstractContainerMenu) Class.forName("net.minecraft.world.inventory.FurnaceMenu")
                    .getConstructor(int.class, net.minecraft.world.entity.player.Inventory.class).newInstance(fid, sp.getInventory());
            check(out, "furnace data slots", 4, furnace.furnaceDataSlots().size());
            FieldRedirects.set$Player$containerMenu(sp, furnace);
            sp.initMenu(furnace);
            server.tick(1);
            t.clearReceived();
            furnace.furnaceDataSlots().get(2).set(37);   // 굽기 진행도
            server.tick(2);
            var sent = t.received(org.domi.furnace.api.packet.PacketTypes.Clientbound.CONTAINER_SET_DATA);
            check(out, "furnace data sent", true, sent.stream().anyMatch(d -> d.containerId() == fid && d.id() == 2 && d.value() == 37));
            check(out, "furnace data only the changed slot", 1L, sent.stream().filter(d -> d.containerId() == fid).count());
            // 플러그인이 만든 창의 getBukkitView: Paper 처럼 종류별 보기, 값은 창의 데이터 칸(화로 창은 Paper 도 화로 블록 엔티티로 형 변환해 독서대로 본다)
            AbstractContainerMenu lectern = (AbstractContainerMenu) Class.forName("net.minecraft.world.inventory.LecternMenu")
                    .getConstructor(int.class, net.minecraft.world.entity.player.Inventory.class).newInstance(sp.nextContainerCounter(), sp.getInventory());
            var lecternView = (org.bukkit.inventory.view.LecternView) AbstractContainerMenu.class.getMethod("getBukkitView").invoke(lectern);
            lecternView.setPage(3);
            check(out, "lectern view page", 3, lecternView.getPage());
            check(out, "lectern view top", org.bukkit.event.inventory.InventoryType.LECTERN, lecternView.getTopInventory().getType());
            try {
                java.lang.invoke.MethodHandles.privateLookupIn(AbstractContainerMenu.class, java.lang.invoke.MethodHandles.lookup())
                        .findVirtual(AbstractContainerMenu.class, "addDataSlot", java.lang.invoke.MethodType.methodType(
                                net.minecraft.world.inventory.DataSlot.class, net.minecraft.world.inventory.DataSlot.class))
                        .invoke(furnace, furnace.furnaceDataSlots().get(0));
                out.add("addDataSlot after open: expected UnsupportedNmsCall");
            } catch (org.domi.furnace.compat.nms.UnsupportedNmsCall expected) {
                // 연 뒤에 단 칸은 클라이언트에 닿지 않는다
            } catch (Throwable e) {
                out.add("addDataSlot after open: " + e);
            }
            t.sendPacket(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_CONTAINER_CLOSE, b -> Types.writeVarInt(b, fid));
            server.tick(2);

            // 4) 바닐라 클래스 그대로 만든 제작대 창: 닫으면 재료 칸의 아이템이 돌아온다(Paper removed)
            int cid = sp.nextContainerCounter();
            // 자리가 있는 접근(없으면 Paper 도 돌려주지 않는다)
            Class<?> access = Class.forName("net.minecraft.world.inventory.ContainerLevelAccess");
            Object here = access.getMethod("create", net.minecraft.world.level.Level.class, net.minecraft.core.BlockPos.class)
                    .invoke(null, sp.level(), sp.blockPosition());
            // 제작대 블록이 없으면 stillValid 가 false 라 서버가 곧바로 닫는다
            p.getLocation().getBlock().setType(Material.CRAFTING_TABLE);
            AbstractContainerMenu crafting = (AbstractContainerMenu) Class.forName("net.minecraft.world.inventory.CraftingMenu")
                    .getConstructor(int.class, net.minecraft.world.entity.player.Inventory.class, access)
                    .newInstance(cid, sp.getInventory(), here);
            FieldRedirects.set$Player$containerMenu(sp, crafting);
            sp.initMenu(crafting);
            server.tick(1);
            // 시험 서버에는 데이터팩이 없어 조합표를 찾을 수 없다 — 칸 바뀜을 건너뛰고 재료만 놓는다
            Object grid = crafting.getSlot(1).container;
            @SuppressWarnings("unchecked")
            java.util.List<ItemStack> contents = (java.util.List<ItemStack>) grid.getClass().getMethod("getContents").invoke(grid);
            contents.set(0, new ItemStack(Items.EMERALD, 7));
            crafting.setCarried(new ItemStack(Items.DIAMOND, 2));
            server.tick(1);
            t.sendPacket(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_CONTAINER_CLOSE, b -> Types.writeVarInt(b, cid));
            server.tick(2);
            check(out, "crafting input returned", true, p.getInventory().contains(Material.EMERALD, 7));
            check(out, "crafting input not duplicated", 7, p.getInventory().all(Material.EMERALD).values().stream()
                    .mapToInt(org.bukkit.inventory.ItemStack::getAmount).sum());
            check(out, "cursor returned once", 2, p.getInventory().all(Material.DIAMOND).values().stream()
                    .mapToInt(org.bukkit.inventory.ItemStack::getAmount).sum());
            t.close();
        } finally {
            server.close();
            if (packs != null) packs.close();
        }
        return out;
    }

    private static Object declared(Object menu, String name) throws Exception { return declared(menu, name, new Class<?>[0]); }

    private static Object declared(Object menu, String name, Class<?>[] types, Object... args) throws Exception {
        var m = menu.getClass().getDeclaredMethod(name, types);
        m.setAccessible(true);
        return m.invoke(menu, args);
    }

    private static Object invokeDeclared(Object menu, String name, int arg) throws Exception {
        var m = menu.getClass().getDeclaredMethod(name, int.class);
        m.setAccessible(true);
        return m.invoke(menu, arg);
    }

    /** 센 재료가 있는가(StackedItemContents 의 안쪽 표). */
    private static boolean counted(net.minecraft.world.entity.player.StackedItemContents contents) throws ReflectiveOperationException {
        var raw = net.minecraft.world.entity.player.StackedItemContents.class.getDeclaredField("raw");
        raw.setAccessible(true);
        return !((net.minecraft.world.entity.player.StackedContents<?>) raw.get(contents)).amounts.isEmpty();
    }
}
