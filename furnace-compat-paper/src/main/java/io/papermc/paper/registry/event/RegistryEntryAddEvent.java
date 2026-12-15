package io.papermc.paper.registry.event;

import io.papermc.paper.registry.RegistryBuilder;
import io.papermc.paper.registry.TypedKey;
import io.papermc.paper.registry.tag.Tag;
import io.papermc.paper.registry.tag.TagKey;
import org.bukkit.Keyed;
import org.jetbrains.annotations.ApiStatus;

/** Paper API: 레지스트리에 항목이 더해지는 중이다. builder 를 고치면 그 항목이 바뀐다(바닐라 항목 포함). */
@ApiStatus.Experimental
@ApiStatus.NonExtendable
public interface RegistryEntryAddEvent<T, B extends RegistryBuilder<T>> extends RegistryEvent<T> {

    B builder();

    TypedKey<T> key();

    /** 아직 읽히기 전인 태그를 이름으로 건다(건네 쓰면 태그 참조가 된다). 내용을 읽으면 IllegalStateException. */
    <V extends Keyed> Tag<V> getOrCreateTag(TagKey<V> tagKey);
}
