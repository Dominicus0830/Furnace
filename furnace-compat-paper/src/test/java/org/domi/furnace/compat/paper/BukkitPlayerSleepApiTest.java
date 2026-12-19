package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.Test;

/** Paper Player 의 잠 무시(밤 건너뛰기에서 자는 사람으로 셈)와 HumanEntity sleep·wakeup. */
class BukkitPlayerSleepApiTest {

    @Test
    void sleepingIgnoredRoundTrips() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            TestPlayer tp = server.join("Rhea");
            server.tick(2);
            Player p = Compat.player(tp.player());
            assertFalse(p.isSleepingIgnored());
            p.setSleepingIgnored(true);
            assertTrue(p.isSleepingIgnored());
            p.setSleepingIgnored(false);
            assertFalse(p.isSleepingIgnored());
        }
    }

    private FurnaceTestServer server;

    /** 다른 스레드에서 부르고(Paper 는 주 스레드) 서버를 틱해 소유 스레드로 넘어간 작업이 끝나게 한다. */
    private <T> T on(Player p, java.util.function.Supplier<T> task) {
        var f = java.util.concurrent.CompletableFuture.supplyAsync(task);
        for (int i = 0; i < 200 && !f.isDone(); i++) {
            server.tick(1);
            try { Thread.sleep(5); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
        return f.join();
    }

    @Test
    void forcedSleepOnABedThenWakeup() throws Exception {
        try (FurnaceTestServer s = FurnaceTestServer.builder().failFast(false).start()) {
            this.server = s;
            TestPlayer tp = server.join("Rhea");
            server.tick(2);
            Player p = Compat.player(tp.player());
            var head = new Location(p.getWorld(), 3, -60, 4);
            var foot = head.clone().add(0, 0, 1);
            server.onRegion(new BlockPos(3, -60, 4), () -> {
                var headData = Material.RED_BED.createBlockData("[facing=north,part=head]");
                var footData = Material.RED_BED.createBlockData("[facing=north,part=foot]");
                head.getBlock().setBlockData(headData);
                foot.getBlock().setBlockData(footData);
                return null;
            });
            assertFalse(on(p, () -> p.sleep(new Location(p.getWorld(), 3, -50, 4), true)), "침대가 아닌 칸은 false");
            assertThrows(IllegalStateException.class, () -> p.wakeup(true), "안 자면 깨울 수 없다");
            assertThrows(IllegalArgumentException.class, () -> p.sleep(null, true));

            p.getWorld().setTime(18000);   // 낮이면 바닐라가 다음 틱에 깨운다(Player.tick) — 밤으로
            server.tick(1);
            assertTrue(on(p, () -> p.sleep(head, true)), "force 로 잔다");
            server.tick(1);
            assertTrue(p.isSleeping());
            assertFalse(on(p, () -> p.sleep(head, true)), "이미 자는 중이면 false");

            on(p, () -> { p.wakeup(true); return null; });
            server.tick(1);
            assertFalse(p.isSleeping());

            // NMS stopSleepInBed 는 안 자면 아무것도 안 하고, disconnect 는 끊김 표시와 함께 자는 사람을 깨운다(바닐라 정리)
            var handle = ((org.bukkit.craftbukkit.entity.CraftPlayer) p).getHandle();
            on(p, () -> { handle.stopSleepInBed(true, false); return null; });
            assertTrue(on(p, () -> p.sleep(head, true)), "다시 잔다");
            server.tick(1);
            assertTrue(p.isSleeping());
            on(p, () -> { handle.disconnect(); return null; });
            server.tick(1);
            assertFalse(p.isSleeping(), "disconnect 가 깨운다");
        }
    }
}
