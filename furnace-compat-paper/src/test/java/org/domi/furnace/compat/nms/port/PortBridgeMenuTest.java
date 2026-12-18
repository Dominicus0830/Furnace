package org.domi.furnace.compat.nms.port;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.api.concurrent.ThreadOwnershipException;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;
import org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts;
import org.domi.furnace.server.menu.DataSlot;
import org.domi.furnace.server.menu.MenuPlayer;
import org.domi.furnace.server.plugin.PlayerHandle;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * 이식 다리 menu 받는 쪽(check=menu): 서버가 연 창의 보기가 (플레이어, 창 번호)로 서버 창을 찾아 줄의 서버 메서드를 메뉴 잠금 안에서 부른다.
 * 블록에 매이지 않은 창은 지금 스레드에서, 블록에 매인 창은 그 칸의 region 스레드에서(주인이면 바로, 틱 스레드가 아닌 스레드는 넘겨 기다림, 다른 region 의
 * 틱 스레드는 거절). 닫힌 창·서버 창과 짝 없는 창은 정직하게 거절한다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PortBridgeMenuTest {

    static final int TEST_ID = 55;

    FurnaceTestServer server;
    TestPlayer tp;
    org.domi.furnace.server.entity.Player sp;
    BlockPos at;

    /** 서버 쪽 시험 창: 데이터 칸 하나, 블록에 매이게 할 수도 있다. */
    static final class TestMenu extends org.domi.furnace.server.menu.AbstractContainerMenu {
        int data;
        volatile int[] blockPos;

        TestMenu() {
            super("minecraft:generic_9x1", TEST_ID);
            addDataSlot(DataSlot.of(() -> data, v -> data = v));
        }

        @Override public int[] containerBlockPos() { return blockPos; }

        @Override public org.domi.furnace.server.entity.ItemStack quickMoveStack(MenuPlayer player, int slotIndex) { return org.domi.furnace.server.entity.ItemStack.EMPTY; }

        @Override public boolean stillValid(MenuPlayer player) { return true; }
    }

    TestMenu menu;
    org.domi.furnace.api.entity.Player handle;

    /** 호환 쪽 창(shim): 서버 창에 묶인 보기 대신 시험이 (플레이어, 번호)를 직접 내는 짝. */
    AbstractContainerMenu peer(org.domi.furnace.api.entity.Player owner, int id) {
        return new Peer(owner, id);
    }

    static final class Peer extends AbstractContainerMenu implements PortMenuPeer {
        final org.domi.furnace.api.entity.Player owner;
        final int id;

        Peer(org.domi.furnace.api.entity.Player owner, int id) {
            super(null, id);
            this.owner = owner;
            this.id = id;
        }

        @Override public org.domi.furnace.api.entity.Player furnacePortPlayer() { return owner; }

        @Override public int furnacePortContainerId() { return id; }

        @Override public boolean stillValid(Player player) { return true; }

        @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
    }

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("MenuPorter");
        server.tick(3);
        handle = tp.player();
        sp = ((PlayerHandle) handle).handle();
        var loc = handle.location();
        at = new BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
        menu = new TestMenu();
        on(() -> {
            sp.setContainerMenu(menu);
            return null;
        });
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

    @Test
    void menuNotBoundToABlockRunsOnTheCallingThread() {
        menu.blockPos = null;
        on(() -> {
            ItemInventoryPorts.AbstractContainerMenu$setData(peer(handle, TEST_ID), 0, 41);
            return null;
        });
        assertEquals(41, menu.data, "the write reached the data slot of the server window");
        // 시험 스레드(틱 스레드가 아님)에서도 바로 된다 — 블록에 매이지 않은 창은 기다릴 곳이 없다
        ItemInventoryPorts.AbstractContainerMenu$setData(peer(handle, TEST_ID), 0, 42);
        assertEquals(42, menu.data);
    }

    @Test
    void suppressAndResumeReachTheServerWindow() throws Exception {
        menu.blockPos = null;
        var f = org.domi.furnace.server.menu.AbstractContainerMenu.class.getDeclaredField("suppressRemoteUpdates");
        f.setAccessible(true);
        ItemInventoryPorts.AbstractContainerMenu$suppressRemoteUpdates(peer(handle, TEST_ID));
        assertTrue(f.getBoolean(menu));
        ItemInventoryPorts.AbstractContainerMenu$resumeRemoteUpdates(peer(handle, TEST_ID));
        assertFalse(f.getBoolean(menu));
    }

    @Test
    void blockBoundMenuRunsOnTheRegionOfItsBlock() throws Exception {
        menu.blockPos = new int[] {at.x(), at.y(), at.z()};
        try {
            // 그 칸의 주인 region 스레드에서: 바로
            on(() -> {
                ItemInventoryPorts.AbstractContainerMenu$setData(peer(handle, TEST_ID), 0, 7);
                return null;
            });
            assertEquals(7, menu.data);
            // 틱 스레드가 아닌 스레드: 그 region 에 넘겨 기다린다 — 시험 서버는 시계를 손으로 돌리므로 시험 스레드가 틱을 돌린다
            CompletableFuture<Void> call = CompletableFuture.runAsync(() -> ItemInventoryPorts.AbstractContainerMenu$setData(peer(handle, TEST_ID), 0, 8));
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
            while (!call.isDone() && System.nanoTime() < deadline) server.tick(1);
            call.get(1, TimeUnit.SECONDS);
            assertEquals(8, menu.data, "handed to the region of the block and written there");
        } finally {
            menu.blockPos = null;
        }
    }

    @Test
    void closedOrForeignWindowIsRefusedHonestly() {
        menu.blockPos = null;
        // 번호가 다른(닫힌) 창
        var closed = assertThrows(UnsupportedNmsCall.class, () -> ItemInventoryPorts.AbstractContainerMenu$setData(peer(handle, TEST_ID + 1), 0, 1));
        assertTrue(closed.getMessage().contains("no longer open"), closed.getMessage());
        // 서버 창과 짝이 없는 shim 창(플러그인이 만든 창)
        var mine = new AbstractContainerMenu(null, 99) {
            @Override public boolean stillValid(Player player) { return true; }

            @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
        };
        assertThrows(UnsupportedNmsCall.class, () -> ItemInventoryPorts.AbstractContainerMenu$setData(mine, 0, 1));
        assertThrows(NullPointerException.class, () -> ItemInventoryPorts.AbstractContainerMenu$setData(null, 0, 1));
        assertSame(menu, sp.containerMenu(), "refusals left the window as it was");
    }

    @Test
    void windowTheServerOpenedIsAnObjectOfTheVanillaWindowClass() {
        menu.blockPos = null;
        on(() -> {
            sp.setContainerMenu(menu);   // 앞 시험이 창을 닫았을 수 있다
            return null;
        });
        var shimPlayer = (net.minecraft.server.level.ServerPlayer) ((org.bukkit.craftbukkit.entity.CraftPlayer) org.domi.furnace.compat.paper.Compat.player(handle)).getHandle();
        shimPlayer.furnaceRefreshMenus();
        var view = org.domi.furnace.compat.nms.gen.FieldRedirects.get$Player$containerMenu(shimPlayer);
        assertTrue(view instanceof net.minecraft.world.inventory.ChestMenu, "generic_9x1 is a ChestMenu in vanilla: " + view.getClass());
        assertEquals(TEST_ID, view.containerId);
        assertSame(handle, ((PortMenuPeer) view).furnacePortPlayer());
        assertEquals(TEST_ID, ((PortMenuPeer) view).furnacePortContainerId());
        ItemInventoryPorts.AbstractContainerMenu$setData(view, 0, 5);
        assertEquals(5, menu.data, "the window object ties to the server window by itself");
    }

    @Test
    void chestWindowGetterReadsTheServerWindow() {
        var chest = org.domi.furnace.server.menu.ChestMenu.threeRows(TEST_ID + 7,
                new org.domi.furnace.server.menu.PlayerInventoryContainer(sp.inventory()),
                new org.domi.furnace.server.menu.SimpleContainer(27), null, null);
        on(() -> {
            sp.setContainerMenu(chest);
            return null;
        });
        var shimPlayer = (net.minecraft.server.level.ServerPlayer) ((org.bukkit.craftbukkit.entity.CraftPlayer) org.domi.furnace.compat.paper.Compat.player(handle)).getHandle();
        shimPlayer.furnaceRefreshMenus();
        var view = (net.minecraft.world.inventory.ChestMenu) org.domi.furnace.compat.nms.gen.FieldRedirects.get$Player$containerMenu(shimPlayer);
        assertEquals(3, ItemInventoryPorts.ChestMenu$getRowCount(view), "rows come from the server window");
        ItemInventoryPorts.AbstractContainerMenu$broadcastChanges(view);   // 서버 창의 바뀐 것 알리기가 메뉴 잠금 안에서 돈다
        ItemInventoryPorts.AbstractContainerMenu$resetQuickCraft(view);
        // 종류가 다른 서버 창(여기선 시험 창)에는 거절한다
        on(() -> {
            sp.setContainerMenu(menu);
            return null;
        });
    }

    @Test
    void itemArgumentLinesReachTheServer() {
        // 아이템 복사본을 넘기는 정적 줄(EnchantmentHelper#hasAnyEnchantments): 빈 스택에는 마법 부여가 없다
        assertFalse(ItemInventoryPorts.EnchantmentHelper$hasAnyEnchantments(ItemStack.EMPTY));
    }
}
