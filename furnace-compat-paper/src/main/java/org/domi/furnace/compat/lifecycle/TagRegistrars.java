// Paper PaperPreFlattenTagRegistrar·PaperPostFlattenTagRegistrar 자리. 서버가 건넨 태그 지도(문자열 키)를 API 형식(TagKey·TagEntry·TypedKey)으로 비춘다.
// 고친 지도는 사건이 끝난 뒤 서버가 읽어 간다. 예외 문구는 Paper 와 같다("Owner is not set", "Tag … is not present", "… doesn't exist").
package org.domi.furnace.compat.lifecycle;

import com.google.common.base.Preconditions;
import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import io.papermc.paper.registry.tag.TagKey;
import io.papermc.paper.tag.PostFlattenTagRegistrar;
import io.papermc.paper.tag.PreFlattenTagRegistrar;
import io.papermc.paper.tag.TagEntry;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.function.Predicate;
import net.kyori.adventure.key.Key;
import org.domi.furnace.api.registry.RegistryEditor.TagEntryRef;

final class TagRegistrars {

    private TagRegistrars() {}

    private static <T> TagKey<T> tagKey(final RegistryKey<T> registryKey, final String id) { return TagKey.create(registryKey, Key.key(id)); }

    static final class Pre<T> implements CompatRegistrar<BootstrapContext>, PreFlattenTagRegistrar<T> {

        /** 태그 id("ns:path") → 항목(쌓은 순서). 서버가 돌려받아 쓴다. */
        final Map<String, List<TagEntryRef>> tags;
        private final RegistryKey<T> registryKey;
        private BootstrapContext owner;

        Pre(final Map<String, List<TagEntryRef>> tags, final RegistryKey<T> registryKey) {
            this.tags = new LinkedHashMap<>(tags);
            this.registryKey = registryKey;
        }

        @Override
        public void setCurrentContext(final BootstrapContext owner) { this.owner = owner; }

        @Override
        public RegistryKey<T> registryKey() { return this.registryKey; }

        @Override
        public Map<TagKey<T>, Collection<TagEntry<T>>> getAllTags() {
            final Map<TagKey<T>, Collection<TagEntry<T>>> out = new LinkedHashMap<>();
            for (final var e : this.tags.entrySet()) out.put(tagKey(this.registryKey, e.getKey()), convert(e.getValue()));
            return Collections.unmodifiableMap(out);
        }

        private List<TagEntry<T>> convert(final List<TagEntryRef> refs) {
            final List<TagEntry<T>> out = new ArrayList<>(refs.size());
            for (final TagEntryRef r : refs) {
                out.add(r.tag() ? TagEntry.tagEntry(tagKey(this.registryKey, r.id()), r.required())
                        : TagEntry.valueEntry(TypedKey.create(this.registryKey, Key.key(r.id())), r.required()));
            }
            return Collections.unmodifiableList(out);
        }

        private TagEntryRef convert(final TagEntry<T> entry) {
            Preconditions.checkState(this.owner != null, "Owner is not set");
            return new TagEntryRef(entry.key().asString(), entry.isTag(), entry.isRequired(), this.owner.getPluginMeta().getDisplayName());
        }

        @Override
        public boolean hasTag(final TagKey<T> tagKey) { return this.tags.containsKey(tagKey.key().asString()); }

        private List<TagEntryRef> nms(final TagKey<T> tagKey, final boolean create) {
            final List<TagEntryRef> list = this.tags.get(tagKey.key().asString());
            if (list != null) return list;
            if (create) return this.tags.computeIfAbsent(tagKey.key().asString(), k -> new ArrayList<>());
            throw new NoSuchElementException("Tag " + tagKey + " is not present");
        }

        @Override
        public List<TagEntry<T>> getTag(final TagKey<T> tagKey) { return convert(nms(tagKey, false)); }

        @Override
        public void addToTag(final TagKey<T> tagKey, final Collection<TagEntry<T>> entries) {
            final List<TagEntryRef> list = new ArrayList<>(nms(tagKey, true));
            for (final TagEntry<T> e : entries) list.add(convert(e));
            this.tags.put(tagKey.key().asString(), list);
        }

        @Override
        public void setTag(final TagKey<T> tagKey, final Collection<TagEntry<T>> entries) {
            final List<TagEntryRef> list = new ArrayList<>(entries.size());
            for (final TagEntry<T> e : entries) list.add(convert(e));
            this.tags.put(tagKey.key().asString(), List.copyOf(list));
        }
    }

    static final class Post<T> implements CompatRegistrar<BootstrapContext>, PostFlattenTagRegistrar<T> {

        /** 태그 id → 원소 id(첫 등장 순). */
        final Map<String, List<String>> tags;
        private final RegistryKey<T> registryKey;
        private final Predicate<String> exists;
        private BootstrapContext owner;

        Post(final Map<String, List<String>> tags, final RegistryKey<T> registryKey, final Predicate<String> exists) {
            this.tags = new LinkedHashMap<>(tags);
            this.registryKey = registryKey;
            this.exists = exists;
        }

        @Override
        public void setCurrentContext(final BootstrapContext owner) { this.owner = owner; }

        @Override
        public RegistryKey<T> registryKey() { return this.registryKey; }

        @Override
        public Map<TagKey<T>, Collection<TypedKey<T>>> getAllTags() {
            final Map<TagKey<T>, Collection<TypedKey<T>>> out = new LinkedHashMap<>();
            for (final var e : this.tags.entrySet()) out.put(tagKey(this.registryKey, e.getKey()), convert(e.getValue()));
            return Collections.unmodifiableMap(out);
        }

        private Collection<TypedKey<T>> convert(final List<String> ids) {
            final List<TypedKey<T>> out = new ArrayList<>(ids.size());
            for (final String id : ids) out.add(TypedKey.create(this.registryKey, Key.key(id)));
            return Collections.unmodifiableCollection(out);
        }

        private String convert(final TypedKey<T> key) {
            final String id = key.key().asString();
            if (!this.exists.test(id)) throw new IllegalArgumentException(key + " doesn't exist");
            return id;
        }

        @Override
        public boolean hasTag(final TagKey<T> tagKey) { return this.tags.containsKey(tagKey.key().asString()); }

        private List<String> nms(final TagKey<T> tagKey, final boolean create) {
            final List<String> list = this.tags.get(tagKey.key().asString());
            if (list != null) return list;
            if (create) return this.tags.computeIfAbsent(tagKey.key().asString(), k -> new ArrayList<>());
            throw new NoSuchElementException("Tag " + tagKey + " is not present");
        }

        @Override
        public Collection<TypedKey<T>> getTag(final TagKey<T> tagKey) { return convert(nms(tagKey, false)); }

        @Override
        public void addToTag(final TagKey<T> tagKey, final Collection<TypedKey<T>> keys) {
            final List<String> list = new ArrayList<>(nms(tagKey, true));
            for (final TypedKey<T> k : keys) list.add(convert(k));
            this.tags.put(tagKey.key().asString(), list);
        }

        @Override
        public void setTag(final TagKey<T> tagKey, final Collection<TypedKey<T>> keys) {
            final List<String> list = new ArrayList<>(keys.size());
            for (final TypedKey<T> k : keys) list.add(convert(k));
            this.tags.put(tagKey.key().asString(), List.copyOf(list));
        }
    }
}
