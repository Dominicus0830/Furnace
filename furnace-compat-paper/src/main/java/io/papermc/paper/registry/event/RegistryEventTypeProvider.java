package io.papermc.paper.registry.event;

import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEventType;
import io.papermc.paper.registry.RegistryBuilder;
import io.papermc.paper.registry.event.type.RegistryEntryAddEventType;
import org.domi.furnace.compat.lifecycle.RegistryEventTypes;

/** Paper RegistryEventTypeProvider: 사건 종류를 만드는 곳(호환 계층 RegistryEventTypes 가 몸이다). */
interface RegistryEventTypeProvider {

    RegistryEventTypeProvider PROVIDER = new RegistryEventTypeProvider() {
        @Override
        public <T, B extends RegistryBuilder<T>> RegistryEntryAddEventType<T, B> registryEntryAdd(final RegistryEventProvider<T, B> type) {
            return RegistryEventTypes.entryAdd(type.registryKey());
        }

        @Override
        public <T, B extends RegistryBuilder<T>> LifecycleEventType.Prioritizable<BootstrapContext, RegistryFreezeEvent<T, B>> registryFreeze(final RegistryEventProvider<T, B> type) {
            return RegistryEventTypes.freeze(type.registryKey());
        }

        @Override
        public <T, B extends RegistryBuilder<T>> LifecycleEventType.Prioritizable<BootstrapContext, RegistryComposeEvent<T, B>> registryCompose(final RegistryEventProvider<T, B> type) {
            return RegistryEventTypes.compose(type.registryKey());
        }
    };

    static RegistryEventTypeProvider provider() { return PROVIDER; }

    <T, B extends RegistryBuilder<T>> RegistryEntryAddEventType<T, B> registryEntryAdd(RegistryEventProvider<T, B> type);

    <T, B extends RegistryBuilder<T>> LifecycleEventType.Prioritizable<BootstrapContext, RegistryFreezeEvent<T, B>> registryFreeze(RegistryEventProvider<T, B> type);

    <T, B extends RegistryBuilder<T>> LifecycleEventType.Prioritizable<BootstrapContext, RegistryComposeEvent<T, B>> registryCompose(RegistryEventProvider<T, B> type);
}
