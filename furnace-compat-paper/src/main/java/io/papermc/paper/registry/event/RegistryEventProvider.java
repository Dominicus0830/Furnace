package io.papermc.paper.registry.event;

import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEventType;
import io.papermc.paper.registry.RegistryBuilder;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.event.type.RegistryEntryAddEventType;
import org.jetbrains.annotations.ApiStatus;

/** Paper API: 한 레지스트리의 사건 종류 둘(항목 추가·고정). RegistryEvents 의 상수가 이것이다. */
@ApiStatus.Experimental
@ApiStatus.NonExtendable
public interface RegistryEventProvider<T, B extends RegistryBuilder<T>> {

    /** 항목이 더해질 때마다(바닐라·데이터 팩·플러그인 항목 모두). */
    RegistryEntryAddEventType<T, B> entryAdd();

    /** 레지스트리가 얼기 직전 한 번. */
    LifecycleEventType.Prioritizable<BootstrapContext, RegistryFreezeEvent<T, B>> freeze();

    RegistryKey<T> registryKey();

    /** 레지스트리를 읽은 뒤 새 항목을 더하는 사건. */
    LifecycleEventType.Prioritizable<BootstrapContext, RegistryComposeEvent<T, B>> compose();
}
