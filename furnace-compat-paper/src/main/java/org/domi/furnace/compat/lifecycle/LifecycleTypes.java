// Paper 수명주기 사건 종류의 구현(Paper 1.21.1 의 LifecycleEventTypeProviderImpl·MonitorableLifecycleEventType·PrioritizableLifecycleEventType 와 같은 규칙).
// 감시형: 보통 처리기는 등록 순서대로 감시 처리기들 앞에 끼고, 감시 처리기는 맨 뒤에 붙는다.
// 우선형: 우선순위 작은 것 먼저(같으면 등록 순서 — 안정 정렬), 감시(monitor)는 맨 뒤.
package org.domi.furnace.compat.lifecycle;

import io.papermc.paper.plugin.lifecycle.event.LifecycleEvent;
import io.papermc.paper.plugin.lifecycle.event.LifecycleEventOwner;
import io.papermc.paper.plugin.lifecycle.event.handler.LifecycleEventHandler;
import io.papermc.paper.plugin.lifecycle.event.handler.configuration.LifecycleEventHandlerConfiguration;
import io.papermc.paper.plugin.lifecycle.event.handler.configuration.MonitorLifecycleEventHandlerConfiguration;
import io.papermc.paper.plugin.lifecycle.event.handler.configuration.PrioritizedLifecycleEventHandlerConfiguration;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEventType;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalInt;
import java.util.function.Consumer;
import java.util.function.Predicate;

public final class LifecycleTypes {

    private LifecycleTypes() {}

    /** Paper LifecycleEventTypeProvider 자리(LifecycleEvents 가 쓴다). */
    public static final Provider PROVIDER = new Provider();

    public static final class Provider {
        private Provider() {}

        public <O extends LifecycleEventOwner, E extends LifecycleEvent> LifecycleEventType.Monitorable<O, E> monitor(String name, Class<? extends O> ownerType) {
            return new Monitorable<>(name, ownerType);
        }

        public <O extends LifecycleEventOwner, E extends LifecycleEvent> LifecycleEventType.Prioritizable<O, E> prioritized(String name, Class<? extends O> ownerType) {
            return new Prioritizable<>(name, ownerType);
        }
    }

    /** 등록된 처리기 하나. */
    public record Registered<O extends LifecycleEventOwner, E extends LifecycleEvent>(O owner, Config<O, E> config) {
        public LifecycleEventHandler<? super E> handler() { return config.handler(); }
    }

    /** 사건 종류의 공통 바탕. 처리기 목록은 서버 전체에서 하나다(Paper 처럼 정적). */
    public abstract static class Type<O extends LifecycleEventOwner, E extends LifecycleEvent, C extends LifecycleEventHandlerConfiguration<O>>
            implements LifecycleEventType<O, E, C> {

        private final String name;
        private final Class<? extends O> ownerType;
        protected final List<Registered<O, E>> handlers = new ArrayList<>();

        protected Type(String name, Class<? extends O> ownerType) {
            this.name = name;
            this.ownerType = ownerType;
            LifecycleRunner.addEventType(this);
        }

        @Override
        public String name() { return name; }

        final void tryRegister(O owner, Config<O, E> config) {
            if (!ownerType.isInstance(owner)) {
                throw new IllegalArgumentException("You cannot register the lifecycle event '" + name + "' on " + owner);
            }
            synchronized (handlers) {
                register(owner, config);
            }
        }

        protected abstract void register(O owner, Config<O, E> config);

        public boolean hasHandlers() {
            synchronized (handlers) {
                return !handlers.isEmpty();
            }
        }

        /** 처리기를 차례대로(목록을 복사해 — 처리기가 다른 처리기를 걸어도 이번 차례에는 안 든다). */
        void forEachHandler(Consumer<Registered<O, E>> consumer, Predicate<Registered<O, E>> predicate) {
            List<Registered<O, E>> copy;
            synchronized (handlers) {
                copy = List.copyOf(handlers);
            }
            for (Registered<O, E> h : copy) if (predicate.test(h)) consumer.accept(h);
        }

        void removeMatching(Predicate<Registered<O, E>> predicate) {
            synchronized (handlers) {
                handlers.removeIf(predicate);
            }
        }

        @Override
        public String toString() { return "LifecycleEventType{" + name + "}"; }
    }

