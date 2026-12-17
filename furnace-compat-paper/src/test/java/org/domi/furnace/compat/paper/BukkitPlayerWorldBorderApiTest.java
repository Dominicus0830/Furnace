package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.WorldBorder;
import org.bukkit.entity.Player;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.Test;

/** Paper Player#setWorldBorder·getWorldBorder: 이 플레이어 화면에만 보이는 가상 보더. */
class BukkitPlayerWorldBorderApiTest {

    @Test
    void virtualBorderIsSentOnlyToThatPlayerAndFollowsChanges() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            TestPlayer a = server.join("Rhea");
            TestPlayer b = server.join("Sol");
            server.tick(2);
            Player pa = Compat.player(a.player());
            assertNull(pa.getWorldBorder(), "처음엔 가상 보더가 없다");

            WorldBorder virtual = new org.bukkit.craftbukkit.CraftWorldBorder(new net.minecraft.world.level.border.WorldBorder());
            virtual.setCenter(10, 20);
            virtual.setSize(50);
            int sizeBefore = a.received(PacketTypes.Clientbound.SET_BORDER_SIZE).size();
            int bBefore = b.received(PacketTypes.Clientbound.SET_BORDER_SIZE).size();
            pa.setWorldBorder(virtual);
            server.tick(2);
            assertSame(virtual, pa.getWorldBorder());
            assertEquals(sizeBefore + 1, a.received(PacketTypes.Clientbound.SET_BORDER_SIZE).size(), "건 즉시 5종을 보낸다");
            assertEquals(bBefore, b.received(PacketTypes.Clientbound.SET_BORDER_SIZE).size(), "다른 사람에겐 안 간다");

            // 가상 보더가 바뀌면 이 플레이어에게만 이어 보낸다
            virtual.setSize(80);
            server.tick(2);
            assertEquals(sizeBefore + 2, a.received(PacketTypes.Clientbound.SET_BORDER_SIZE).size());

            // Paper PlayerList 보더 듣는 이는 가상 보더를 보지 않고 그 월드 모두에게 보낸다 — 월드 보더 변경이 화면을 덮는다
            pa.getWorld().getWorldBorder().setSize(1000);
            server.tick(2);
            assertEquals(sizeBefore + 3, a.received(PacketTypes.Clientbound.SET_BORDER_SIZE).size());
            assertEquals(bBefore + 1, b.received(PacketTypes.Clientbound.SET_BORDER_SIZE).size());
            assertSame(virtual, pa.getWorldBorder(), "getWorldBorder 는 건 값 그대로");

            // 풀면 월드 보더를 다시 보낸다
            pa.setWorldBorder(null);
            server.tick(2);
            assertNull(pa.getWorldBorder());
            assertEquals(sizeBefore + 4, a.received(PacketTypes.Clientbound.SET_BORDER_SIZE).size());
            virtual.setSize(90);
            server.tick(2);
            assertEquals(sizeBefore + 4, a.received(PacketTypes.Clientbound.SET_BORDER_SIZE).size(), "듣는 이는 떼였다");
        }
    }

    @Test
    void worldBorderOfAnotherWorldIsRejected() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            TestPlayer a = server.join("Rhea");
            server.tick(2);
            Player pa = Compat.player(a.player());
            // 같은 월드의 월드 보더는 가상 보더를 푸는 것과 같다
            pa.setWorldBorder(pa.getWorld().getWorldBorder());
            assertNull(pa.getWorldBorder());
        }
    }
}
