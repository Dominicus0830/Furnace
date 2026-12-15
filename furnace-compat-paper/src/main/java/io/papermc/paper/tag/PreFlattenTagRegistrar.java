package io.papermc.paper.tag;

import io.papermc.paper.plugin.lifecycle.event.registrar.Registrar;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.tag.TagKey;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.ApiStatus;

/** Paper API: 태그를 풀기 전(항목 그대로, 중첩 태그 참조 포함)에 고치는 등록기. */
@ApiStatus.Experimental
@ApiStatus.NonExtendable
public interface PreFlattenTagRegistrar<T> extends Registrar {

    RegistryKey<T> registryKey();

    Map<TagKey<T>, Collection<TagEntry<T>>> getAllTags();

    boolean hasTag(TagKey<T> tagKey);

    /** 태그의 항목(없으면 NoSuchElementException). */
    List<TagEntry<T>> getTag(TagKey<T> tagKey);

    /** 태그 끝에 항목을 더한다(없는 태그면 새로 만든다). */
    void addToTag(TagKey<T> tagKey, Collection<TagEntry<T>> entries);

    /** 태그의 항목을 통째로 바꾼다. */
    void setTag(TagKey<T> tagKey, Collection<TagEntry<T>> entries);
}
