package io.papermc.paper.registry.event;

import org.jetbrains.annotations.ApiStatus; // api-copy:import
import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEventType;
import io.papermc.paper.registry.RegistryBuilder;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.event.type.RegistryEntryAddEventType;

/** Paper RegistryEventProviderImpl: 사건 종류는 처음 부를 때 만든다(레지스트리 키마다 하나). */
final class RegistryEventProviderImpl<T, B extends RegistryBuilder<T>> implements RegistryEventProvider<T, B> {

    private final RegistryKey<T> registryKey;

    RegistryEventProviderImpl(final RegistryKey<T> registryKey) { this.registryKey = registryKey; }

    @Override
    public RegistryEntryAddEventType<T, B> entryAdd() { return RegistryEventTypeProvider.provider().registryEntryAdd(this); }

    @Override
    public LifecycleEventType.Prioritizable<BootstrapContext, RegistryFreezeEvent<T, B>> freeze() { return RegistryEventTypeProvider.provider().registryFreeze(this); }

    @Override
    public RegistryKey<T> registryKey() { return this.registryKey; }

    // api-copy:begin m14
    @Override
    public LifecycleEventType.Prioritizable<BootstrapContext, RegistryComposeEvent<T, B>> compose() {
        return RegistryEventTypeProvider.provider().registryCompose(this);
    }
    // api-copy:end m14
}
