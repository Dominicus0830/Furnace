package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.entity.Player;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.Test;

/**
 * 나간 플레이어의 CraftPlayer 를 어댑터 표가 붙들지 않는다. 표는 1024 를 넘을 때만 훑어서, 그 전에는 나간 사람마다 서버 플레이어(발전 과제·인벤토리 …,
 * 한 명에 약 0.7MB)가 통째로 남았다. 플러그인이 들고 있는 동안은 Paper 처럼 같은 객체다.
 */
class QuitReleasesCraftPlayerTest {

    private static boolean await(java.util.function.BooleanSupplier ok) throws InterruptedException {
        for (int i = 0; i < 100 && !ok.getAsBoolean(); i++) {
            System.gc();
            Thread.sleep(30);
        }
        return ok.getAsBoolean();
    }

    private static WeakReference<Player> joinAndQuit(FurnaceTestServer server, String name) {
        TestPlayer tp = server.join(name);
        server.tick(2);
        Player p = Compat.player(tp.player());
        assertNotNull(p);
        tp.close();
        server.tick(5);
        return new WeakReference<>(p);
    }

    @Test
    void quitPlayersAreCollected() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(CraftServer.INSTANCE);
            List<WeakReference<Player>> gone = new ArrayList<>();
            for (int i = 0; i < 4; i++) gone.add(joinAndQuit(server, "Gone" + i));
            assertEquals(0, Compat.playerCacheSize(), "나간 사람의 칸이 표에 남아 있다");
            joinAndQuit(server, "Last");   // 서버가 마지막 접속 하나를 잠깐 들고 있을 수 있다
            assertTrue(await(() -> gone.stream().allMatch(r -> r.get() == null)), "나간 CraftPlayer 를 아직 붙들고 있다");
        }
    }

    @Test
    void heldPlayerStaysTheSameObjectAfterQuit() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(CraftServer.INSTANCE);
            TestPlayer tp = server.join("Held");
            server.tick(2);
            var handle = tp.player();
            Player p = Compat.player(handle);
            tp.close();
            server.tick(5);
            System.gc();
            assertSame(p, Compat.player(handle), "들고 있는 동안은 같은 객체다");
            assertSame(p, Compat.existingPlayer(handle));

            TestPlayer again = server.join("Held");   // 다시 들어오면 새 객체(Paper 도 접속마다 새 CraftPlayer)
            server.tick(2);
            Player now = Compat.player(again.player());
            assertNotSame(p, now);
            assertSame(now, Bukkit.getPlayer("Held"));
            assertSame(p, Compat.player(handle));
            again.close();
        }
    }
}
