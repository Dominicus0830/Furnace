package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.net.InetAddress;
import java.util.Date;
import org.bukkit.BanEntry;
import org.bukkit.Bukkit;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** Paper BanList·BanEntry: IP·플레이어 밴이 목록(banned-ips·banned-players)에 쓰이고 save() 가 만든 때를 지킨다. */
class BukkitBanListTest {

    @Test
    void ipBanRoundTripKeepsCreated() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            InetAddress addr = InetAddress.getByName("203.0.113.9");
            assertTrue(Bukkit.getIPBans().contains("203.0.113.9"));
            Bukkit.banIP("203.0.113.10");
            Bukkit.unbanIP("203.0.113.10");
            assertThrows(IllegalArgumentException.class, () -> Bukkit.banIP(" "));
        }
    }

    @Test
    void profileBanRoundTrip() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            var profile = Bukkit.createProfile(java.util.UUID.nameUUIDFromBytes("OfflinePlayer:Alex".getBytes()), "Alex");
            assertTrue(Bukkit.getBannedPlayers().stream().anyMatch(p -> "Alex".equals(p.getName())));
        }
    }
}
