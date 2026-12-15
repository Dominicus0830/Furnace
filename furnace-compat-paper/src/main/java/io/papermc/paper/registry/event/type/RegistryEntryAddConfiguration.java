package io.papermc.paper.registry.event.type;

import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.lifecycle.event.handler.configuration.PrioritizedLifecycleEventHandlerConfiguration;
import io.papermc.paper.registry.TypedKey;
import java.util.function.Predicate;
import org.jetbrains.annotations.ApiStatus;

/** Paper API: 항목 추가 처리기 설정(우선순위·감시에 더해 키 거르개). */
@ApiStatus.Experimental
@ApiStatus.NonExtendable
public interface RegistryEntryAddConfiguration<T> extends PrioritizedLifecycleEventHandlerConfiguration<BootstrapContext> {

    /** 그 키의 항목에만 처리기를 부른다. */
    default RegistryEntryAddConfiguration<T> filter(final TypedKey<T> key) { return this.filter(key::equals); }

    /** 키가 조건에 맞는 항목에만 처리기를 부른다. */
    RegistryEntryAddConfiguration<T> filter(Predicate<TypedKey<T>> filter);

    @Override
    RegistryEntryAddConfiguration<T> priority(int priority);

    @Override
    RegistryEntryAddConfiguration<T> monitor();
}
