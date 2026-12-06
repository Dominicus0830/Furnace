package org.domi.furnace.compat.nms.port;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.server.menu.MenuPlayer;
import org.domi.furnace.server.plugin.PlayerHandle;
import org.domi.furnace.server.port.PortGuards;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * 창 줄(check=menu)의 플레이어 인자 바꾸기: 서버 메서드는 그 플레이어 연결의 MenuPlayer 를 받는다. 창 주인이 아닌 다른 플레이어여도 Paper 처럼 된다 — 줄이 끝날 때까지
 * ({@link PortGuards#argScope} 구간) 그 플레이어의 메뉴 잠금도 쥐고, 끝나면 푼다. 생성 몸통의 모양은 PortSpecMenuPlayerTest, 실제 줄은 아이템 스레드가 넣는다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PortBridgeMenuPlayerArgTest {

    FurnaceTestServer server;
    org.domi.furnace.server.entity.Player owner, other;
    org.domi.furnace.api.entity.Player ownerH, otherH;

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
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void ownerLockAlreadyHeldTakesNothingMore() {
        try (var h = owner.menuLock().hold(); var s = PortGuards.argScope()) {
            MenuPlayer mp = PortGuards.entityArg(ownerH, "t");
            assertSame(owner.inventoryHost().menuPlayer(), mp);
        }
        assertFalse(owner.menuLock().isHeldByCurrentThread());
    }

    @Test
    void anotherPlayerSucceedsAndItsMenuLockIsHeldOnlyDuringTheLine() {
        try (var h = owner.menuLock().hold(); var s = PortGuards.argScope()) {
            MenuPlayer mp = PortGuards.entityArg(otherH, "t");
            assertSame(other.inventoryHost().menuPlayer(), mp);
            assertTrue(other.menuLock().isHeldByCurrentThread(), "the other player's menu lock is held while the server window uses it");
            try (var inner = PortGuards.argScope()) {
                MenuPlayer again = PortGuards.entityArg(otherH, "t");
                assertSame(mp, again);
            }
            assertTrue(other.menuLock().isHeldByCurrentThread(), "a nested line does not release the outer line's lock");
        }
        assertFalse(other.menuLock().isHeldByCurrentThread(), "and released when the line ends");
        assertFalse(owner.menuLock().isHeldByCurrentThread());
    }

    @Test
    void outsideTheScopeIsAGeneratorBug() {
        assertThrows(IllegalStateException.class, () -> {
            MenuPlayer mp = PortGuards.entityArg(otherH, "t");
        });
        assertFalse(other.menuLock().isHeldByCurrentThread());
    }
}
