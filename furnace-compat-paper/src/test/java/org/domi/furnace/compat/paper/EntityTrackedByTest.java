package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** Entity#getTrackedBy·getTrackedPlayers: 가까이 있는 두 플레이어는 서로를 추적한다. */
@SuppressWarnings("deprecation")
class EntityTrackedByTest {

    @Test
    void nearbyPlayersTrackEachOther() {
        var server = FurnaceTestServer.builder().failFast(false).start();
        try {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            var a = server.join("TrackA");
            var b = server.join("TrackB");
            server.tick(60);
            var pa = Compat.player(a.player());
            var pb = Compat.player(b.player());
            assertTrue(pa.getTrackedBy().contains(pb), pa.getTrackedBy().toString());
            assertTrue(pb.getTrackedPlayers().contains(pa));
            assertFalse(pa.getTrackedBy().contains(pa));
        } finally {
            server.close();
        }
    }
}
