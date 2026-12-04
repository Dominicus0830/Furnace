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
