package io.papermc.paper.registry.set;

import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import io.papermc.paper.registry.tag.Tag;
import io.papermc.paper.registry.tag.TagKey;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;

/**
 * Paper NamedRegistryKeySetImpl: 이름 붙은 태그. 항목 사건(getOrCreateTag)에서 받은 태그는 아직 읽히기 전이라 내용이 없다 — 내용을 읽으면
 * IllegalStateException(바닐라 "Trying to access unbound tag"). 건네 쓰면(빌더의 supportedItems 등) 태그 참조("#태그")로 들어간다.
 * 읽은 뒤의 태그(내용 공급자가 있을 때)는 그 시점 원소 키를 돌려준다.
 */
public final class NamedRegistryKeySetImpl<T extends Keyed> implements Tag<T> {

    private final TagKey<T> tagKey;
    private final Supplier<List<TypedKey<T>>> contents;

    public NamedRegistryKeySetImpl(final TagKey<T> tagKey) { this(tagKey, null); }

    public NamedRegistryKeySetImpl(final TagKey<T> tagKey, final Supplier<List<TypedKey<T>>> contents) {
        this.tagKey = tagKey;
        this.contents = contents;
    }

    @Override
    public TagKey<T> tagKey() { return this.tagKey; }

    @Override
    public RegistryKey<T> registryKey() { return this.tagKey.registryKey(); }

    @Override
    public Collection<TypedKey<T>> values() {
        if (this.contents == null) {
            throw new IllegalStateException("Trying to access unbound tag '" + this.tagKey.key() + "' from registry " + this.tagKey.registryKey().key());
        }
        return Collections.unmodifiableList(this.contents.get());
    }

    @Override
    public boolean contains(final TypedKey<T> valueKey) { return this.values().contains(valueKey); }

    @Override
    public Collection<T> resolve(final Registry<T> registry) {
        return new RegistryKeySetImpl<>(this.tagKey.registryKey(), List.copyOf(this.values())).resolve(registry);
    }

    @Override
    public boolean equals(final Object obj) { return obj instanceof NamedRegistryKeySetImpl<?> other && this.tagKey.equals(other.tagKey); }

    @Override
    public int hashCode() { return this.tagKey.hashCode(); }

    @Override
    public String toString() { return "NamedRegistryKeySetImpl{tag=" + this.tagKey + "}"; }
}
