package io.papermc.paper.tag;

import io.papermc.paper.plugin.lifecycle.event.registrar.Registrar;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import io.papermc.paper.registry.tag.TagKey;
import java.util.Collection;
import java.util.Map;
import org.jetbrains.annotations.ApiStatus;

/** Paper API: 태그를 푼 뒤(원소만 남은 목록)에 고치는 등록기. */
@ApiStatus.Experimental
@ApiStatus.NonExtendable
public interface PostFlattenTagRegistrar<T> extends Registrar {

    RegistryKey<T> registryKey();

    Map<TagKey<T>, Collection<TypedKey<T>>> getAllTags();

    boolean hasTag(TagKey<T> tagKey);

    /** 태그의 원소(없으면 NoSuchElementException). */
    Collection<TypedKey<T>> getTag(TagKey<T> tagKey);

    /** 태그 끝에 원소를 더한다(없는 태그면 새로 만든다). 레지스트리에 없는 원소면 IllegalArgumentException. */
    void addToTag(TagKey<T> tagKey, Collection<TypedKey<T>> keys);

    /** 태그의 원소를 통째로 바꾼다. 레지스트리에 없는 원소면 IllegalArgumentException. */
    void setTag(TagKey<T> tagKey, Collection<TypedKey<T>> keys);
}
