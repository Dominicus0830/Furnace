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
            org.bukkit.ban.IpBanList list = Bukkit.getBanList(org.bukkit.BanList.Type.IP);
            InetAddress addr = InetAddress.getByName("203.0.113.9");
            assertFalse(list.isBanned(addr));
            BanEntry<InetAddress> e = list.addBan(addr, "grief", (Date) null, "tester");
            assertTrue(list.isBanned(addr));
            assertTrue(Bukkit.getIPBans().contains("203.0.113.9"));
            assertEquals("grief", e.getReason());
            Date created = new Date(e.getCreated().getTime());
            e.setReason("x");
            e.save();
            var again = list.getBanEntry(addr);
            assertEquals("x", again.getReason());
            assertEquals(created.getTime() / 1000, again.getCreated().getTime() / 1000);
            assertEquals(1, list.getBanEntries().size());
            list.pardon(addr);
            assertFalse(list.isBanned(addr));
            Bukkit.banIP("203.0.113.10");
            assertTrue(list.isBanned("203.0.113.10"));
            Bukkit.unbanIP("203.0.113.10");
            assertThrows(IllegalArgumentException.class, () -> Bukkit.banIP(" "));
        }
    }

    @Test
    void profileBanRoundTrip() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            org.bukkit.ban.ProfileBanList list = Bukkit.getBanList(org.bukkit.BanList.Type.PROFILE);
            var profile = Bukkit.createProfile(java.util.UUID.nameUUIDFromBytes("OfflinePlayer:Alex".getBytes()), "Alex");
            assertFalse(list.isBanned(profile));
            var e = list.addBan(profile, "bye", (Date) null, null);
            assertTrue(list.isBanned(profile));
            assertEquals("Alex", e.getTarget());
            assertTrue(Bukkit.getBannedPlayers().stream().anyMatch(p -> "Alex".equals(p.getName())));
            e.remove();
            assertFalse(list.isBanned(profile));
        }
    }
}
