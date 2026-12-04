// 경계 이벤트 고리(Paper WorldBorder*Event 자리): 바꾸기 직전에 불리고, 취소하면 그대로, 처리기가 고친 값이 쓰이며, 보간 끝에서 완료가 불린다.
package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

public class WorldBorderEventsTest {

    static class Rec implements WorldBorder.Events {
        final List<String> log = new ArrayList<>();
        boolean cancel;
        double[] center;
        WorldBorder.Bounds bounds;

        @Override public double[] centerChange(double oldX, double oldZ, double newX, double newZ) {
            log.add("center " + oldX + "," + oldZ + "->" + newX + "," + newZ);
            return cancel ? null : center != null ? center : new double[] {newX, newZ};
        }

        @Override public WorldBorder.Bounds boundsChange(boolean started, double oldSize, double newSize, long duration) {
            log.add("bounds " + started + " " + oldSize + "->" + newSize + " " + duration);
            return cancel ? null : bounds != null ? bounds : new WorldBorder.Bounds(newSize, duration);
        }

        @Override public void boundsFinish(double from, double to, double durationMs) { log.add("finish " + from + "->" + to + " " + durationMs); }
    }

    @Test
    void centerChangeCanBeCancelledAndChanged() {
        WorldBorder b = new WorldBorder();
        Rec r = new Rec();
        b.events(r);
        b.setCenter(10, 20);
        assertEquals(10.0, b.getCenterX());
        assertEquals("center 0.0,0.0->10.0,20.0", r.log.get(0));
        r.cancel = true;
        b.setCenter(30, 40);
        assertEquals(10.0, b.getCenterX(), "취소하면 그대로");
        r.cancel = false;
        r.center = new double[] {7, 9};
        b.setCenter(30, 40);
        assertEquals(7.0, b.getCenterX());
        assertEquals(9.0, b.getCenterZ());
    }

    @Test
    void boundsChangeCanBeCancelledAndChanged() {
        AtomicLong now = new AtomicLong(1000);
        WorldBorder b = new WorldBorder(now::get);
        Rec r = new Rec();
        b.events(r);
        b.setSize(100);
        assertEquals("bounds false " + WorldBorder.MAX_SIZE + "->100.0 0", r.log.get(0));
        b.lerpSizeBetween(100, 200, 10_000);
        assertEquals("bounds true 100.0->200.0 10000", r.log.get(1));
        b.lerpSizeBetween(200, 200, 0);
        assertEquals("bounds false 200.0->200.0 0", r.log.get(2), "크기가 같으면 즉시 이동 종류");
        r.cancel = true;
        b.setSize(50);
        assertEquals(200.0, b.getSize(), "취소하면 그대로");
        r.cancel = false;
        r.bounds = new WorldBorder.Bounds(300, 40);
        b.lerpSizeBetween(200, 500, 10_000);
        assertEquals(300.0, b.getLerpTarget(), "처리기가 고친 새 크기");
        assertEquals(40L, b.getLerpRemainingTime());
    }

    @Test
    void finishFiresBeforeTheLerpBecomesStatic() {
        AtomicLong now = new AtomicLong(1000);
        WorldBorder b = new WorldBorder(now::get);
        Rec r = new Rec();
        b.lerpSizeBetween(100, 120, 500);
        b.events(r);
        now.addAndGet(499);
        b.tick();
        assertTrue(r.log.isEmpty(), "남은 시간이 있으면 아직");
        now.addAndGet(1);
        b.tick();
        assertEquals(List.of("finish 100.0->120.0 500.0"), r.log);
        assertEquals(WorldBorder.Status.STATIONARY, b.getStatus());
        b.tick();
        assertEquals(1, r.log.size(), "정적이 된 뒤에는 다시 부르지 않는다");
    }

    @Test
    void tickDoesNotOverwriteAnotherThreadsSizeChangeMadeWhileFinishRuns() throws Exception {
        AtomicLong now = new AtomicLong(1000);
        WorldBorder b = new WorldBorder(now::get);
        b.lerpSizeBetween(100, 120, 500);
        java.util.concurrent.CountDownLatch inFinish = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch release = new java.util.concurrent.CountDownLatch(1);
        b.events(new Rec() {
            @Override public void boundsFinish(double from, double to, double durationMs) {
                inFinish.countDown();
                try { release.await(); } catch (InterruptedException e) { throw new IllegalStateException(e); }
            }
        });
        now.addAndGet(500);
        Thread ticker = new Thread(b::tick);
        ticker.start();
        assertTrue(inFinish.await(5, java.util.concurrent.TimeUnit.SECONDS));
        Thread other = new Thread(() -> b.setSize(777));   // 완료 이벤트가 도는 동안 다른 스레드가 크기를 바꾼다
        other.start();
        other.join(5000);
        release.countDown();
        ticker.join(5000);
        assertEquals(777.0, b.getSize(), "다른 스레드의 변경을 옛 값으로 덮어쓰지 않는다");
        assertEquals(WorldBorder.Status.STATIONARY, b.getStatus());
    }

    @Test
    void sameThreadHandlerWriteIsOverwrittenByTheFinishResultLikePaper() {
        AtomicLong now = new AtomicLong(1000);
        WorldBorder b = new WorldBorder(now::get);
        b.lerpSizeBetween(100, 120, 500);
        b.events(new Rec() {
            @Override public void boundsFinish(double from, double to, double durationMs) { b.setSize(999); }
        });
        now.addAndGet(500);
        b.tick();
        assertEquals(120.0, b.getSize(), "Paper 는 처리기가 바꾼 뒤에도 update 결과(to)를 쓴다");
    }

    @Test
    void tickWritesNothingWhileTheLerpIsStillRunning() {
        AtomicLong now = new AtomicLong(1000);
        WorldBorder b = new WorldBorder(now::get);
        b.lerpSizeBetween(100, 120, 500);
        now.addAndGet(100);
        b.tick();
        assertEquals(WorldBorder.Status.GROWING, b.getStatus());
    }
}
