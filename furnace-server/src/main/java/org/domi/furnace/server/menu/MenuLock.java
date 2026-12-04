// 플레이어 메뉴 잠금(이식 다리 설계 docs/roadmap/port-bridge-2026-11-27.md 6.1, 재검토 조건 1): 메뉴 상태(remote·stateId·커서·인벤토리)를
// 지키는 잠금은 이 도우미 하나로만 잡는다. 스레드마다 쥔 잠금을 기록해(MenuLockScope) 다른 플레이어 잠금을 겹쳐 잡는 조건(R2)을 본다.
package org.domi.furnace.server.menu;

import java.util.concurrent.locks.ReentrantLock;
import org.domi.furnace.api.concurrent.ThreadOwnershipException;
import org.domi.furnace.server.entity.Player;

/**
 * 한 플레이어의 메뉴 잠금. 쓰는 법은 한 가지다:
 * <pre>{@code try (var held = p.menuLock().hold()) { ... } }</pre>
 * <ul>
 *   <li>같은 스레드가 다시 잡으면 재진입(바닐라 클릭 처리 안에서 부른 플러그인 코드).</li>
 *   <li><b>R2</b> — 이미 다른 플레이어 X 의 잠금을 쥔 채 플레이어 Y 의 잠금을 <b>기다려야</b> 하면 지금 스레드가 X 와 Y 를 둘 다 가진 region 스레드여야
 *       한다(집 region 이 같다). 아니면 {@link ThreadOwnershipException}. Y 의 잠금이 비어 있어 기다림 없이 바로 잡히면 통과한다 — 기다리지 않는 스레드는
 *       기다림의 고리에 들 수 없다(플러그인 GUI 클릭 안에서 다른 플레이어에게 /give 하는 꼴이 평소처럼 된다). 그래서 잠금 쥔 채 기다리는 스레드는 늘
 *       R2 를 만족하고, 서로 반대 순서로 기다리는 고리가 생기지 않는다.</li>
 *   <li><b>R1</b>(잠금을 쥔 채 다른 스레드를 기다리지 않는다)은 부르는 쪽 규칙이다 — 블록 매인 메뉴는 잠그기 전에 그 칸 주인 region 으로 먼저 넘긴다.</li>
 * </ul>
 * 서버 코드는 이 잠금을 {@code synchronized} 로 잡지 않는다({@code MenuLockStaticTest} 가 소스로 확인).
 */
public final class MenuLock {

    private final ReentrantLock lock;
    private final Player owner;
    private final Held held = new Held();

    /** lock 은 그 플레이어 인벤토리의 칸 잠금({@code PlayerInventory.slotLock}) — 메뉴 묶음 동안 칸 하나씩 읽고 쓰는 쪽도 기다린다(예전 모니터와 같은 배제). */
    public MenuLock(Player owner, ReentrantLock lock) {
        this.owner = owner;
        this.lock = lock;
    }

    /** 잠그고, 닫으면 푸는 손잡이(할당 없음 — 잠금마다 하나). */
    public Held hold() {
        Scope s = SCOPE.get();
        if (s.size == 0 || lock.isHeldByCurrentThread()) {
            lock.lock();   // 첫 잠금·재진입
        } else if (!lock.tryLock()) {
            // 다른 플레이어 잠금을 쥔 채 기다려야 한다 — R2 가 맞을 때만(기다림 없이 바로 잡히면 고리를 만들 수 없어 위에서 통과)
            checkNesting(s);
            lock.lock();
        }
        s.push(this);
        return held;
    }

    /** 지금 스레드가 이 잠금을 쥐었는가. */
    public boolean isHeldByCurrentThread() { return lock.isHeldByCurrentThread(); }

    /** 잠금 주인 플레이어. */
    public Player owner() { return owner; }

    /** 지금 스레드가 쥔 메뉴 잠금이 하나라도 있는가(MenuLockScope). */
    public static boolean anyHeldByCurrentThread() { return SCOPE.get().size > 0; }

    /** R2: 이미 쥔 다른 플레이어 잠금이 있으면 지금 스레드가 그들과 이 잠금 주인을 모두 가진 region 스레드여야 한다. */
    private void checkNesting(Scope s) {
        for (int i = 0; i < s.size; i++) {
            MenuLock h = s.stack[i];
            if (h == this || h.owner == owner) continue;
            if (!ownsHome(h.owner) || !ownsHome(owner)) {
                throw new ThreadOwnershipException("menu lock: this thread already holds the menu lock of " + name(h.owner) + " and cannot also take the menu lock of "
                        + name(owner) + " - both players must stand in the region of this thread (different regions could wait for each other); schedule the"
                        + " work on that player's own scheduler (current thread: " + Thread.currentThread().getName() + ")");
            }
        }
    }

    private static boolean ownsHome(Player p) { return p != null && p.isOnOwnerThread(); }

    private static String name(Player p) { return p == null ? "?" : p.name(); }

    /** {@link #hold()} 의 결과. 닫으면 풀린다(try-with-resources). */
    public final class Held implements AutoCloseable {
        private Held() {}

        @Override
        public void close() {
            try {
                SCOPE.get().pop(MenuLock.this);
            } finally {
                lock.unlock();
            }
        }
    }

    /** 스레드가 쥔 메뉴 잠금(쌓기). 설계의 MenuLockScope. */
    private static final ThreadLocal<Scope> SCOPE = ThreadLocal.withInitial(Scope::new);

    private static final class Scope {
        MenuLock[] stack = new MenuLock[4];
        int size;

        void push(MenuLock l) {
            if (size == stack.length) stack = java.util.Arrays.copyOf(stack, size * 2);
            stack[size++] = l;
        }

        void pop(MenuLock l) {
            // try-with-resources 라 늘 맨 위가 l 이다 — 아니면 잠금 쌓기가 깨진 것(풀기 전에 알린다)
            if (size == 0 || stack[size - 1] != l) throw new IllegalStateException("menu lock released out of order");
            stack[--size] = null;
        }
    }
}
