package org.domi.furnace.server.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.entity.EnderChestInventory;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PlayerInventory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** 플러그인이 만든 창의 일이 한 덩어리로 도는가(docs/compat/offline-players-2026-12-22.md 4장). */
@Timeout(60)
class PluginWindowGateTest {

    private static Player player(String name) {
        Player p = new Player(1, UUID.randomUUID(), name, new ConcurrentEmbeddedChannel());
        p.inventory(new PlayerInventory());
        return p;
    }

    private static void probe(Player p) { p.inventory().get(9); }

    /** 다른 스레드가 p 의 잠금을 쥔 동안 body. */
    private static void whileBusy(Player p, Runnable body) throws Exception {
        CountDownLatch in = new CountDownLatch(1), out = new CountDownLatch(1);
        Thread t = new Thread(() -> {
            try (var held = p.menuLock().hold()) {
                in.countDown();
                out.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        t.start();
        in.await();
        try {
            body.run();
        } finally {
            out.countDown();
            t.join();
        }
    }

    /** 다른 스레드가 p 의 잠금을 바로 잡을 수 있는가. */
    private static boolean freeElsewhere(Player p) {
        var got = CompletableFuture.runAsync(() -> {
            try (var held = p.menuLock().hold()) { assertTrue(p.menuLock().isHeldByCurrentThread()); }
        });
        try {
            got.get(200, TimeUnit.MILLISECONDS);
            return true;
        } catch (java.util.concurrent.TimeoutException busy) {
            return false;
        } catch (InterruptedException | java.util.concurrent.ExecutionException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void keepsEveryTouchedPlayerUntilTheEnd() {
        Player viewer = player("Viewer"), target = player("Target");
        boolean ran = PluginWindowGate.whole(() -> { probe(viewer); probe(target); }, () -> {
            assertFalse(freeElsewhere(viewer));
            assertFalse(freeElsewhere(target), "읽기와 쓰기 사이에 대상이 제 칸을 쓰지 못한다");
        }, 0);
        assertTrue(ran);
        assertTrue(freeElsewhere(viewer));
        assertTrue(freeElsewhere(target));
        assertFalse(PluginWindowGate.mine());
    }

    @Test
    void aBusyPlayerMeansNothingRunsAndNothingIsKept() throws Exception {
        Player viewer = player("Viewer"), target = player("Target");
        AtomicBoolean ran = new AtomicBoolean();
        whileBusy(target, () -> {
            assertFalse(PluginWindowGate.whole(() -> { probe(viewer); probe(target); }, () -> ran.set(true), 50));
            assertTrue(freeElsewhere(viewer), "못 모으면 모은 것도 놓는다");
        });
        assertFalse(ran.get());
        assertTrue(PluginWindowGate.whole(() -> { probe(viewer); probe(target); }, () -> ran.set(true), 50));
        assertTrue(ran.get());
    }

    /** 플러그인 칸이 바쁨 표시를 삼켜도 다 모으지 못한 채 돌지 않는다. */
    @Test
    void aPluginSlotThatSwallowsExceptionsDoesNotHideABusyPlayer() throws Exception {
        Player target = player("Target");
        whileBusy(target, () -> assertFalse(PluginWindowGate.whole(() -> {
            try {
                probe(target);
            } catch (RuntimeException swallowed) {
                // 플러그인이 삼킨다
            }
        }, () -> { throw new AssertionError("돌면 안 된다"); }, 20)));
    }

    @Test
    void theEnderChestOwnerIsKeptToo() {
        Player target = player("Target");
        EnderChestInventory chest = target.enderChest();
        assertTrue(PluginWindowGate.whole(() -> chest.get(0), () -> assertFalse(freeElsewhere(target)), 0));
        assertTrue(freeElsewhere(target));
    }

    @Test
    void everythingIsReleasedWhenTheWorkThrows() {
        Player target = player("Target");
        assertThrows(IllegalStateException.class, () -> PluginWindowGate.whole(() -> probe(target), () -> { throw new IllegalStateException("x"); }, 0));
        assertTrue(freeElsewhere(target));
        assertFalse(PluginWindowGate.mine());
        assertTrue(CompletableFuture.supplyAsync(() -> PluginWindowGate.whole(() -> {}, () -> {}, 0)).join());
    }

    /** 파일을 다루는 구간(enter) 안에서 연 창의 일도 칸 뒤의 잠금을 모은다. */
    @Test
    void workInsideAPluginSectionStillCollectsLocks() {
        Player target = player("Target");
        assertTrue(PluginWindowGate.enter(0));
        try {
            assertTrue(PluginWindowGate.whole(() -> probe(target), () -> assertFalse(freeElsewhere(target)), 0));
            assertTrue(freeElsewhere(target));
            assertFalse(CompletableFuture.supplyAsync(() -> PluginWindowGate.whole(() -> {}, () -> {}, 0)).join(), "구간 동안 다른 창의 클릭은 기다린다");
        } finally {
            PluginWindowGate.leave();
        }
    }

    /**
     * 두 사람이 한 사람의 칸(과 서로의 칸)에서 옮기고 그 사람도 제 칸을 옮긴다: 읽고 비우고 놓는 사이에 끼지 않으면 개수가 그대로다. 서로를 비추므로
     * 순서대로 기다리면 걸리는 꼴이다.
     */
    @Test
    void concurrentMovesNeitherDuplicateNorLoseNorDeadlock() throws Exception {
        Player[] ps = {player("A"), player("B"), player("C")};
        ItemStack item = new ItemStack(1, 1, null);
        for (int i = 9; i < 29; i++) ps[2].inventory().set(i, item);
        AtomicBoolean stop = new AtomicBoolean();
        int[] done = new int[3];
        List<Thread> ts = new ArrayList<>();
        for (int t = 0; t < 3; t++) {
            int me = t;
            Thread th = new Thread(() -> {
                var r = ThreadLocalRandom.current();
                while (!stop.get()) {
                    Player from = ps[r.nextInt(3)], to = ps[me];
                    if (from == to || me == 2) {   // 주인의 평소 클릭: 제 잠금 안에서 칸을 바꾼다
                        try (var held = to.menuLock().hold()) { move(to, to, r.nextInt(9, 45), r.nextInt(9, 45)); }
                    } else if (PluginWindowGate.whole(() -> { probe(to); probe(from); },
                            () -> move(from, to, r.nextInt(9, 45), r.nextInt(9, 45)), 200)) {
                        done[me]++;
                    }
                }
            });
            ts.add(th);
            th.start();
        }
        Thread.sleep(700);
        stop.set(true);
        for (Thread th : ts) {
            th.join(TimeUnit.SECONDS.toMillis(10));
            assertFalse(th.isAlive(), "서로 기다린다");
        }
        int total = 0;
        for (Player p : ps) for (int i = 9; i < 45; i++) total += p.inventory().get(i).isEmpty() ? 0 : 1;
        assertEquals(20, total);
        assertTrue(done[0] > 0 && done[1] > 0, "클릭이 하나도 못 돌았다");
    }

    private static void move(Player from, Player to, int a, int b) {
        ItemStack s = from.inventory().get(a);
        if (s.isEmpty() || !to.inventory().get(b).isEmpty()) return;
        Thread.onSpinWait();
        to.inventory().set(b, s);
        from.inventory().set(a, ItemStack.EMPTY);
    }
}
