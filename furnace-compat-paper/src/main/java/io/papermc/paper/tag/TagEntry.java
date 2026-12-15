package io.papermc.paper.tag;

import io.papermc.paper.registry.TypedKey;
import io.papermc.paper.registry.tag.TagKey;
import net.kyori.adventure.key.Keyed;
import org.jetbrains.annotations.ApiStatus;

/** Paper API: 태그 파일의 항목 하나(원소 또는 다른 태그, 필수 여부). */
@ApiStatus.Experimental
@ApiStatus.NonExtendable
public sealed interface TagEntry<T> extends Keyed permits TagEntryImpl {

    static <T> TagEntry<T> valueEntry(final TypedKey<T> key) { return valueEntry(key, true); }

    static <T> TagEntry<T> valueEntry(final TypedKey<T> key, final boolean required) { return new TagEntryImpl<>(key.key(), false, required); }

    static <T> TagEntry<T> tagEntry(final TagKey<T> key) { return tagEntry(key, true); }

    static <T> TagEntry<T> tagEntry(final TagKey<T> key, final boolean required) { return new TagEntryImpl<>(key.key(), true, required); }

    boolean isTag();

    boolean isRequired();
}
