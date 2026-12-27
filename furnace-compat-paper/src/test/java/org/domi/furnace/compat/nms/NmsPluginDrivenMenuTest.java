package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * 플러그인이 AbstractContainerMenu 를 직접 상속해 만든 창(InvSee++ 꼴, docs/roadmap/plugin-menus-2026-12-19.md 6장)이 서버 창으로 붙는가:
 * 번호표 → 창 만들기 → containerMenu 쓰기 → initMenu 뒤 클라이언트 클릭·닫기 패킷을 서버가 바닐라 클릭으로 돌리고, 칸 읽기·쓰기·빠른 이동·닫기는
 * 플러그인 객체(재정의)로 간다. 기대값은 Paper 1.21.1(바닐라 doClick + 하위 클래스 재정의).
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsPluginDrivenMenuTest {

    FurnaceTestServer server;
    TestPlayer tp;
    CraftPlayer bukkit;

    /** 플러그인 컨테이너(9칸, 바닐라 SimpleContainer 꼴). */
    static final class Box implements Container {
        final ItemStack[] items = new ItemStack[9];
        int changed;

        Box() { java.util.Arrays.fill(items, ItemStack.EMPTY); }

        @Override public int getContainerSize() { return items.length; }

        @Override public boolean isEmpty() { for (ItemStack s : items) if (!s.isEmpty()) return false; return true; }

        @Override public ItemStack getItem(int i) { return items[i]; }

        @Override
        public ItemStack removeItem(int i, int n) {
            ItemStack out = items[i].split(n);
            if (!out.isEmpty()) setChanged();
            return out;
        }

        @Override
        public ItemStack removeItemNoUpdate(int i) {
            ItemStack out = items[i];
            items[i] = ItemStack.EMPTY;
            return out;
        }

        @Override
        public void setItem(int i, ItemStack s) {
            items[i] = s;
            setChanged();
        }

        @Override public void setChanged() { changed++; }

        @Override public boolean stillValid(Player p) { return true; }

        @Override public List<ItemStack> getContents() { return java.util.Arrays.asList(items); }

        @Override public int getMaxStackSize() { return 99; }

        @Override public void setMaxStackSize(int n) {}

        @Override public org.bukkit.Location getLocation() { return null; }

        @Override public org.bukkit.inventory.InventoryHolder getOwner() { return null; }

        @Override public List<org.bukkit.entity.HumanEntity> getViewers() { return new ArrayList<>(); }

        @Override public void onOpen(org.bukkit.craftbukkit.entity.CraftHumanEntity who) {}

        @Override public void onClose(org.bukkit.craftbukkit.entity.CraftHumanEntity who) {}

        @Override public void clearContent() { java.util.Arrays.fill(items, ItemStack.EMPTY); }
    }

    /** InvSee 꼴 창: 위 9칸(플러그인 칸 하위 클래스) + 플레이어 인벤토리 36칸, 클릭은 세고 super, 닫기는 세기만. */
    static final class PluginChest extends AbstractContainerMenu {
        final Box box;
        int clicks, removed, quickMoves;

        PluginChest(int id, Inventory inventory, Box box) {
            super(MenuType.GENERIC_9x1, id);
            this.box = box;
            for (int i = 0; i < 9; i++) addSlot(new Slot(box, i, 8 + i * 18, 18) {
                @Override public boolean mayPlace(ItemStack stack) { return stack.getItem() != Items.BARRIER; }
            });
            for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inventory, 9 + r * 9 + c, 8 + c * 18, 50 + r * 18));
            for (int c = 0; c < 9; c++) addSlot(new Slot(inventory, c, 8 + c * 18, 108));
        }

        @Override public boolean stillValid(Player player) { return true; }

        /** 바닐라 ChestMenu.quickMoveStack 과 같은 꼴. */
        @Override
        public ItemStack quickMoveStack(Player player, int index) {
            quickMoves++;
            ItemStack result = ItemStack.EMPTY;
            Slot slot = slots.get(index);
            if (slot.hasItem()) {
                ItemStack stack = slot.getItem();
                result = stack.copy();
                if (index < 9) {
                    if (!moveItemStackTo(stack, 9, slots.size(), true)) return ItemStack.EMPTY;
                } else if (!moveItemStackTo(stack, 0, 9, false)) {
                    return ItemStack.EMPTY;
                }
                if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
                else slot.setChanged();
            }
            return result;
        }

        @Override
        public void clicked(int slotIndex, int button, ClickType type, Player player) {
            clicks++;
            super.clicked(slotIndex, button, type, player);
        }

        /** 바닐라 removed 재정의(이 빌드의 손 창에는 선언이 없어 @Override 없이 — 전체 껍데기에서는 Paper 멤버를 덮는다). */
        public void removed(Player player) { removed++; }
    }

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("Viewer");
        server.tick(3);
        server.awaitPlayersTicking();   // 느린 기계에서는 아직 월드에 안 붙었을 수 있다
        bukkit = (CraftPlayer) Compat.player(tp.player());
    }

    @AfterAll
    void stop() { server.close(); }

    @BeforeEach
    void clear() {
        bukkit.getInventory().clear();
        server.tick(2);
    }

    /** InvSee 의 여는 순서: 번호표 → 창 만들기 → containerMenu 에 넣기 → initMenu. */
    private PluginChest open(Box box) {
        ServerPlayer sp = bukkit.getHandle();
        int id = sp.nextContainerCounter();
        PluginChest menu = new PluginChest(id, sp.getInventory(), box);
        tp.clearReceived();
        sp.connection.send(new net.minecraft.network.protocol.game.ClientboundOpenScreenPacket(id, menu.getType(), net.minecraft.network.chat.Component.literal("Box")));
        var shown = tp.awaitPacket(org.domi.furnace.api.packet.PacketTypes.Clientbound.OPEN_SCREEN, o -> o.containerId() == id);
        assertEquals("minecraft:generic_9x1", shown.menuType(), "OpenScreen 의 창 종류 = 바닐라 상수의 등록 이름");
        FieldRedirects.set$Player$containerMenu(sp, menu);
        sp.initMenu(menu);
        assertNotNull(menu.furnaceDrivenLink(), "서버 창에 붙음");
        return menu;
    }

    /** container_click(0x0E): 바뀐 칸·든 것은 비워 보낸다(서버가 다시 맞춘다). type 0=PICKUP 1=QUICK_MOVE. */
    private void click(PluginChest menu, int slot, int button, int type) {
        int state = menu.getStateId();
        tp.sendPacket(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_CONTAINER_CLICK, b -> {
            Types.writeVarInt(b, menu.containerId); Types.writeVarInt(b, state); b.writeShort(slot); b.writeByte(button);
            Types.writeVarInt(b, type); Types.writeVarInt(b, 0); Types.writeVarInt(b, 0);
        });
        server.tick(2);
    }

    @Test
    void clicksRunOnTheServerAndAskThePluginSlots() {
        ServerPlayer sp = bukkit.getHandle();
        Box box = new Box();
        box.items[0] = new ItemStack(Items.DIRT, 5);
        PluginChest menu = open(box);
        assertSame(menu, FieldRedirects.get$Player$containerMenu(sp), "containerMenu 는 플러그인 객체 그대로");
        assertSame(MenuType.GENERIC_9x1, menu.getType());
        assertSame(MenuType.furnaceOf("minecraft:anvil"), MenuType.ANVIL, "같은 이름이면 같은 객체");

        // 시프트 클릭: 서버 doClick → 플러그인 quickMoveStack → 플레이어 인벤토리(뒤에서부터)
        click(menu, 0, 0, 1);
        assertEquals(1, menu.clicks, "플러그인 clicked 재정의");
        assertTrue(menu.quickMoves >= 1, "플러그인 quickMoveStack");
        assertTrue(box.items[0].isEmpty(), "위 칸이 비었다");
        assertTrue(bukkit.getInventory().contains(Material.DIRT, 5), "플레이어 인벤토리로 옮겨짐");

        // 집기 → 놓기: 커서는 서버 창, 칸 쓰기는 플러그인 칸
        int hotbar = 9 + 27 + 8;   // 핫바 마지막 칸(뒤에서부터 채움)
        assertEquals(Items.DIRT, menu.getSlot(hotbar).getItem().getItem());
        click(menu, hotbar, 0, 0);
        assertEquals(Items.DIRT, menu.getCarried().getItem(), "서버 커서에 들림");
        click(menu, 3, 0, 0);
        assertEquals(Items.DIRT, box.items[3].getItem(), "플러그인 컨테이너 칸에 놓임");
        assertEquals(5, box.items[3].getCount());
        assertTrue(menu.getCarried().isEmpty());

        // 칸의 mayPlace 재정의: 장벽은 못 놓는다
        bukkit.getInventory().setItem(0, new org.bukkit.inventory.ItemStack(Material.BARRIER));
        server.tick(1);
        click(menu, 9 + 27, 0, 0);
        click(menu, 4, 0, 0);
        assertTrue(box.items[4].isEmpty(), "플러그인 Slot.mayPlace 가 막음");
        assertEquals(Items.BARRIER, menu.getCarried().getItem());
        click(menu, 9 + 27, 0, 0);

        // 닫기(container_close 0x0F) → 플러그인 removed, 창은 인벤토리로
        tp.sendPacket(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_CONTAINER_CLOSE, b -> Types.writeVarInt(b, menu.containerId));
        server.tick(2);
        assertEquals(1, menu.removed, "플러그인 removed 재정의");
        assertSame(FieldRedirects.get$Player$inventoryMenu(sp), FieldRedirects.get$Player$containerMenu(sp));
    }
}
