package io.papermc.paper.registry.event;

import io.papermc.paper.registry.RegistryBuilder;
import io.papermc.paper.registry.tag.Tag;
import io.papermc.paper.registry.tag.TagKey;
import org.bukkit.Keyed;
import org.jetbrains.annotations.ApiStatus;

/** Paper API: 레지스트리가 얼기 직전이다. registry() 로 항목을 더한다. */
@ApiStatus.Experimental
@ApiStatus.NonExtendable
public interface RegistryFreezeEvent<T, B extends RegistryBuilder<T>> extends RegistryEvent<T> {

    WritableRegistry<T, B> registry();

    <V extends Keyed> Tag<V> getOrCreateTag(TagKey<V> tagKey);
}
