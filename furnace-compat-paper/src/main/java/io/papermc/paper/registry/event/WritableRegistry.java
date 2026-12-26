package io.papermc.paper.registry.event;

import io.papermc.paper.registry.RegistryBuilder;
import io.papermc.paper.registry.TypedKey;
import java.util.function.Consumer;
import org.jetbrains.annotations.ApiStatus;

/** Paper API: 얼기 전 레지스트리에 항목을 더하는 손잡이. */
@ApiStatus.Experimental
@ApiStatus.NonExtendable
public interface WritableRegistry<T, B extends RegistryBuilder<T>> {

    /** 새 항목을 더한다. 빌더에 설정이 빠졌으면 IllegalStateException, 이미 있는 키면 IllegalStateException. */
    default void register(TypedKey<T> key, Consumer<? super B> value) {
        this.registerWith(key, factory -> value.accept(factory.empty()));
    }

    void registerWith(io.papermc.paper.registry.TypedKey<T> key, java.util.function.Consumer<io.papermc.paper.registry.RegistryBuilderFactory<T, B>> value);
}
