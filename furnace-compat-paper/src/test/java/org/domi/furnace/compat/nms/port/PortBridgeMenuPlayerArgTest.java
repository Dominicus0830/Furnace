package org.domi.furnace.compat.nms.port;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.server.menu.MenuPlayer;
import org.domi.furnace.server.plugin.PlayerHandle;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * 창 줄(check=menu)의 플레이어 인자: 서버 메서드는 그 플레이어 연결의 MenuPlayer 를 받는다. 창 주인이 아닌 다른 플레이어여도 Paper 처럼 된다 — 줄이 끝날 때까지
 * 그 플레이어의 메뉴 잠금도 쥐고, 끝나면 푼다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PortBridgeMenuPlayerArgTest {

    static final int ID = 61;

    FurnaceTestServer server;
    org.domi.furnace.server.entity.Player owner, other;
    org.domi.furnace.api.entity.Player ownerH, otherH;
    Probe menu;

    /** 서버 쪽 시험 창: 받은 MenuPlayer 와 그때 다른 플레이어 메뉴 잠금을 쥐었는지 적는다. */
    final class Probe extends org.domi.furnace.server.menu.AbstractContainerMenu {
        volatile MenuPlayer seen;
        volatile boolean otherLockHeld;

        Probe() { super("minecraft:generic_9x1", ID); }

        @Override public org.domi.furnace.server.entity.ItemStack quickMoveStack(MenuPlayer player, int slotIndex) { return org.domi.furnace.server.entity.ItemStack.EMPTY; }

        @Override public boolean stillValid(MenuPlayer player) {
            seen = player;
            return true;
        }

        @Override public boolean clickMenuButton(MenuPlayer player, int id) {
            seen = player;
            otherLockHeld = other.menuLock().isHeldByCurrentThread();
            return id == 3;
        }
    }

    static final class Peer extends AbstractContainerMenu implements PortMenuPeer {
        final org.domi.furnace.api.entity.Player p;

        Peer(org.domi.furnace.api.entity.Player p) {
            super(null, ID);
            this.p = p;
        }

        @Override public org.domi.furnace.api.entity.Player furnacePortPlayer() { return p; }

        @Override public int furnacePortContainerId() { return ID; }

        @Override public boolean stillValid(Player player) { return true; }

        @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
    }

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        TestPlayer a = server.join("MenuOwner");
        TestPlayer b = server.join("MenuOther");
        server.tick(3);
        ownerH = a.player();
        otherH = b.player();
        owner = ((PlayerHandle) ownerH).handle();
        other = ((PlayerHandle) otherH).handle();
        menu = new Probe();
        var loc = ownerH.location();
        server.onRegion(new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z())), () -> {
            owner.setContainerMenu(menu);
            return null;
        });
    }

    @AfterAll
    void stop() { server.close(); }

    static Object shim(org.domi.furnace.api.entity.Player h) { return ((CraftEntity) Compat.player(h)).getHandle(); }

    @Test
    void ownerArgumentIsTheConnectionMenuPlayer() {
        assertTrue(ItemInventoryPorts.AbstractContainerMenu$stillValid(new Peer(ownerH), shim(ownerH)));
        assertSame(owner.inventoryHost().menuPlayer(), menu.seen);
    }

    @Test
    void anotherPlayerSucceedsAndItsMenuLockIsHeldOnlyDuringTheCall() {
        assertTrue(ItemInventoryPorts.AbstractContainerMenu$clickMenuButton(new Peer(ownerH), shim(otherH), 3));
        assertSame(other.inventoryHost().menuPlayer(), menu.seen);
        assertTrue(menu.otherLockHeld, "the other player's menu lock is held while the server window uses it");
        assertFalse(other.menuLock().isHeldByCurrentThread(), "and released when the line ends");
        assertFalse(ItemInventoryPorts.AbstractContainerMenu$clickMenuButton(new Peer(ownerH), shim(otherH), 4));
        assertFalse(owner.menuLock().isHeldByCurrentThread());
    }
}
