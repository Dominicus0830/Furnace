// 이벤트 버스 구현. 등록 목록은 타입별로 두고, 발행할 구체 클래스마다 (상위 타입 포함) 처리기 배열을 미리 구워 둔다 —
// 등록이 바뀌면 구운 배열만 버린다. 발행은 배열 한 번 훑기라 잠금·할당이 없다.
package org.domi.furnace.server.plugin;

import java.lang.invoke.CallSite;
import java.lang.invoke.LambdaMetafactory;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Consumer;
import org.domi.furnace.api.DeprecatedApi;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.event.Event;
import org.domi.furnace.api.event.EventBus;
import org.domi.furnace.api.event.EventPriority;
import org.domi.furnace.api.event.EventSubscription;
import org.domi.furnace.api.event.Listener;
import org.domi.furnace.api.event.Subscribe;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.profiler.PluginProfiler;
import org.domi.furnace.api.profiler.Timing;
import org.domi.furnace.server.i18n.Lang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class EventBusImpl implements EventBus {

    private static final Logger log = LoggerFactory.getLogger("Furnace");
    private static final Handler[] NONE = new Handler[0];

    /** 등록된 처리기 하나. owner 는 리스너 객체(람다 등록이면 null). timing 은 /timings 측정 구간. */
    private record Handler(FurnacePlugin plugin, Class<?> type, EventPriority priority, boolean ignoreCancelled, Consumer<Event> fn,
                           Object owner, long order, String where, Timing timing) {}

    private final ConcurrentHashMap<Class<?>, List<Handler>> byType = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Class<?>, Handler[]> baked = new ConcurrentHashMap<>();
    private final AtomicLong order = new AtomicLong();
    /** 호출 통계. null 이면 꺼진 상태(발행 경로에는 null 검사 하나만 남는다). */
    private final Stats stats;
    /** 플러그인별 시간(/timings). 꺼져 있으면 발행 경로에 isRunning() 읽기 하나만 남는다. */
    private final PluginProfiler profiler;

    public EventBusImpl() { this(PluginProfiler.NONE); }

    public EventBusImpl(PluginProfiler profiler) { this(Stats.enabledByConfig(), profiler); }

    EventBusImpl(boolean statsOn) { this(statsOn, PluginProfiler.NONE); }

    EventBusImpl(boolean statsOn, PluginProfiler profiler) {
        this.stats = statsOn ? new Stats() : null;
        this.profiler = profiler;
    }

    /** 리스너 구간 이름: "이벤트 리스너클래스(패키지 뗌)[.메서드]". */
    private Timing timing(FurnacePlugin plugin, Class<?> type, Object listener, String method) {
        String name = type.getSimpleName() + " " + ProfiledScheduling.taskName(listener) + (method == null ? "" : "." + method);
        return profiler.timing(plugin, PluginProfiler.Kind.LISTENER, name);
    }

    @Override
    public void register(FurnacePlugin plugin, Listener listener) {
        Set<Method> methods = new HashSet<>();
        for (Class<?> c = listener.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) if (m.isAnnotationPresent(Subscribe.class)) methods.add(m);
        }
        for (Method m : methods) {
            Subscribe s = m.getAnnotation(Subscribe.class);
            if (m.getParameterCount() != 1 || !Event.class.isAssignableFrom(m.getParameterTypes()[0]) || Modifier.isStatic(m.getModifiers())) {
                log.error(Lang.t("event.subscribe-signature", plugin.name(), m));
                continue;
            }
            Consumer<Event> fn;
            try {
                fn = dispatcher(m, listener);
            } catch (Throwable t) {
                log.error(Lang.t("event.listener-inaccessible", plugin.name(), m), t);
                continue;
            }
            warnIfDeprecated(plugin, m.getParameterTypes()[0]);
            String where = listener.getClass().getName() + "." + m.getName();
            add(new Handler(plugin, m.getParameterTypes()[0], s.priority(), s.ignoreCancelled(), fn, listener, order.incrementAndGet(),
                    where, timing(plugin, m.getParameterTypes()[0], listener, m.getName())));
        }
    }

    /**
     * 리스너 메서드를 부르는 Consumer. 기본은 LambdaMetafactory 로 만든 호출 지점이라 JIT 가 직접 호출처럼 인라인할 수 있다.
     * 만들 수 없으면(접근 제한·특수 메서드) MethodHandle 로 돌아간다.
     */
    @SuppressWarnings("unchecked")
    private static Consumer<Event> dispatcher(Method m, Object listener) throws ReflectiveOperationException {
        Class<?> decl = m.getDeclaringClass();
        MethodHandles.Lookup lookup = MethodHandles.privateLookupIn(decl, MethodHandles.lookup());
        MethodHandle impl = lookup.unreflect(m);
        if (!decl.isInterface()) {
            try {
                CallSite site = LambdaMetafactory.metafactory(lookup, "accept", MethodType.methodType(Consumer.class, decl),
                        MethodType.methodType(void.class, Object.class), impl, MethodType.methodType(void.class, m.getParameterTypes()[0]));
                return (Consumer<Event>) site.getTarget().invoke(listener);
            } catch (Throwable t) {
                // 아래 MethodHandle 경로로 대체
            }
        }
        MethodHandle target = impl.bindTo(listener);
        return e -> {
            try {
                target.invoke(e);
            } catch (RuntimeException | Error ex) {
                throw ex;
            } catch (Throwable t) {
                throw new RuntimeException(t);
            }
        };
    }

    private final Set<Class<?>> deprecationWarned = ConcurrentHashMap.newKeySet();

    /** 폐기된 이벤트(@DeprecatedApi)에 처리기를 달면 클래스마다 한 번 알린다. */
    private void warnIfDeprecated(FurnacePlugin plugin, Class<?> type) {
        DeprecatedApi d = type.getAnnotation(DeprecatedApi.class);
        if (d == null || !deprecationWarned.add(type)) return;
        log.warn(Lang.t(d.replacement().isEmpty() ? "event.deprecated" : "event.deprecated-replaced", plugin.name(), type.getSimpleName(), d.since(), d.removeIn(), d.replacement()));
    }

    @Override
    @SuppressWarnings("unchecked")
    public <E extends Event> EventSubscription subscribe(FurnacePlugin plugin, Class<E> type, EventPriority priority, boolean ignoreCancelled,
                                                         Consumer<? super E> handler) {
        warnIfDeprecated(plugin, type);
        String where = handler.getClass().getName();
        Handler h = new Handler(plugin, type, priority, ignoreCancelled, e -> handler.accept((E) e), null, order.incrementAndGet(),
                where, timing(plugin, type, handler, null));
        add(h);
        return () -> remove(x -> x == h);
    }

    private void add(Handler h) {
        // 칸 잠금 안에서 넣는다 — remove 가 빈 목록의 키를 지우는 것과 엇갈려 처리기를 잃지 않게
        byType.compute(h.type(), (k, l) -> {
            List<Handler> out = l != null ? l : new CopyOnWriteArrayList<>();
            out.add(h);
            return out;
        });
        baked.clear();
        flagsAdded(h.type());
    }

    private void remove(java.util.function.Predicate<Handler> p) {
        boolean any = false;
        Set<Class<?>> removedTypes = new HashSet<>();
        for (var en : byType.entrySet()) {
            if (!en.getValue().removeIf(p)) continue;
            any = true;
            removedTypes.add(en.getKey());
            // 빈 목록의 키(이벤트 클래스)를 남기지 않는다 — 플러그인이 정의한 이벤트 클래스가 옛 클래스로더를 붙잡는다(A14-07)
            byType.computeIfPresent(en.getKey(), (k, l) -> l.isEmpty() ? null : l);
        }
        if (any) {
            baked.clear();
            flagsRemoved(removedTypes);
        }
    }

    /** 원인 사슬을 엔티티에 적어 둘 이벤트들 — 이 중 하나라도(상위 타입 구독 포함) 받는 처리기가 있으면 서버가 원인을 기록한다. */
    private static final Class<?>[] CAUSE_EVENTS = {
            org.domi.furnace.api.event.entity.EntityExplodeEvent.class, org.domi.furnace.api.event.block.BlockExplodeEvent.class,
            org.domi.furnace.api.event.entity.EntityDamageEvent.class, org.domi.furnace.api.event.entity.EntitySpawnEvent.class};

    /** 원인 기록이 필요한가(등록이 바뀔 때만 다시 센다 — 발화 경로는 필드 읽기 하나). */
    private volatile boolean wantsCause;

    public boolean wantsCause() { return wantsCause; }

    private boolean computeWantsCause() {
        for (var en : byType.entrySet()) {
            if (en.getValue().isEmpty()) continue;
            Class<?> t = en.getKey();
            for (Class<?> c : CAUSE_EVENTS) if (t.isAssignableFrom(c) || c.isAssignableFrom(t)) return true;
        }
        return false;
    }

    /**
     * 이벤트 종류 하나의 구독 여부 — hasSubscribers(type) 와 늘 같은 값을 volatile 필드 하나로 읽는다(맵 조회 없음).
     * 등록이 바뀔 때만(register·subscribe·해제·핫 리로드) 영향받는 필드만 다시 계산하므로, 그 호출이 돌아온 뒤 처음 읽는 값부터 새 등록을 반영한다.
     * 서버(PluginGameEvents)가 API 이벤트 클래스에 대해서만 만든다 — 플러그인이 정의한 클래스를 여기 쥐면 옛 클래스로더가 남는다(A14-07).
     */
    static final class Flag {
        private final Class<? extends Event> type;
        private volatile boolean on;

        private Flag(Class<? extends Event> type) { this.type = type; }

        /** hasSubscribers(type) 와 같은 값. */
        boolean on() { return on; }
    }

    // flags 는 flagLock 안에서만 만지고 읽는다 — 동시에 등록이 바뀌어도 마지막 재계산이 모든 등록을 본다
    private final Object flagLock = new Object();
    private final Map<Class<?>, Flag> flags = new java.util.HashMap<>();

    /** type 의 구독 여부 필드(API 이벤트 클래스용). 같은 종류는 같은 객체를 돌려준다. */
    Flag flag(Class<? extends Event> type) {
        synchronized (flagLock) {
            Flag f = flags.get(type);
            if (f == null) {
                f = new Flag(type);
                f.on = exists(type);
                flags.put(type, f);
            }
            return f;
        }
    }

    /** 처리기 하나가 type 에 더해진 뒤: 그 타입이 상위(같음 포함)이고 꺼져 있던 이벤트 필드만 존재 검사로 켠다(복사·정렬 없이 처리기를 하나 찾으면 끝). */
    private void flagsAdded(Class<?> type) {
        synchronized (flagLock) {
            for (Flag f : flags.values()) if (!f.on && type.isAssignableFrom(f.type)) f.on = exists(f.type);
            wantsCause = computeWantsCause();
        }
    }

    /** 처리기가 빠진 뒤: 빠진 타입의 하위 이벤트 필드만 존재 검사로 다시 계산한다. */
    private void flagsRemoved(Set<Class<?>> types) {
        synchronized (flagLock) {
            for (Flag f : flags.values()) {
                if (!f.on) continue;
                for (Class<?> t : types) {
                    if (t.isAssignableFrom(f.type)) { f.on = exists(f.type); break; }
                }
            }
            wantsCause = computeWantsCause();
        }
    }

    /** bake(type).length > 0 과 같은 값 — 처리기를 하나 찾으면 바로 멈춘다(복사·정렬 없음). */
    private boolean exists(Class<?> type) {
        Set<Class<?>> seen = new HashSet<>();
        Deque<Class<?>> todo = new ArrayDeque<>();
        todo.add(type);
        while (!todo.isEmpty()) {
            Class<?> c = todo.poll();
            if (c == null || !seen.add(c)) continue;
            List<Handler> l = byType.get(c);
            if (l != null && !l.isEmpty()) return true;
            if (c.getSuperclass() != null) todo.add(c.getSuperclass());
            for (Class<?> i : c.getInterfaces()) todo.add(i);
        }
        return false;
    }

    @Override
    public void unregister(Listener listener) { remove(h -> h.owner() == listener); }

    /**
     * 그 플러그인의 처리기를 모두 뗀다. 처리기가 없어도 구운 표·경고 기록은 비운다 — 구독 없이 자기 이벤트를 발화만 한 플러그인의
     * 이벤트 클래스(구운 표의 키)나 경고한 처리기가 핫 리로드 뒤 옛 클래스로더를 붙잡지 않게(A14-07).
     */
    @Override
    public void unregisterAll(FurnacePlugin plugin) {
        remove(h -> h.plugin() == plugin);
        baked.clear();
        monitorWarned.removeIf(h -> h.plugin() == plugin);
        deprecationWarned.removeIf(c -> PluginManagerImpl.pluginOf(c) == plugin);
        if (stats != null) stats.forget(plugin);
    }

    @Override
    public boolean hasSubscribers(Class<? extends Event> type) { return handlers(type).length > 0; }

    private Handler[] handlers(Class<?> type) {
        Handler[] hs = baked.get(type);
        // computeIfAbsent: 등록이 바뀌어 baked.clear() 되는 사이에 낡은 목록을 구워 넣는 경합을 막는다(clear 는 같은 칸 잠금을 기다린다)
        return hs != null ? hs : baked.computeIfAbsent(type, this::bake);
    }

    /** 이 클래스와 모든 상위 클래스·인터페이스에 등록된 처리기를 우선순위·등록 순서로. */
    private Handler[] bake(Class<?> type) {
        List<Handler> out = new ArrayList<>();
        Set<Class<?>> seen = new HashSet<>();
        Deque<Class<?>> todo = new ArrayDeque<>();
        todo.add(type);
        while (!todo.isEmpty()) {
            Class<?> c = todo.poll();
            if (c == null || !seen.add(c)) continue;
            List<Handler> l = byType.get(c);
            if (l != null) out.addAll(l);
            if (c.getSuperclass() != null) todo.add(c.getSuperclass());
            for (Class<?> i : c.getInterfaces()) todo.add(i);
        }
        if (out.isEmpty()) return NONE;
        out.sort(Comparator.comparing(Handler::priority).thenComparingLong(Handler::order));
        return out.toArray(NONE);
    }

    @Override
    public <E extends Event> E call(E event) {
        Handler[] hs = handlers(event.getClass());
        if (stats != null || profiler.isRunning()) return callTimed(event, hs);
        for (Handler h : hs) {
            if (h.ignoreCancelled() && event instanceof Cancellable c && c.isCancelled()) continue;
            if (h.priority() == EventPriority.MONITOR && event.isSimulated()) continue;
            if (!h.plugin().isEnabled()) continue;
            invokeChecked(h, event);
        }
        return event;
    }

    private final Set<Handler> monitorWarned = ConcurrentHashMap.newKeySet();

    /** 취소 상태를 바꾼 플러그인을 이벤트에 적는다. MONITOR 는 관찰 전용이라 바꾸면 그 처리기마다 한 번 경고한다. */
    private void invokeChecked(Handler h, Event event) {
        if (!(event instanceof Cancellable c)) {
            invoke(h, event);
            return;
        }
        boolean before = c.isCancelled();
        invoke(h, event);
        if (c.isCancelled() == before) return;
        event.recordCanceller(before ? null : nameOf(h.plugin()));
        // 꺼진 뒤(unregisterAll 뒤 돌던 발화)에는 기록하지 않는다 — 경고 집합이 옛 처리기를 다시 쥐지 않게
        if (h.priority() == EventPriority.MONITOR && h.plugin().isEnabled() && monitorWarned.add(h)) {
            log.warn(Lang.t("event.monitor-changed", h.plugin().name(), h.where(), event.eventName()));
        }
    }

    private static String nameOf(FurnacePlugin plugin) {
        try {
            return plugin.name();
        } catch (RuntimeException ex) {   // 설명이 없는 플러그인 객체(시험용)
            return plugin.getClass().getName();
        }
    }

    private void invoke(Handler h, Event event) {
        try {
            h.fn().accept(event);
        } catch (Throwable t) {
            // Bukkit: "Could not pass event X to Plugin vY"
            String who;
            try {
                who = h.plugin().description().fullName();
            } catch (RuntimeException ex) {   // 설명이 없는 플러그인 객체여도 로그 때문에 발행이 끊기면 안 된다
                who = h.plugin().getClass().getName();
            }
            log.error("Could not pass event {} to {}", event.eventName(), who, t);
        }
    }

    /** 통계나 프로파일러가 켜졌을 때의 발행 경로. 처리 순서·취소·예외 처리는 call 과 같고, 시간만 잰다. */
    private <E extends Event> E callTimed(E event, Handler[] hs) {
        Stats stats = this.stats;
        long start = stats != null ? System.nanoTime() : 0;
        Handler slow = null;
        long slowNs = -1;
        for (Handler h : hs) {
            if (h.ignoreCancelled() && event instanceof Cancellable c && c.isCancelled()) continue;
            if (h.priority() == EventPriority.MONITOR && event.isSimulated()) continue;
            if (!h.plugin().isEnabled()) continue;
            long t0 = stats != null ? System.nanoTime() : 0;
            long token = h.timing().start();
            invokeChecked(h, event);
            h.timing().stop(token);
            if (stats == null) continue;
            long dt = System.nanoTime() - t0;
            if (h.plugin().isEnabled()) stats.listener(h, dt);
            if (dt > slowNs) { slowNs = dt; slow = h; }
        }
        if (stats == null) return event;
        long total = System.nanoTime() - start;
        stats.record(event.getClass(), total);
        if (total > Stats.SLOW_NS) {
            log.warn(Lang.t("event.slow", event.eventName(), Stats.ms(total), slow == null ? Lang.t("event.none") : slow.plugin().name() + " " + slow.where()));
        }
        return event;
    }

    // 테스트 전용 조회
    long statCount(Class<?> type) { return stats == null ? 0 : stats.count(type); }
    long statTotalNs(Class<?> type) { return stats == null ? 0 : stats.totalNs(type); }
    long statMaxNs(Class<?> type) { return stats == null ? 0 : stats.maxNs(type); }

    /** 이벤트 종류별 호출 통계와 리스너별 누적 시간. 발행 스레드들이 동시에 쓰므로 LongAdder·ConcurrentHashMap 을 쓴다. */
    private static final class Stats {
        static final long SLOW_NS = 20_000_000L;
        private static final long REPORT_PERIOD_S = 30;

        private static final class TypeStat {
            final LongAdder count = new LongAdder();
            final LongAdder totalNs = new LongAdder();
            final AtomicLong maxNs = new AtomicLong();
        }

        private final ConcurrentHashMap<Class<?>, TypeStat> types = new ConcurrentHashMap<>();
        private final ConcurrentHashMap<Handler, LongAdder> listeners = new ConcurrentHashMap<>();

        Stats() {
            ScheduledExecutorService ses = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "furnace-event-stats");
                t.setDaemon(true);
                return t;
            });
            ses.scheduleAtFixedRate(this::reportSafely, REPORT_PERIOD_S, REPORT_PERIOD_S, TimeUnit.SECONDS);
        }

        /** 켜짐 설정: -Dfurnace.tickstats=true 또는 환경변수 FURNACE_TICKSTATS 가 있을 때. */
        static boolean enabledByConfig() {
            return Boolean.getBoolean("furnace.tickstats") || System.getenv("FURNACE_TICKSTATS") != null;
        }

        static String ms(long ns) { return String.format(Locale.ROOT, "%.2f", ns / 1e6); }

        void record(Class<?> type, long ns) {
            TypeStat t = types.computeIfAbsent(type, k -> new TypeStat());
            t.count.increment();
            t.totalNs.add(ns);
            t.maxNs.accumulateAndGet(ns, Math::max);
        }

        void listener(Handler h, long ns) {
            listeners.computeIfAbsent(h, k -> new LongAdder()).add(ns);
        }

        void forget(FurnacePlugin plugin) {
            listeners.keySet().removeIf(h -> h.plugin() == plugin);
            types.keySet().removeIf(c -> PluginManagerImpl.pluginOf(c) == plugin);
        }

        long count(Class<?> type) { TypeStat t = types.get(type); return t == null ? 0 : t.count.sum(); }
        long totalNs(Class<?> type) { TypeStat t = types.get(type); return t == null ? 0 : t.totalNs.sum(); }
        long maxNs(Class<?> type) { TypeStat t = types.get(type); return t == null ? 0 : t.maxNs.get(); }

        private void reportSafely() {
            try {
                report();
            } catch (Throwable t) {
                log.warn(Lang.t("event.stats-failed"), t);
            }
        }

        /** 총 시간 상위 5개 이벤트 종류를 한 줄씩 출력한다. */
        private void report() {
            types.entrySet().stream()
                    .sorted(Comparator.comparingLong((Map.Entry<Class<?>, TypeStat> e) -> e.getValue().totalNs.sum()).reversed())
                    .limit(5)
                    .forEach(e -> log.info(Lang.t("event.stats-line", e.getKey().getSimpleName(), e.getValue().count.sum(), ms(e.getValue().totalNs.sum()), ms(e.getValue().maxNs.get()))));
        }
    }
}
