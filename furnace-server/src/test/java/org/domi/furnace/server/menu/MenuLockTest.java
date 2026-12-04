package org.domi.furnace.server.menu;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.domi.furnace.api.concurrent.ThreadOwnershipException;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PlayerInventory;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.net.ChunkWorkerPool;
import org.domi.furnace.server.world.Region;
import org.domi.furnace.api.sched.RegionPos;
import org.domi.furnace.server.world.gen.SuperflatWorldSource;
import org.domi.furnace.server.world.World;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** 메뉴 잠금 도우미(이식 다리 설계 6.1 R2, 재검토 조건 1). */
class MenuLockTest {

    private static Player player(String name) {
        Player p = new Player(1, UUID.randomUUID(), name, new ConcurrentEmbeddedChannel());
        p.inventory(new PlayerInventory());
        return p;
    }

    @Test
    void reentrantAndReleasedInOrder() {
        Player a = player("A");
        try (var outer = a.menuLock().hold()) {
            try (var inner = a.menuLock().hold()) {
                assertTrue(a.menuLock().isHeldByCurrentThread());
            }
            assertTrue(a.menuLock().isHeldByCurrentThread(), "재진입 한 겹을 닫아도 바깥은 쥐고 있다");
            assertTrue(MenuLock.anyHeldByCurrentThread());
        }
        assertFalse(a.menuLock().isHeldByCurrentThread());
        assertFalse(MenuLock.anyHeldByCurrentThread());
    }

    @Test
    void releasedWhenBodyThrows() {
        Player a = player("A");
        assertThrows(IllegalArgumentException.class, () -> {
            try (var held = a.menuLock().hold()) {
                throw new IllegalArgumentException("x");
            }
        });
        assertFalse(a.menuLock().isHeldByCurrentThread());
        assertFalse(MenuLock.anyHeldByCurrentThread());
    }

    @Test
    void secondPlayerFreeIsTakenWithoutWaiting() {
        Player a = player("A"), b = player("B");
        try (var ha = a.menuLock().hold(); var hb = b.menuLock().hold()) {   // B 가 비어 있다 — 기다림이 없으니 고리도 없다
            assertTrue(b.menuLock().isHeldByCurrentThread());
        }
        assertFalse(MenuLock.anyHeldByCurrentThread());
    }

