// "주 스레드" 판정 — Bukkit 플러그인이 sync API 를 불러도 되는 곳(Bukkit.isPrimaryThread()).
// Furnace 에는 주 스레드가 따로 없다: 전역 스레드가 가장 가깝고, region 스레드에서 도는 옛 플러그인 코드(이벤트 리스너 등)는
// 호환 계층이 enter() 로 표시한다. 호환 계층이 직접 돌리는 동기 작업·명령은 이미 표시돼 있다.
// 전역 스레드에서 enter() 하면 region 빌림 구간(GlobalScheduler#openRegionAccess)도 함께 연다: 표시된 옛 코드가 블록·엔티티를
// 동기로 만지면 그 region 을 틱 사이에 잠깐 빌려 와(가장 바깥 표시가 닫힐 때 돌려준다) Bukkit 의 주 스레드처럼 곧바로 읽고 쓴다.
package org.domi.furnace.compat.thread;

import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.concurrent.ThreadOwner;
import org.domi.furnace.api.sched.GlobalScheduler;

public final class PrimaryThread {

    private static final ThreadLocal<int[]> DEPTH = ThreadLocal.withInitial(() -> new int[1]);
    /** 가장 바깥 enter() 가 연 region 빌림 구간(전역 스레드에서만, 아니면 없음). */
    private static final ThreadLocal<GlobalScheduler.RegionAccess> ACCESS = new ThreadLocal<>();

    /** {@link #section()} 의 깊이. */
    private static final ThreadLocal<int[]> SECTION = ThreadLocal.withInitial(() -> new int[1]);
    /** 가장 바깥 구간이 닫힐 때 할 일({@link #atEnd}). 없으면 비어 있다. */
    private static final ThreadLocal<java.util.ArrayList<Runnable>> AT_END = new ThreadLocal<>();
    /** region 스레드에서 동기 이벤트를 내는 중인 깊이. 플러그인에게만 주 스레드로 보이고 {@link #isPrimary()} 는 바뀌지 않는다. */
    private static final ThreadLocal<int[]> REGION_EVENT = ThreadLocal.withInitial(() -> new int[1]);

    private PrimaryThread() {}

    /**
     * 지금 스레드의 가장 바깥 구간({@link #enter()} 표시나 {@link #section()})이 닫힐 때 task 를 한 번 돌린다(넣은 순서대로, region 을 돌려주기 전에).
     * 구간 밖이면 넣지 않고 거짓.
     * 플러그인의 동기 코드 한 구간 동안만 유효한 자리(플레이어 저장 파일의 자리 등)를 놓는 데 쓴다.
     */
    public static boolean atEnd(Runnable task) {
        if (DEPTH.get()[0] == 0 && SECTION.get()[0] == 0) return false;
        var list = AT_END.get();
        if (list == null) AT_END.set(list = new java.util.ArrayList<>(2));
        list.add(task);
        return true;
    }

    /**
     * {@link #atEnd} 의 구간만 연다: 동기 이벤트 처리기 하나처럼 {@link #isPrimary()} 는 바꾸지 않지만 Paper 에서는 주 스레드의 한 구간인 곳.
     * 안에서 {@link #enter()} 가 열리고 닫혀도 구간은 이것이 닫힐 때 끝난다.
     */
    public static Section section() {
        SECTION.get()[0]++;
        return Section.INSTANCE;
    }

    /** {@link #section()} 의 닫는 손잡이. */
    public static final class Section implements AutoCloseable {
        private static final Section INSTANCE = new Section();

        private Section() {}

        @Override
        public void close() {
            if (--SECTION.get()[0] == 0 && DEPTH.get()[0] == 0) runAtEnd();
        }
    }

    private static void runAtEnd() {
        var list = AT_END.get();
        if (list == null) return;
        AT_END.remove();
        for (Runnable r : list) {
            try {
                r.run();
            } catch (RuntimeException e) {   // 하나가 던져도 나머지 자리는 놓는다
                System.getLogger("FurnaceCompat").log(System.Logger.Level.WARNING, "end-of-scope task failed", e);
            }
        }
    }

