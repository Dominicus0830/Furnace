package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.domi.furnace.server.entity.PlayerData;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/**
 * 접속 기록(Paper CraftPlayer·CraftOfflinePlayer): hasPlayedBefore·getFirstPlayed·getLastPlayed·getLastLogin·getLastSeen·isConnected,
 * 저장 NBT 의 bukkit{firstPlayed,lastPlayed,lastKnownName}·Paper{LastLogin,LastSeen}, getOfflinePlayers.
 */
class PlayerPlayHistoryTest {

    /**
     * 처음 나간 플레이어의 저장이 파일에 닿을 때까지. 접속자 목록에서 빠지는 것이 퇴장 저장 예약보다 먼저라(TestPlayer.close 가 기다리는 것)
     * awaitPendingSaves 만으로는 아직 예약 전일 수 있다.
     */
    static void awaitFirstSave(java.nio.file.Path world, UUID id) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (!PlayerData.datIds(world).contains(id) && System.nanoTime() - deadline < 0) Thread.sleep(5);
        assertTrue(PlayerData.awaitPendingSaves(10, TimeUnit.SECONDS));
        assertTrue(PlayerData.awaitIo(10, TimeUnit.SECONDS));
        assertTrue(PlayerData.datIds(world).contains(id), "저장 파일");
    }

    @Test
    void historyIsSavedReadBackAndSeenOffline() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            long before = System.currentTimeMillis();
            TestPlayer tp = server.join("Hana");
            server.tick(2);
            Player p = Compat.player(tp.player());
            UUID id = p.getUniqueId();
            assertFalse(p.hasPlayedBefore(), "처음 들어왔다");
            assertTrue(p.isConnected());
            assertTrue(p.getFirstPlayed() >= before && p.getFirstPlayed() <= System.currentTimeMillis());
            assertEquals(0, p.getLastPlayed(), "기록이 없으면 0");
            assertTrue(p.getLastLogin() >= before);
            long first = p.getFirstPlayed();
            long login = p.getLastLogin();

            OfflinePlayer off = Bukkit.getOfflinePlayer(id);
            assertSame(p, off, "접속 중이면 Player");
            tp.close();
            awaitFirstSave(server.directory().resolve("world"), id);
            assertFalse(p.isConnected());

            var root = PlayerData.readRoot(server.directory().resolve("world"), id);
            assertNotNull(root, "저장 파일");
            var bukkit = (org.domi.furnace.server.net.io.nbt.NbtCompound) root.tags().get("bukkit");
            assertEquals(first, bukkit.getLong("firstPlayed"));
            assertEquals("Hana", bukkit.tags().get("lastKnownName"));
            long savedLast = bukkit.getLong("lastPlayed");
            assertTrue(savedLast >= login);
            var paper = (org.domi.furnace.server.net.io.nbt.NbtCompound) root.tags().get("Paper");
            assertEquals(login, paper.getLong("LastLogin"));
            assertEquals(p.getLastSeen(), paper.getLong("LastSeen"), "나간 Player 의 getLastSeen = 마지막 저장 때");

            OfflinePlayer gone = Bukkit.getOfflinePlayer(id);
            assertNotSame(p, gone);
            assertTrue(gone.hasPlayedBefore());
            assertFalse(gone.isConnected());
            assertEquals(first, gone.getFirstPlayed());
            assertEquals(savedLast, gone.getLastPlayed());
            assertEquals(login, gone.getLastLogin());
            assertEquals(paper.getLong("LastSeen"), gone.getLastSeen());
            assertTrue(Arrays.asList(Bukkit.getOfflinePlayers()).contains(gone), "저장 파일이 있는 플레이어");

            OfflinePlayer never = Bukkit.getOfflinePlayer(UUID.randomUUID());
            assertFalse(never.hasPlayedBefore());
            assertEquals(0, never.getFirstPlayed());
            assertEquals(0, never.getLastSeen());

            TestPlayer again = server.join("Hana");
            server.tick(2);
            Player p2 = Compat.player(again.player());
            assertTrue(p2.hasPlayedBefore(), "저장 데이터가 있었다");
            assertEquals(first, p2.getFirstPlayed(), "처음 들어온 때는 그대로");
            assertEquals(savedLast, p2.getLastPlayed(), "지난번 저장 때 적힌 값");
            assertTrue(p2.getLastLogin() >= login);
            assertTrue(Arrays.asList(Bukkit.getOfflinePlayers()).contains(p2), "접속자는 Player 로");
        }
    }
}