    @Test
    @Timeout(10)
    void secondPlayerBusyRefusedOffRegionThread() throws Exception {
        Player a = player("A"), b = player("B");
        CountDownLatch holding = new CountDownLatch(1), release = new CountDownLatch(1);
        Thread other = new Thread(() -> {
            try (var hb = b.menuLock().hold()) {
                holding.countDown();
                release.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        other.start();
        try {
            assertTrue(holding.await(5, TimeUnit.SECONDS));
            try (var held = a.menuLock().hold()) {
                var e = assertThrows(ThreadOwnershipException.class, () -> b.menuLock().hold(), "A 를 쥔 채 B 를 기다리면 안 된다(region 스레드가 아님)");
                assertTrue(e.getMessage().contains("A") && e.getMessage().contains("B"), e.getMessage());
                assertFalse(b.menuLock().isHeldByCurrentThread(), "거절하면 잡지 않는다");
            }
        } finally {
            release.countDown();
            other.join(5000);
        }
        try (var hb = b.menuLock().hold()) {   // 하나만 잡는 것은 어디서나 기다린다
            assertTrue(b.menuLock().isHeldByCurrentThread());
        }
    }

    @Test
    @Timeout(30)
    void secondPlayerAllowedWhenRegionOwnsBoth() throws Exception {
        FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        var io = Executors.newSingleThreadExecutor();
        World w = new World(new SuperflatWorldSource(reg, 0), new ChunkWorkerPool(1), sched, sched.regionThreadCount(), 16, 5, 5, reg.directBits(), 7, io);
        try {
            RegionPos rp = new RegionPos(0, 0);
            Player a = new Player(w.entityIds().next(), UUID.randomUUID(), "A", new ConcurrentEmbeddedChannel());
            Player b = new Player(w.entityIds().next(), UUID.randomUUID(), "B", new ConcurrentEmbeddedChannel());
            Player c = new Player(w.entityIds().next(), UUID.randomUUID(), "C", new ConcurrentEmbeddedChannel());
            boolean[] ok = new boolean[2];
            sched.region(rp).execute(() -> {
                Region r = w.regionAt(rp);
                r.adopt(a);
                r.adopt(b);
                a.ownerRegion = r;
                b.ownerRegion = r;
                // B 를 다른 스레드가 잠깐 쥐었다 놓는다 — A 를 쥔 이 region 스레드는 R2 를 만족해 기다려 잡는다
                CountDownLatch holding = new CountDownLatch(1);
                Thread other = new Thread(() -> {
                    try (var hb = b.menuLock().hold()) {
                        holding.countDown();
                        Thread.sleep(200);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                });
                other.start();
                try {
                    holding.await(5, TimeUnit.SECONDS);
                    try (var ha = a.menuLock().hold(); var hb = b.menuLock().hold()) {
                        ok[0] = a.menuLock().isHeldByCurrentThread() && b.menuLock().isHeldByCurrentThread();
                    }
                    other.join(5000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                ok[1] = busyRefused(a, c);   // C 는 이 region 에 없다
            }).get();
            assertTrue(ok[0], "같은 region 의 두 플레이어는 기다려서라도 겹쳐 잡는다");
            assertTrue(ok[1], "이 region 에 없는 플레이어는 거절");
        } finally {
            io.shutdown();
            sched.close();
        }
    }

    /** 다른 스레드가 target 잠금을 쥔 동안 held 를 쥐고 target 을 잡으면 거절되는가. */
    private static boolean busyRefused(Player held, Player target) {
        CountDownLatch holding = new CountDownLatch(1), release = new CountDownLatch(1);
        Thread other = new Thread(() -> {
            try (var h = target.menuLock().hold()) {
                holding.countDown();
                release.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        other.start();
        try {
            if (!holding.await(5, TimeUnit.SECONDS)) return false;
            try (var h = held.menuLock().hold()) {
                target.menuLock().hold().close();
                return false;
            } catch (ThreadOwnershipException expected) {
                return !target.menuLock().isHeldByCurrentThread();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } finally {
            release.countDown();
            try { other.join(5000); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
    }

    /**
     * 검토 필수 1 재현(거래 GUI 꼴): 두 스레드가 각자 제 플레이어 메뉴 잠금을 쥔 채 상대 인벤토리를 읽고 고친다. 영구 대기 없이 끝나야 한다 — 상대 잠금이 바쁘면
     * ThreadOwnershipException(두 플레이어를 다 가진 region 스레드가 아님), 비어 있으면 그냥 된다.
     */
    @Test
    @Timeout(20)
    void crossInventoryCallsWhileHoldingOwnLockNeverDeadlock() throws Exception {
        for (int round = 0; round < 50; round++) {
            Player x = player("X"), y = player("Y");
            java.util.concurrent.CyclicBarrier both = new java.util.concurrent.CyclicBarrier(2);
            java.util.concurrent.atomic.AtomicInteger refused = new java.util.concurrent.atomic.AtomicInteger();
            java.util.concurrent.atomic.AtomicReference<Throwable> other = new java.util.concurrent.atomic.AtomicReference<>();
            Runnable[] work = new Runnable[2];
            work[0] = () -> crossWork(x, y, both, refused, other, true);
            work[1] = () -> crossWork(y, x, both, refused, other, false);
            Thread t0 = new Thread(work[0]), t1 = new Thread(work[1]);
            t0.start();
            t1.start();
            t0.join(5000);
            t1.join(5000);
            assertFalse(t0.isAlive() || t1.isAlive(), "서로의 인벤토리를 기다리며 멈췄다(round " + round + ")");
            assertNull(other.get(), () -> "예상 밖 예외: " + other.get());
            assertTrue(refused.get() >= 1, "둘 다 상대 잠금이 바쁠 때 잡으려 했는데 거절이 없다(round " + round + ")");
        }
    }

    private static void crossWork(Player self, Player peer, java.util.concurrent.CyclicBarrier both, java.util.concurrent.atomic.AtomicInteger refused,
            java.util.concurrent.atomic.AtomicReference<Throwable> other, boolean add) {
        try (var held = self.menuLock().hold()) {
            both.await(5, TimeUnit.SECONDS);   // 둘 다 제 잠금을 쥔 뒤에 상대 것을 부른다 — 상대 잠금은 반드시 바쁘다
            try {
                if (add) peer.inventory().set(9, ItemStack.EMPTY);
                else peer.inventory().get(9);
            } catch (ThreadOwnershipException e) {
                refused.incrementAndGet();
            }
            both.await(5, TimeUnit.SECONDS);   // 둘 다 시도를 끝낼 때까지 쥐고 있는다
        } catch (Exception e) {
            other.set(e);
        }
    }

    @Test
    void holdSlotsIsRecordedLikeMenuHold() {
        Player a = player("A");
        try (var held = a.inventory().holdSlots()) {
            assertTrue(MenuLock.anyHeldByCurrentThread(), "holdSlots 도 쥔 잠금 기록에 오른다");
            assertTrue(a.menuLock().isHeldByCurrentThread(), "holdSlots 와 메뉴 잠금은 같은 잠금");
        }
        assertFalse(MenuLock.anyHeldByCurrentThread());
    }

    @Test
    @Timeout(10)
    void menuHoldExcludesSingleSlotWrites() throws Exception {
        Player a = player("A");
        PlayerInventory inv = a.inventory();
        CountDownLatch started = new CountDownLatch(1);
        AtomicBoolean wrote = new AtomicBoolean();
        Thread t;
        try (var held = a.menuLock().hold()) {
            t = new Thread(() -> {
                started.countDown();
                inv.set(36, ItemStack.EMPTY);
                wrote.set(true);
            });
            t.start();
            assertTrue(started.await(5, TimeUnit.SECONDS));
            Thread.sleep(100);
            assertFalse(wrote.get(), "메뉴 묶음 동안 칸 쓰기는 기다린다(예전 인벤토리 모니터와 같은 배제)");
        }
        t.join(5000);
        assertTrue(wrote.get());
    }
}
