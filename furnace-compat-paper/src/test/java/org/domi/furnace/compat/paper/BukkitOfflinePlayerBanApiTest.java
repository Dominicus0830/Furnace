package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.Test;

/** Paper OfflinePlayer·Player 의 밴(Date·Instant·Duration)·화이트리스트·저장 위치 API. */
class BukkitOfflinePlayerBanApiTest {

    static org.bukkit.ban.ProfileBanList profiles() { return org.bukkit.craftbukkit.CraftServer.INSTANCE.getBanList(BanList.Type.PROFILE); }

    @Test
    void banWhitelistAndSavedLocations() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            TestPlayer tp = server.join("Rhea");
            server.tick(2);
            Player p = Compat.player(tp.player());
            UUID id = p.getUniqueId();
            org.bukkit.World w = p.getWorld();

            // 프로필 밴: 세 가지 만료 표기, 접속 중인 사람은 kickPlayer 가 false 면 그대로
            assertFalse(p.isBanned());
            assertNotNull(p.ban("r1", Duration.ofMinutes(5), "src", false));
            assertTrue(p.isBanned());
            assertTrue(p.isOnline());
            assertNotNull(profiles().getBanEntry(p.getPlayerProfile()));
            assertNotNull(p.ban("r2", Instant.now().plusSeconds(60), "src", false));
            assertNotNull(p.ban("r3", (java.util.Date) null, "src", false));
            assertNull(profiles().getBanEntry(p.getPlayerProfile()).getExpiration());
            profiles().pardon(p.getPlayerProfile());
            assertFalse(p.isBanned());

            // 화이트리스트
            assertFalse(p.isWhitelisted());
            p.setWhitelisted(true);
            assertTrue(p.isWhitelisted());
            assertTrue(org.bukkit.craftbukkit.CraftServer.INSTANCE.getOfflinePlayer(id).isWhitelisted());
            p.setWhitelisted(false);
            assertFalse(org.bukkit.craftbukkit.CraftServer.INSTANCE.getOfflinePlayer(id).isWhitelisted());

            // 저장 위치
            Location last = new Location(w, 3, -60, 4);
            server.onGlobal(() -> { p.setLastDeathLocation(last); return null; });
            Location here = p.getLocation();
            tp.close();
            PlayerPlayHistoryTest.awaitFirstSave(server.directory().resolve("world"), id);
            OfflinePlayer off = org.bukkit.craftbukkit.CraftServer.INSTANCE.getOfflinePlayer(id);
            assertEquals(new Location(w, 3, -60, 4, 0, 0), off.getLastDeathLocation());
            Location saved = off.getLocation();
            assertNotNull(saved);
            assertEquals(w, saved.getWorld());
            assertEquals(here.getX(), saved.getX(), 1e-6);
            assertEquals(here.getY(), saved.getY(), 1e-6);
            assertEquals(here.getZ(), saved.getZ(), 1e-6);
            assertNull(org.bukkit.craftbukkit.CraftServer.INSTANCE.getOfflinePlayer(UUID.randomUUID()).getLocation());
            assertNull(org.bukkit.craftbukkit.CraftServer.INSTANCE.getOfflinePlayer(UUID.randomUUID()).getLastDeathLocation());

            // 오프라인 밴·화이트리스트 (Paper OfflinePlayer)
            off = org.bukkit.craftbukkit.CraftServer.INSTANCE.getOfflinePlayer("Rhea");   // 이름을 알아야 목록에 올릴 수 있다(Furnace 규칙)
            assertFalse(off.isBanned());
            assertNotNull(off.ban("off", Duration.ofMinutes(1), "src"));
            assertTrue(off.isBanned());
            off.setWhitelisted(true);
            assertTrue(off.isWhitelisted());
        }
    }
}
