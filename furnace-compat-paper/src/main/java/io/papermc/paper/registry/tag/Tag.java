package io.papermc.paper.registry.tag;

import io.papermc.paper.registry.set.RegistryKeySet;
import org.bukkit.Keyed;
import org.jetbrains.annotations.ApiStatus;

/** Paper API: 태그가 가리키는 원소 키 모음(태그 이름이 붙은 RegistryKeySet). */
@ApiStatus.Experimental
@ApiStatus.NonExtendable
public interface Tag<T extends Keyed> extends RegistryKeySet<T> {

    TagKey<T> tagKey();
}
