package org.domi.furnace.compat.nms.port;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;
import org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.server.menu.MenuPlayer;
import org.domi.furnace.server.menu.SimpleContainer;
import org.domi.furnace.server.menu.Slot;
import org.domi.furnace.server.plugin.PlayerHandle;
import org.domi.furnace.server.port.PortKinds;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * 서버가 연 창의 컨테이너 거울(kinds/container.md): 서버 컨테이너마다 거울 하나, 읽기·쓰기는 서버 컨테이너에 바로(Paper 처럼), getItem 은 칸에 묶인 스택.
 * 창 줄의 Slot·Container 인자는 받는 창의 칸 번호로 건너 서버가 그 칸·그 컨테이너를 받는다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PortBridgeContainerMirrorTest {

    static final int ID = 63;

    FurnaceTestServer server;
    org.domi.furnace.api.entity.Player handle;
    final SimpleContainer box = new SimpleContainer(9), result = new SimpleContainer(1);
    Probe menu;

    /** 서버 쪽 시험 창: 상자 9칸 + 결과 1칸(서로 다른 컨테이너). 받은 칸·컨테이너를 적는다. */
    final class Probe extends org.domi.furnace.server.menu.AbstractContainerMenu {
        volatile Object seenContainer;
        volatile Slot seenSlot;

        Probe() {
            super("minecraft:generic_9x1", ID);
            for (int i = 0; i < 9; i++) addSlot(new Slot(box, i));
            addSlot(new Slot(result, 0));
        }

        @Override public org.domi.furnace.server.entity.ItemStack quickMoveStack(MenuPlayer player, int slotIndex) { return org.domi.furnace.server.entity.ItemStack.EMPTY; }

        @Override public boolean stillValid(MenuPlayer player) { return true; }

        @Override public void slotsChanged(org.domi.furnace.server.menu.Container c) { seenContainer = c; }

        @Override public boolean canDragTo(Slot slot) {
            seenSlot = slot;
            return slot.container == result;
        }
    }

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        TestPlayer tp = server.join("BoxPorter");
        server.tick(3);
        handle = tp.player();
        var sp = ((PlayerHandle) handle).handle();
        menu = new Probe();
        var loc = handle.location();
        server.onRegion(new BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z())), () -> {
            sp.setContainerMenu(menu);
            return null;
        });
    }

    @AfterAll
    void stop() { server.close(); }

    AbstractContainerMenu mirror() { return ((ServerPlayer) ((CraftEntity) Compat.player(handle)).getHandle()).containerMenu; }

    static ItemStack stack(String id, int n) { return ItemStack.fromFurnace(new org.domi.furnace.api.item.ItemStack(id, n, Map.of(), Set.of()), n); }

    static int count(SimpleContainer c, int i) { return PortKinds.itemOut(c.get(i)).amount(); }

    @Test
    void oneMirrorPerServerContainer() {
        var m = mirror();
        assertEquals(10, m.slots.size());
        assertSame(m.slots.get(0).container, m.slots.get(8).container);
        assertNotSame(m.slots.get(0).container, m.slots.get(9).container);
        assertEquals(9, m.slots.get(0).container.getContainerSize());
        assertEquals(1, m.slots.get(9).container.getContainerSize());
    }

    @Test
    void writesReachTheServerContainerAndStacksStayBound() {
        var c = mirror().slots.get(0).container;
        ItemStack put = stack("minecraft:diamond", 3);
        c.setItem(2, put);
        assertEquals("minecraft:diamond", PortKinds.itemOut(box.get(2)).type());
        assertEquals(3, count(box, 2));
        put.grow(2);   // 바닐라: 칸이 넘긴 객체를 든다
        assertEquals(5, count(box, 2));
        ItemStack got = c.getItem(2);
        assertSame(Items.DIAMOND, got.getItem());
        got.shrink(1);   // 칸에 묶인 스택
        assertEquals(4, count(box, 2));
        ItemStack taken = c.removeItem(2, 1);
        assertEquals(1, taken.getCount());
        assertEquals(3, count(box, 2));
        taken.grow(10);   // 뗀 스택은 새 객체 — 칸과 무관
        assertEquals(3, count(box, 2));
        assertFalse(c.isEmpty());
        c.removeItemNoUpdate(2);
        assertTrue(box.get(2).isEmpty());
        got.shrink(1);   // 칸에서 떨어진 스택은 칸을 바꾸지 않는다
        assertTrue(box.get(2).isEmpty());
    }

    @Test
    void slotAndContainerArgumentsAreFoundInTheSameWindow() {
        var m = mirror();
        ItemInventoryPorts.AbstractContainerMenu$slotsChanged(m, m.slots.get(4).container);
        assertSame(box, menu.seenContainer);
        assertTrue(ItemInventoryPorts.AbstractContainerMenu$canDragTo(m, m.slots.get(9)));
        assertSame(menu.slots.get(9), menu.seenSlot);
        assertFalse(ItemInventoryPorts.AbstractContainerMenu$canDragTo(m, m.slots.get(3)));
        assertTrue(ItemInventoryPorts.AbstractContainerMenu$canTakeItemForPickAll(m, ItemStack.EMPTY, m.slots.get(1)));
        var stranger = new net.minecraft.world.inventory.Slot(new org.domi.furnace.compat.nms.NmsLocalContainer(1), 0, 0, 0);
        assertThrows(UnsupportedNmsCall.class, () -> ItemInventoryPorts.AbstractContainerMenu$canDragTo(m, stranger));
        assertThrows(UnsupportedNmsCall.class, () -> ItemInventoryPorts.AbstractContainerMenu$slotsChanged(m, stranger.container));
    }
}
