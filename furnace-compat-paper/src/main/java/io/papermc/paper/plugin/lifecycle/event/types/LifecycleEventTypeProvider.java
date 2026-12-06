package io.papermc.paper.plugin.lifecycle.event.types;

import io.papermc.paper.plugin.lifecycle.event.LifecycleEvent;
import io.papermc.paper.plugin.lifecycle.event.LifecycleEventOwner;

/** Paper 내부: 사건 종류를 만드는 곳. Paper 는 ServiceLoader 로 서버 구현을 찾고, Furnace 는 호환 계층 구현을 바로 쓴다. */
interface LifecycleEventTypeProvider {

    LifecycleEventTypeProvider INSTANCE = new LifecycleEventTypeProvider() {
        @Override
        public <O extends LifecycleEventOwner, E extends LifecycleEvent> LifecycleEventType.Monitorable<O, E> monitor(String name, Class<? extends O> ownerType) {
            return org.domi.furnace.compat.lifecycle.LifecycleTypes.PROVIDER.monitor(name, ownerType);
        }

        @Override
        public <O extends LifecycleEventOwner, E extends LifecycleEvent> LifecycleEventType.Prioritizable<O, E> prioritized(String name, Class<? extends O> ownerType) {
            return org.domi.furnace.compat.lifecycle.LifecycleTypes.PROVIDER.prioritized(name, ownerType);
        }
    };

    static LifecycleEventTypeProvider provider() { return INSTANCE; }

    <O extends LifecycleEventOwner, E extends LifecycleEvent> LifecycleEventType.Monitorable<O, E> monitor(String name, Class<? extends O> ownerType);

    <O extends LifecycleEventOwner, E extends LifecycleEvent> LifecycleEventType.Prioritizable<O, E> prioritized(String name, Class<? extends O> ownerType);
}
