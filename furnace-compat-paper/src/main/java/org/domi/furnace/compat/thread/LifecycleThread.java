// 플러그인 수명 주기 구간(onLoad·onEnable·onDisable·월드 공개) 표시 — Paper 에서는 이 일들이 주 스레드에서 돌아 동기 이벤트를 불러도 된다.
// PrimaryThread 와 달리 스레드 소유 판정(NMS 직접 접근·region 빌림)에는 쓰지 않는다: 시작 중에도 region 이 돌 수 있어 그 표시는 위험하다.
// 쓰는 곳은 동기 이벤트 스레드 규칙(SimplePluginManager.callEvent) 하나다.
package org.domi.furnace.compat.thread;

/** 수명 주기 구간 표시. try-with-resources 로 닫는다(겹쳐 들어와도 된다). */
public final class LifecycleThread {

    private static final ThreadLocal<int[]> DEPTH = ThreadLocal.withInitial(() -> new int[1]);

    private LifecycleThread() {}

    public static Scope enter() {
        DEPTH.get()[0]++;
        return Scope.INSTANCE;
    }

    /** 지금 스레드가 수명 주기 구간 안인가. */
    public static boolean active() { return DEPTH.get()[0] > 0; }

    /** {@link #enter()} 의 닫는 손잡이. */
    public static final class Scope implements AutoCloseable {
        private static final Scope INSTANCE = new Scope();

        private Scope() {}

        @Override
        public void close() {
            int[] d = DEPTH.get();
            if (d[0] > 0) d[0]--;
        }
    }
}