    static final class Monitorable<O extends LifecycleEventOwner, E extends LifecycleEvent>
            extends Type<O, E, MonitorLifecycleEventHandlerConfiguration<O>> implements LifecycleEventType.Monitorable<O, E> {

        private int nonMonitorIdx;

        Monitorable(String name, Class<? extends O> ownerType) { super(name, ownerType); }

        @Override
        public MonitorLifecycleEventHandlerConfiguration<O> newHandler(LifecycleEventHandler<? super E> handler) {
            return new MonitorConfig<>(handler, this);
        }

        @Override
        protected void register(O owner, Config<O, E> config) {
            if (!(config instanceof MonitorConfig<O, E> monitor)) {
                throw new IllegalArgumentException("Configuration must be a MonitorLifecycleEventHandlerConfiguration");
            }
            Registered<O, E> r = new Registered<>(owner, config);
            if (!monitor.isMonitor()) {
                handlers.add(nonMonitorIdx, r);
                nonMonitorIdx++;
            } else {
                handlers.add(r);
            }
        }

        @Override
        void removeMatching(Predicate<Registered<O, E>> predicate) {
            synchronized (handlers) {
                // 지운 보통 처리기 수만큼 끼울 자리를 당긴다(Paper 는 자리를 당기지 않아 지운 뒤 감시 처리기 뒤에 끼는 일이 있다 — 차례 규칙을 지킨다)
                int removedBefore = 0;
                for (int i = 0; i < nonMonitorIdx && i < handlers.size(); i++) if (predicate.test(handlers.get(i))) removedBefore++;
                handlers.removeIf(predicate);
                nonMonitorIdx -= removedBefore;
            }
        }
    }

    static final class Prioritizable<O extends LifecycleEventOwner, E extends LifecycleEvent>
            extends Type<O, E, PrioritizedLifecycleEventHandlerConfiguration<O>> implements LifecycleEventType.Prioritizable<O, E> {

        /** 우선순위 작은 것 먼저, 감시(빈 값)는 맨 뒤 — Paper COMPARATOR 와 같다. */
        private static final Comparator<Registered<?, ?>> ORDER = Comparator.comparing(h -> ((PrioritizedConfig<?, ?>) h.config()).priority(), (a, b) -> {
            if (a.equals(b)) return 0;
            if (a.isEmpty()) return 1;
            if (b.isEmpty()) return -1;
            return Integer.compare(a.getAsInt(), b.getAsInt());
        });

        Prioritizable(String name, Class<? extends O> ownerType) { super(name, ownerType); }

        @Override
        public PrioritizedLifecycleEventHandlerConfiguration<O> newHandler(LifecycleEventHandler<? super E> handler) {
            return new PrioritizedConfig<>(handler, this);
        }

        @Override
        protected void register(O owner, Config<O, E> config) {
            if (!(config instanceof PrioritizedConfig<?, ?>)) {
                throw new IllegalArgumentException("Configuration must be a PrioritizedLifecycleEventHandlerConfiguration");
            }
            handlers.add(new Registered<>(owner, config));
            handlers.sort(ORDER);
        }
    }

    // ---- 처리기 설정

    public abstract static class Config<O extends LifecycleEventOwner, E extends LifecycleEvent> implements LifecycleEventHandlerConfiguration<O> {
        private final LifecycleEventHandler<? super E> handler;
        private final Type<O, E, ?> type;

        Config(LifecycleEventHandler<? super E> handler, Type<O, E, ?> type) {
            this.handler = handler;
            this.type = type;
        }

        /** Paper registerFrom: 주인 형을 확인하고 그 종류에 건다. */
        public final void registerFrom(O owner) { type.tryRegister(owner, this); }

        public LifecycleEventHandler<? super E> handler() { return handler; }
    }

    static final class MonitorConfig<O extends LifecycleEventOwner, E extends LifecycleEvent> extends Config<O, E>
            implements MonitorLifecycleEventHandlerConfiguration<O> {
        private boolean monitor;

        MonitorConfig(LifecycleEventHandler<? super E> handler, Type<O, E, ?> type) { super(handler, type); }

        boolean isMonitor() { return monitor; }

        @Override
        public MonitorLifecycleEventHandlerConfiguration<O> monitor() {
            monitor = true;
            return this;
        }
    }

    static final class PrioritizedConfig<O extends LifecycleEventOwner, E extends LifecycleEvent> extends Config<O, E>
            implements PrioritizedLifecycleEventHandlerConfiguration<O> {
        private OptionalInt priority = OptionalInt.of(0);

        PrioritizedConfig(LifecycleEventHandler<? super E> handler, Type<O, E, ?> type) { super(handler, type); }

        OptionalInt priority() { return priority; }

        @Override
        public PrioritizedLifecycleEventHandlerConfiguration<O> priority(int priority) {
            this.priority = OptionalInt.of(priority);
            return this;
        }

        @Override
        public PrioritizedLifecycleEventHandlerConfiguration<O> monitor() {
            this.priority = OptionalInt.empty();
            return this;
        }
    }
}
