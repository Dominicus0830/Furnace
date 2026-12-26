package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** Paper {@code Connection} 의 손 shim: 주소·프록시 칸·바닐라 읽기 메서드가 Paper 몸통대로 값을 준다. */
class ConnectionFieldsShimTest {

    @Test
    void connectionExposesPaperFieldsAndReaders() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            server.join("Conn");
            server.tick(2);
            ServerPlayer handle = ((CraftPlayer) Bukkit.getPlayer("Conn")).getHandle();
            Connection c = handle.connection.compatConnection();

            assertSame(handle, c.getPlayer());
            assertEquals(PacketFlow.SERVERBOUND, c.getReceiving());
            assertEquals(PacketFlow.CLIENTBOUND, c.getSending());
            assertTrue(c.isConnected());
            assertFalse(c.isConnecting());
            assertFalse(c.isMemoryConnection());
            assertFalse(c.isEncrypted());
            assertEquals(0.0F, c.getAverageReceivedPackets());
            assertEquals(0.0F, c.getAverageSentPackets());

            // 주소: 필드와 두 읽기 메서드가 플레이어 주소와 같다(시험 서버의 접속은 주소가 없으면 "local")
            java.net.SocketAddress expected = ((CraftPlayer) Bukkit.getPlayer("Conn")).getAddress();
            assertEquals(expected, c.getRemoteAddress());
            assertEquals(expected, c.address);

            // 프록시·접속 준비 칸은 프록시 없는 접속의 값
            assertNull(c.spoofedUUID);
            assertNull(c.spoofedProfile);
            assertNull(c.virtualHost);
            assertFalse(c.preparing);
            assertFalse(c.isPending);
            assertFalse(c.queueImmunity);
            assertNotNull(c.channel);

            // ChunkMap: level 은 그 월드, viewDistance 는 월드 시야 거리(2~32로 맞춘 값)를 따른다
            var level = handle.serverLevel();
            var map = level.getChunkSource().chunkMap;
            assertSame(level, map.level);
            level.getChunkSource().setViewDistance(9);
            assertEquals(9, viewDistance(map));
            level.getChunkSource().setViewDistance(32);
            assertEquals(32, viewDistance(map));
            assertEquals(level.getWorld().getWorldFolder().getName(), map.getStorageName(), "오버월드: 저장 폴더 이름");
        }
    }

    /** 바닐라: 패키지 전용 필드. */
    private static int viewDistance(net.minecraft.server.level.ChunkMap map) throws ReflectiveOperationException {
        var f = net.minecraft.server.level.ChunkMap.class.getDeclaredField("viewDistance");
        f.setAccessible(true);
        return f.getInt(map);
    }
}
