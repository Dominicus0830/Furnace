package io.papermc.paper.registry.event;

import io.papermc.paper.plugin.lifecycle.event.LifecycleEvent;
import io.papermc.paper.registry.RegistryKey;
import org.jetbrains.annotations.ApiStatus;

/** Paper API: 레지스트리에 관한 수명주기 사건. */
@ApiStatus.Experimental
@ApiStatus.NonExtendable
public interface RegistryEvent<T> extends LifecycleEvent {

    RegistryKey<T> registryKey();
}
