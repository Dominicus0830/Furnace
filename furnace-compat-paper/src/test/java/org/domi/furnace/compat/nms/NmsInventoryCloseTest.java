package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * 플러그인이 NMS 로 부르는 창 닫기 조각(Paper 1.21.1 바이트코드): {@code CraftEventFactory.handleInventoryCloseEvent} 는 이벤트만, {@code doCloseContainer} 는
 * 이벤트 없이 닫기, {@code closeContainer(까닭)} 은 그 까닭의 이벤트 + 닫기, {@code handleContainerClose} 는 까닭 PLAYER(또는 받은 까닭) + 닫기.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsInventoryCloseTest {

    FurnaceTestServer server;
    CraftPlayer bukkit;
    /** 서버 닫기 이벤트(Bukkit InventoryCloseEvent 는 이 이벤트의 다리 — 까닭 이름이 같다, InventoryResultEventsTest). */
    final List<InventoryCloseEvent.Reason> closes = new java.util.concurrent.CopyOnWriteArrayList<>();

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        TestPlayer tp = server.join("Closer");
        server.tick(3);
        bukkit = (CraftPlayer) Compat.player(tp.player());
        server.api().events().subscribe(server.plugin(CompatTestPlugin.class), org.domi.furnace.api.event.inventory.InventoryCloseEvent.class,
                e -> closes.add(InventoryCloseEvent.Reason.valueOf(e.reason().name())));
    }

    @AfterAll
    void stop() { server.close(); }

    private AbstractContainerMenu openBox() {
        bukkit.openInventory(Bukkit.createInventory(null, 27, "Box"));
        server.tick(3);
        ServerPlayer p = bukkit.getHandle();
        AbstractContainerMenu m = FieldRedirects.get$Player$containerMenu(p);
        assertNotSame(FieldRedirects.get$Player$inventoryMenu(p), m, "창이 열렸다");
        closes.clear();
        return m;
    }

    private void assertClosed() {
        ServerPlayer p = bukkit.getHandle();
        assertSame(FieldRedirects.get$Player$inventoryMenu(p), FieldRedirects.get$Player$containerMenu(p), "인벤토리 창으로 돌아왔다");
    }

    @Test
    void eventThenQuietCloseFiresOnce() {
        openBox();
        ServerPlayer p = bukkit.getHandle();
        CraftEventFactory.handleInventoryCloseEvent(p, InventoryCloseEvent.Reason.PLUGIN);
        assertEquals(List.of(InventoryCloseEvent.Reason.PLUGIN), closes, "이벤트만 났다");
        assertNotSame(FieldRedirects.get$Player$inventoryMenu(p), FieldRedirects.get$Player$containerMenu(p), "창은 아직 열려 있다");
        p.doCloseContainer();
        assertEquals(1, closes.size(), "doCloseContainer 는 이벤트를 내지 않는다");
        assertClosed();
    }

    @Test
    void closeContainerCarriesTheReason() {
        openBox();
        bukkit.getHandle().closeContainer(InventoryCloseEvent.Reason.TELEPORT);
        assertEquals(List.of(InventoryCloseEvent.Reason.TELEPORT), closes);
        assertClosed();
        openBox();
        bukkit.getHandle().closeContainer();
        assertEquals(List.of(InventoryCloseEvent.Reason.UNKNOWN), closes, "까닭 없는 closeContainer 는 UNKNOWN");
        assertClosed();
    }

    @Test
    void packetHandlerCloseUsesPlayerReason() {
        AbstractContainerMenu m = openBox();
        bukkit.getHandle().connection.handleContainerClose(new ServerboundContainerClosePacket(m.containerId));
        assertEquals(List.of(InventoryCloseEvent.Reason.PLAYER), closes);
        assertClosed();
        m = openBox();
        bukkit.getHandle().connection.handleContainerClose(new ServerboundContainerClosePacket(m.containerId), InventoryCloseEvent.Reason.OPEN_NEW);
        assertEquals(List.of(InventoryCloseEvent.Reason.OPEN_NEW), closes);
        assertClosed();
    }

    @Test
    void packetHandleGoesThroughTheServer() {
        new net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket(5).handle(bukkit.getHandle().connection);
        server.tickUntil(() -> bukkit.getInventory().getHeldItemSlot() == 5, "Packet#handle 가 든 칸을 바꿈");
    }

    @Test
    void unloadedCloseFiresAndReturnsToInventory() {
        openBox();
        bukkit.getHandle().closeUnloadedInventory(InventoryCloseEvent.Reason.UNLOADED);
        assertEquals(List.of(InventoryCloseEvent.Reason.UNLOADED), closes);
        assertClosed();
    }

    @Test
    void closeEventWithOnlyTheInventoryOpenIsTheCraftingView() {
        ServerPlayer p = bukkit.getHandle();
        p.doCloseContainer();
        closes.clear();
        CraftEventFactory.handleInventoryCloseEvent(p);
        assertEquals(List.of(InventoryCloseEvent.Reason.UNKNOWN), closes, "Paper 처럼 인벤토리 창만 있어도 이벤트가 난다");
    }

    @Test
    void openEventClosesTheOpenWindowAndCarriesTheTitleOverride() {
        openBox();
        ServerPlayer p = bukkit.getHandle();
        AbstractContainerMenu inv = FieldRedirects.get$Player$inventoryMenu(p);
        List<org.bukkit.event.inventory.InventoryOpenEvent> opens = new java.util.concurrent.CopyOnWriteArrayList<>();
        var rl = new org.bukkit.plugin.RegisteredListener(new org.bukkit.event.Listener() {}, (l, e) -> {
            if (e instanceof org.bukkit.event.inventory.InventoryOpenEvent ev) {
                opens.add(ev);
                ev.titleOverride(net.kyori.adventure.text.Component.text("Over"));
            }
        }, org.bukkit.event.EventPriority.NORMAL, NmsBlockPlaceTest.fakePlugin(), false);
        org.bukkit.event.inventory.InventoryOpenEvent.getHandlerList().register(rl);
        try {
            var result = CraftEventFactory.callInventoryOpenEventWithTitle(p, inv);
            assertEquals(List.of(InventoryCloseEvent.Reason.OPEN_NEW), closes, "열린 창은 OPEN_NEW 로 닫힌다");
            assertClosed();
            assertEquals(1, opens.size());
            assertEquals(net.kyori.adventure.text.Component.text("Over"), result.getFirst());
            assertSame(inv, result.getSecond());
            var cancelled = CraftEventFactory.callInventoryOpenEventWithTitle(p, inv, true);
            assertEquals(null, cancelled.getFirst());
            assertEquals(null, cancelled.getSecond(), "처음부터 취소면 (null, null)");
            assertEquals(1, closes.size(), "인벤토리 창만 열려 있으면 닫지 않는다");
        } finally {
            org.bukkit.event.inventory.InventoryOpenEvent.getHandlerList().unregister(rl);
        }
    }
}
