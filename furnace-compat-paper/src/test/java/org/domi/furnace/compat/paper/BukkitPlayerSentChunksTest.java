package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.entity.Player;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** Paper Player#getSentChunkKeys·getSentChunks·isChunkSent: 클라이언트에 보낸 청크만, 키는 x(하위 32)·z(상위 32). */
class BukkitPlayerSentChunksTest {

    @Test
    void sentChunksAreTheOnesAlreadyDelivered() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start()) {
            var a = server.join("Rhea");
            server.tick(40);
            Player p = Compat.player(a.player());
            assertTrue(p.isChunkSent(own(p)), "보낸 청크인지는 틱이 돌지 않아도 어느 스레드에서나 안다");
            var pool = java.util.concurrent.Executors.newSingleThreadExecutor();
            var fut = pool.submit(() -> new Object[] {p.getSentChunkKeys(), p.getSentChunks(), p.isChunkSent(own(p))});
            while (!fut.isDone()) server.tick(1);
            pool.shutdown();
            @SuppressWarnings("unchecked")
            var keys = (java.util.Set<Long>) fut.get()[0];
            assertFalse(keys.isEmpty(), "접속 뒤 시야 청크를 보냈다");
            assertThrows(UnsupportedOperationException.class, () -> keys.add(1L));
            int cx = p.getLocation().getBlockX() >> 4, cz = p.getLocation().getBlockZ() >> 4;
            long own = own(p);
            assertTrue((Boolean) fut.get()[2], "서 있는 청크는 보냈다");
            assertTrue(keys.contains(own));
            @SuppressWarnings("unchecked")
            var chunks = (java.util.Set<org.bukkit.Chunk>) fut.get()[1];
            assertEquals(keys.size(), chunks.size());
            assertTrue(chunks.stream().anyMatch(c -> c.getX() == cx && c.getZ() == cz));
        }
    }

    private static long own(Player p) {
        int cx = p.getLocation().getBlockX() >> 4, cz = p.getLocation().getBlockZ() >> 4;
        return (cx & 0xFFFFFFFFL) | ((cz & 0xFFFFFFFFL) << 32);
    }
}