    /**
     * Paper 에서 동기 이벤트 처리기는 주 스레드라 {@code Bukkit.isPrimaryThread()} 가 true 다. region 스레드에서 false 면
     * 플러그인(Skript)이 callSync 로 전역에 넘기고 기다리다가 그 region 을 빌리려는 전역과 서로 기다린다.
     * 호환 계층의 넘기기 판단(명령 dispatch 등)은 {@link #isPrimary()} 그대로라 전역으로 간다. 닫을 때까지만 유효하다.
     */
    public static EventScope markRegionEvent() {
        REGION_EVENT.get()[0]++;
        return EventScope.INSTANCE;
    }

    /** {@link #markRegionEvent()} 구간 안인가. */
    public static boolean inRegionEvent() { return REGION_EVENT.get()[0] > 0; }

    /** {@link #markRegionEvent()} 의 닫는 손잡이. */
    public static final class EventScope implements AutoCloseable {
        private static final EventScope INSTANCE = new EventScope();

        private EventScope() {}

        @Override
        public void close() { REGION_EVENT.get()[0]--; }
    }

    /** 이 스레드를 "주 스레드"로 표시한다. try-with-resources 로 닫는다(겹쳐 들어와도 된다). */
    public static Scope enter() {
        int[] d = DEPTH.get();
        GlobalScheduler.RegionAccess held = ACCESS.get();
        if (d[0] > 0 && held != null && !held.isOpen()) {   // 닫지 않은 표시가 남았고 서버가 그 구간을 이미 닫았다 — 새로 시작한다
            d[0] = 0;
            ACCESS.remove();
            if (SECTION.get()[0] == 0) runAtEnd();
        }
        if (d[0]++ == 0) {
            GlobalScheduler.RegionAccess a = openAccess();
            if (a != GlobalScheduler.RegionAccess.NONE) ACCESS.set(a);
        }
        return Scope.INSTANCE;
    }

    /**
     * 작업을 {@link #enter()} 표시 안에서 돌리는 것으로 감싼다 — Paper 의 "주 스레드 실행기"(MinecraftServer·청크 실행기·MCUtil)에 맡긴 일이 전역
     * 스레드에서 돌 때 주 스레드처럼 남의 region 청크를 만질 수 있게(Dynmap 의 청크 직렬화).
     */
    public static Runnable marked(Runnable task) {
        java.util.Objects.requireNonNull(task, "task");
        return () -> {
            try (Scope ignored = enter()) {
                task.run();
            }
        };
    }

    /** 네트워크 스레드에서: {@link #enter()} 표시를 잠깐 가리고 작업을 돌린다(표시 없이 돌아야 하는 처리기용). 전역 스레드의 빌림 구간은 건드리지 않는다. */
    public static void withoutMark(Runnable task) {
        int[] d = DEPTH.get();
        int held = d[0];
        d[0] = 0;
        try {
            task.run();
        } finally {
            d[0] = held;
        }
    }

    /** 전역 스레드면 region 빌림 구간을 연다(서버가 없거나 다른 스레드면 빈 손잡이). */
    private static GlobalScheduler.RegionAccess openAccess() {
        try {
            return Furnace.server().scheduler().global().openRegionAccess();
        } catch (IllegalStateException e) {
            return GlobalScheduler.RegionAccess.NONE;
        }
    }

    /** 표시된 구간 안이거나 전역 스레드인가. 서버가 아직 없으면 표시만 본다. */
    public static boolean isPrimary() {
        if (DEPTH.get()[0] > 0) return true;
        Furnace server;
        try {
            server = Furnace.server();
        } catch (IllegalStateException e) {
            return false;
        }
        return isGlobalThread(server);
    }

    /** 지금 스레드가 전역 스레드인가. */
    public static boolean isGlobalThread(Furnace server) {
        return server.scheduler().global() instanceof ThreadOwner o && o.isOwnerThread();
    }

    /** {@link #enter()} 의 닫는 손잡이. */
    public static final class Scope implements AutoCloseable {
        private static final Scope INSTANCE = new Scope();

        private Scope() {}

        @Override
        public void close() {
            int[] d = DEPTH.get();
            if (d[0] > 0 && --d[0] == 0) {
                if (SECTION.get()[0] == 0) runAtEnd();
                GlobalScheduler.RegionAccess a = ACCESS.get();
                if (a != null) {
                    ACCESS.remove();
                    a.close();   // 빌린 region 을 모두 돌려준다
                }
            }
        }
    }
}
