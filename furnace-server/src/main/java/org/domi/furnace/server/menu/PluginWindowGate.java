// 플러그인이 만든 창(칸이 다른 플레이어의 인벤토리·플러그인만 아는 물건일 수 있다)의 클릭을 한 덩어리로 만드는 문(docs/compat/offline-players-2026-12-22.md 4장).
// Paper 는 모든 클릭이 한 스레드라 저절로 지켜지는 것 — 여기서 어긋나면 "읽고 → 비우고 → 커서에 든다" 사이에 남이 같은 아이템을 가져간다(복사).
package org.domi.furnace.server.menu;

import java.util.ArrayDeque;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import org.domi.furnace.server.entity.Player;

/**
 * 규칙은 셋이다.
 * <ul>
 *   <li><b>한 번에 하나</b>: 플러그인 창의 일은 서버 전체에서 하나씩 돈다. 어느 두 창이 같은 물건을 비추는지 서버는 모르기 때문이다(접속하지 않은 플레이어의
 *       칸은 플러그인 객체일 뿐이다). 그런 창은 드물고 일 하나는 마이크로초라 줄이 생기지 않는다.</li>
 *   <li><b>모두 쥐거나 하나도 안 쥐거나</b>({@link #whole}): 먼저 칸을 한 번씩 읽어 그 뒤에 있는 플레이어들의 칸 잠금을 모두 모은다. 하나라도 바쁘면 다 놓고
 *       잠깐 쉬었다가 다시 한다 — 쥔 채 오래 기다리지 않으므로 다른 region 스레드와 서로 기다리는 고리가 생기지 않는다. 모은 잠금은 일이 끝날 때 함께 놓는다.</li>
 *   <li><b>한도</b>: 한도 안에 못 모으면 일을 하지 않고 거짓을 돌려준다(클릭이면 창을 다시 보낸다 — 아이템은 그대로다).</li>
 * </ul>
 * 상태 칸은 모두 {@link #GATE} 를 쥔 스레드만 만진다.
 */
public final class PluginWindowGate {

    /** 클릭 하나가 자리를 기다리는 한도. */
    public static final long CLICK_WAIT_MS = 500L;
    /** 칸을 훑을 때 바쁜 잠금 하나를 기다리는 한도. */
    private static final long PROBE_NANOS = TimeUnit.MILLISECONDS.toNanos(5);

    private static final ReentrantLock GATE = new ReentrantLock(true);
    private static final ArrayDeque<ReentrantLock> KEPT = new ArrayDeque<>();
    /** 만지는 플레이어 잠금을 일이 끝날 때까지 쥐는가. */
    private static boolean keep;
    private static boolean probing;
    private static boolean missed;
    /** 플러그인 창이 한 번이라도 만들어졌는가 — 아니면 접속 처리가 이 문을 들르지 않는다. */
    private static volatile boolean used;

    private PluginWindowGate() {}

    static final class Busy extends RuntimeException {
        static final Busy INSTANCE = new Busy();

        private Busy() { super("another thread is using this inventory", null, false, false); }
    }

    /** 플러그인 창이 만들어졌다. */
    public static void markUsed() { used = true; }

    /** 지금 스레드가 문 안인가. */
    static boolean mine() { return GATE.isHeldByCurrentThread(); }

    /** 지금 스레드가 {@link #whole} 안인가(칸 뒤의 잠금을 모두 쥐었다). */
    public static boolean inWhole() { return mine() && keep; }

    /**
     * 문을 잡아 둔다 — 플러그인이 "접속하지 않았다"를 보고 파일·창을 다루는 구간이 쓴다(그 구간과 창의 클릭·닫기·접속 이벤트가 끼지 않게). 같은 스레드가
     * {@link #leave} 로 놓는다.
     * @return 잡았는가
     */
    public static boolean enter(long waitMs) { return lock(GATE, TimeUnit.MILLISECONDS.toNanos(waitMs)); }

    public static void leave() { GATE.unlock(); }

    /**
     * probe 로 칸 뒤의 플레이어 잠금을 모두 모은 뒤 body 를 돌린다. 이미 이 안이면 바로 돈다.
     * @param waitMs 0 이면 기다리지 않는다(매 틱 하는 동기화 — 못 하면 다음 틱)
     * @return body 를 돌렸는가
     */
    public static boolean whole(Runnable probe, Runnable body, long waitMs) {
        if (inWhole()) {
            body.run();
            return true;
        }
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(waitMs);
        while (true) {
            if (!lock(GATE, deadline - System.nanoTime())) return false;
            try {
                keep = true;
                if (collect(probe)) {
                    body.run();
                    return true;
                }
            } finally {
                keep = false;
                while (!KEPT.isEmpty()) KEPT.pop().unlock();
                GATE.unlock();
            }
            if (System.nanoTime() >= deadline || Thread.currentThread().isInterrupted()) return false;
            java.util.concurrent.locks.LockSupport.parkNanos(ThreadLocalRandom.current().nextLong(200_000L, 2_000_000L));
        }
    }

    private static boolean collect(Runnable probe) {
        probing = true;
        missed = false;
        try {
            probe.run();
        } catch (Busy b) {
            return false;
        } catch (RuntimeException e) {
            // 플러그인 칸이 읽기에서 던졌다 — 같은 예외가 본 일에서 나고, 부른 쪽이 늘 하던 대로 처리한다
        } finally {
            probing = false;
        }
        return !missed;
    }

    /**
     * 플러그인 창의 일과 겹치지 않게만 돌린다(플레이어 잠금은 모으지 않는다): 창 닫기·접속 이벤트처럼 남의 코드가 오래 돌거나 다른 스레드를 기다릴 수 있는 일.
     * body 는 늘 돈다.
     * @return 문 안에서 돌았는가(한도 안에 못 들어갔으면 거짓)
     */
    public static boolean beside(Runnable body, long waitMs) {
        if (!used || mine()) {
            body.run();
            return true;
        }
        boolean in = lock(GATE, TimeUnit.MILLISECONDS.toNanos(waitMs));
        try {
            body.run();
        } finally {
            if (in) GATE.unlock();
        }
        return in;
    }

    /** 방금 닫은 창을 붙들어 두는 시간. */
    private static final long REMEMBER_NANOS = TimeUnit.SECONDS.toNanos(30);

    private record Closed(AbstractContainerMenu menu, long at) {}

    private static final ArrayDeque<Closed> CLOSED = new ArrayDeque<>();

    /**
     * 방금 닫은 플러그인 창과 그 뒤의 플러그인 객체를 잠깐 붙들어 둔다. 비추던 플레이어가 접속자 목록에 오른 뒤 접속 이벤트가 돌기 전에 창이 닫히면(Paper 에서는
     * 두 일이 한 구간이라 사이가 없다) 플러그인은 파일에 쓰지 않고 접속 이벤트에서 창의 내용을 옮기려 한다 — 약한 참조로 둔 그 객체가 그 사이 치워지지 않게.
     */
    public static void remember(AbstractContainerMenu menu) {
        long now = System.nanoTime();
        synchronized (CLOSED) {
            forget(now);
            if (CLOSED.isEmpty() || CLOSED.peekLast().menu != menu) CLOSED.add(new Closed(menu, now));
        }
    }

    private static void forget(long now) {
        while (!CLOSED.isEmpty() && now - CLOSED.peekFirst().at > REMEMBER_NANOS) CLOSED.poll();
    }

    /**
     * 문 안의 스레드가 플레이어 칸 잠금을 잡는다({@link MenuLock#acquire} 가 부른다). 한도까지 기다리고, 쥐는 구간이면 일이 끝날 때까지 함께 쥔다.
     * @return 잡았는가. 거짓이면 평소 규칙(R2)으로 판정한다
     */
    static boolean take(ReentrantLock lock, Player owner) {
        if (!lock.isHeldByCurrentThread()) {
            if (!lock(lock, probing ? PROBE_NANOS : TimeUnit.MILLISECONDS.toNanos(CLICK_WAIT_MS))) {
                if (!probing) return false;
                missed = true;
                throw Busy.INSTANCE;
            }
            if (!keep) return true;
            KEPT.push(lock);
        }
        lock.lock();
        return true;
    }

    /** 다른 잠금을 쓰는 물건(엔더 상자)을 만지기 전에: 쥐는 구간이면 그 주인의 칸 잠금도 쥔다 — 주인의 클릭이 그 잠금 안에서 돈다. */
    public static void touch(MenuLock owner) {
        if (owner == null || !mine() || !keep) return;
        owner.touch();
    }

    private static boolean lock(ReentrantLock lock, long nanos) {
        if (lock.tryLock()) return true;
        if (nanos <= 0) return false;
        try {
            return lock.tryLock(nanos, TimeUnit.NANOSECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
