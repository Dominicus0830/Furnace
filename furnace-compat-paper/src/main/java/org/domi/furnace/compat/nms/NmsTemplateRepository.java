package org.domi.furnace.compat.nms;

import java.lang.ref.WeakReference;
import java.util.AbstractMap;
import java.util.AbstractSet;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.stream.Stream;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.internal.TemplateStore;
import org.domi.furnace.api.structure.Template;

/**
 * 서버 구조물 템플릿 저장소의 NMS 보기 — {@code StructureTemplateManager.structureRepository}(2026-12-22).
 * <p>
 * 이름·"없음" 기억은 서버 저장소 그대로다. 값인 {@link StructureTemplate} 은 Paper 몸통을 가진 플러그인 쪽 객체라 서버 템플릿과 짝({@link Tie})을 지어 둔다:
 * <ul>
 *   <li>저장소에 있는 동안 같은 서버 템플릿에는 늘 같은 NMS 객체를 준다.</li>
 *   <li>NMS 객체를 고치면(fillFromWorld·load·목록을 바로 고치기) 서버가 그 이름을 다음에 읽기 직전에 들인다({@link TemplateStore#outside}).
 *       서버 쪽에서 고친 것(구조물 블록 저장, Bukkit Structure#fill)은 저장소에서 그 이름을 꺼낼 때 같은 NMS 객체에 다시 읽어 넣는다. 둘 다 고쳤으면 NMS 쪽이 남는다.</li>
 *   <li>고쳤는지는 팔레트·엔티티 객체와 그 수, 크기, 작성자, 영속 데이터로 안다 — 팔레트 안의 칸 하나를 같은 자리에서 바꿔 끼운 것({@code blocks().set(i, …)})은
 *       모른다(칸을 더하거나 빼면 안다).</li>
 * </ul>
 * 아무 스레드에서나 부른다. 플러그인이 고치는 도중에 구조물 생성 스레드가 읽으면 그때까지의 모습이거나 앞선 모습이다(바닐라도 잠그지 않는다).
 */
public final class NmsTemplateRepository extends AbstractMap<ResourceLocation, Optional<StructureTemplate>>
        implements ConcurrentMap<ResourceLocation, Optional<StructureTemplate>> {

    private final TemplateStore store;
    private final HolderGetter<Block> blocks;
    /** 저장소에 있는 이름의 NMS 객체(저장소처럼 붙잡아 둔다). */
    private final Map<String, StructureTemplate> held = new ConcurrentHashMap<>();
    /** 서버 템플릿과 짝지은 NMS 객체 전부(같은지는 객체로 — StructureTemplate 은 equals 를 재정의하지 않는다). */
    private final Map<StructureTemplate, Tie> ties = Collections.synchronizedMap(new WeakHashMap<>());

    public NmsTemplateRepository(TemplateStore store, HolderGetter<Block> blocks) {
        this.store = store;
        this.blocks = blocks;
        store.outside(this::settle);
    }

    private static final class Tie {
        final Template server;
        final WeakReference<StructureTemplate> nms;
        long version;
        Stamp stamp;

        Tie(Template server, StructureTemplate nms) {
            this.server = server;
            this.nms = new WeakReference<>(nms);
        }
    }

    /** NMS 템플릿 내용의 흔적. 목록에 든 것은 객체로 견준다. */
    private record Stamp(Object[] palettes, int[] blocks, Object[] entities, Vec3i size, String author, CompoundTag values) {

        static Stamp of(StructureTemplate t) {
            List<StructureTemplate.Palette> p = List.copyOf(t.palettes);
            int[] counts = new int[p.size()];
            for (int i = 0; i < counts.length; i++) counts[i] = p.get(i).blocks().size();
            var values = t.persistentDataContainer;
            return new Stamp(p.toArray(), counts, t.entityInfoList.toArray(), t.getSize(), t.getAuthor(), values.isEmpty() ? null : values.toTagCompound());
        }

        boolean same(Stamp o) {
            return same(palettes, o.palettes) && java.util.Arrays.equals(blocks, o.blocks) && same(entities, o.entities)
                    && size.equals(o.size) && Objects.equals(author, o.author) && Objects.equals(values, o.values);
        }

        private static boolean same(Object[] a, Object[] b) {
            if (a.length != b.length) return false;
            for (int i = 0; i < a.length; i++) if (a[i] != b[i]) return false;
            return true;
        }
    }

    // ------------------------------------------------------------------ 짝

    /** 서버가 id(null 이면 모두)를 읽기 직전에 부른다: 고친 NMS 객체의 내용을 서버 템플릿에 들인다. */
    private void settle(String id) {
        if (id == null) {
            for (String each : List.copyOf(held.keySet())) settle(each);
            return;
        }
        StructureTemplate t = held.get(id);
        Tie tie = t == null ? null : ties.get(t);
        if (tie != null) push(tie, t);
    }

    /** NMS 쪽이 바뀌었으면 서버 템플릿에 들인다. 들였으면 true. */
    private boolean push(Tie tie, StructureTemplate t) {
        synchronized (tie) {
            Stamp now;
            CompoundTag nbt;
            try {
                now = Stamp.of(t);
                if (now.same(tie.stamp)) return false;
                nbt = t.save(new CompoundTag());
            } catch (java.util.ConcurrentModificationException | IndexOutOfBoundsException e) {
                return false;   // 다른 스레드가 고치는 도중이다 — 앞선 모습으로 두고 다음에 읽을 때 다시 본다
            }
            store.rewrite(tie.server, nbt.furnace());
            store.author(tie.server, now.author());
            tie.stamp = now;
            tie.version = store.version(tie.server);
            return true;
        }
    }

    /** 두 쪽을 맞춘다: NMS 쪽이 바뀌었으면 서버로, 아니고 서버 쪽이 바뀌었으면 같은 NMS 객체에 다시 읽는다. */
    private StructureTemplate sync(Tie tie, StructureTemplate t) {
        synchronized (tie) {
            if (!push(tie, t) && store.version(tie.server) != tie.version) pull(tie, t);
            return t;
        }
    }

    private void pull(Tie tie, StructureTemplate t) {
        tie.version = store.version(tie.server);
        t.persistentDataContainer.clear();   // load 는 있는 것 위에 더하기만 한다
        t.load(blocks, CompoundTag.fromFurnace(tie.server.toNbt()));
        t.setAuthor(store.author(tie.server));
        tie.stamp = Stamp.of(t);
    }

    /** 서버 템플릿의 NMS 객체를 새로 만든다. */
    private StructureTemplate open(Template server) {
        StructureTemplate t = new StructureTemplate();
        Tie tie = new Tie(server, t);
        pull(tie, t);
        ties.put(t, tie);
        return t;
    }

    /** 플러그인이 만든 NMS 객체의 서버 템플릿(이미 짝이 있으면 그것). */
    private Tie tie(StructureTemplate t) {
        Tie have = ties.get(t);
        if (have != null) return have;
        Tie tie = new Tie(Furnace.server().structures().newTemplate(), t);
        synchronized (tie) {
            tie.stamp = Stamp.of(t);
            if (tie.stamp.palettes().length > 0 || tie.stamp.entities().length > 0 || tie.stamp.values() != null) {
                store.rewrite(tie.server, t.save(new CompoundTag()).furnace());
            }
            store.author(tie.server, tie.stamp.author());
            tie.version = store.version(tie.server);
        }
        Tie raced = ties.putIfAbsent(t, tie);
        return raced != null ? raced : tie;
    }

    /** 서버 항목 → NMS 값. */
    private Optional<StructureTemplate> view(String id, TemplateStore.Entry e) {
        if (e == null || e.template() == null) {
            held.remove(id);
            return e == null ? null : Optional.empty();
        }
        return Optional.of(held.compute(id, (k, have) -> {
            Tie tie = have == null ? null : ties.get(have);
            if (tie != null && tie.server.sameTemplate(e.template())) return sync(tie, have);
            StructureTemplate known = known(e.template());
            return known != null ? known : open(e.template());
        }));
    }

    /** 같은 서버 템플릿과 이미 짝지은 NMS 객체(다른 이름으로 넣어 두었거나 저장소 밖에서 들고 있는 것). */
    private StructureTemplate known(Template server) {
        List<Tie> all;
        synchronized (ties) {
            all = List.copyOf(ties.values());
        }
        for (Tie tie : all) {
            StructureTemplate t = tie.nms.get();
            if (t != null && tie.server.sameTemplate(server)) return sync(tie, t);
        }
        return null;
    }

    // ------------------------------------------------------------------ Bukkit CraftStructure 가 쓰는 것

    private static NmsTemplateRepository current() { return (NmsTemplateRepository) net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager.of().structureRepository; }

    /** 서버 템플릿의 NMS 객체(이미 짝지은 것이 있으면 그것). */
    public static StructureTemplate nmsOf(Template server) {
        var repository = current();
        synchronized (repository.ties) {
            StructureTemplate known = repository.known(server);
            return known != null ? known : repository.open(server);
        }
    }

    /** NMS 객체의 서버 템플릿 — 부를 때 두 쪽 내용을 맞춘다(NMS 쪽을 고쳤으면 서버로, 서버 쪽을 고쳤으면 NMS 로). */
    public static Template serverOf(StructureTemplate t) {
        var repository = current();
        Tie tie = repository.tie(t);
        repository.sync(tie, t);
        return tie.server;
    }

    // ------------------------------------------------------------------ 관리자가 쓰는 것

    /** 바닐라 sources 의 읽기: 저장소를 거치지 않고 월드 generated → 데이터 팩 순. */
    public Optional<StructureTemplate> read(ResourceLocation id) { return store.read(id.toString()).map(this::open); }

    /** 바닐라 sources 의 이름 목록. */
    public Stream<ResourceLocation> list() { return store.list().stream().map(ResourceLocation::parse); }

    // ------------------------------------------------------------------ Map

    private static String id(Object key) { return key instanceof ResourceLocation r ? r.toString() : null; }

    @Override
    public Optional<StructureTemplate> get(Object key) {
        String id = id(Objects.requireNonNull(key, "key"));
        return id == null ? null : view(id, store.entry(id));
    }

    @Override public boolean containsKey(Object key) { return id(Objects.requireNonNull(key, "key")) instanceof String id && store.entry(id) != null; }

    @Override
    public Optional<StructureTemplate> put(ResourceLocation key, Optional<StructureTemplate> value) {
        String id = key.toString();
        Optional<StructureTemplate> before = get(key);
        store.put(id, value.map(t -> tie(t).server).orElse(null));
        hold(id, value);
        return before;
    }

    @Override
    public Optional<StructureTemplate> putIfAbsent(ResourceLocation key, Optional<StructureTemplate> value) {
        String id = key.toString();
        TemplateStore.Entry before = store.putIfAbsent(id, value.map(t -> tie(t).server).orElse(null));
        if (before != null) return view(id, before);
        hold(id, value);
        return null;
    }

    private void hold(String id, Optional<StructureTemplate> value) {
        if (value.isPresent()) held.put(id, value.get());
        else held.remove(id);
    }

    @Override
    public Optional<StructureTemplate> remove(Object key) {
        Optional<StructureTemplate> before = get(key);
        String id = id(key);
        if (id != null) {
            store.remove(id);
            held.remove(id);
        }
        return before;
    }

    @Override
    public synchronized boolean remove(Object key, Object value) {
        if (!Objects.equals(get(key), value) || !containsKey(key)) return false;
        remove(key);
        return true;
    }

    @Override
    public synchronized boolean replace(ResourceLocation key, Optional<StructureTemplate> old, Optional<StructureTemplate> value) {
        if (!containsKey(key) || !Objects.equals(get(key), old)) return false;
        put(key, value);
        return true;
    }

    @Override public synchronized Optional<StructureTemplate> replace(ResourceLocation key, Optional<StructureTemplate> value) { return containsKey(key) ? put(key, value) : null; }

    @Override
    public void clear() {
        for (String id : store.names()) store.remove(id);
        held.clear();
    }

    @Override public int size() { return store.names().size(); }

    @Override
    public Set<Entry<ResourceLocation, Optional<StructureTemplate>>> entrySet() {
        return new AbstractSet<>() {
            @Override public int size() { return NmsTemplateRepository.this.size(); }

            @Override public void clear() { NmsTemplateRepository.this.clear(); }

            @Override
            public Iterator<Entry<ResourceLocation, Optional<StructureTemplate>>> iterator() {
                Iterator<String> names = store.names().iterator();
                return new Iterator<>() {
                    private Entry<ResourceLocation, Optional<StructureTemplate>> next = advance();
                    private ResourceLocation last;

                    /** 도는 사이에 빠진 이름은 건너뛴다(바닐라 ConcurrentHashMap 처럼 예외 없이). */
                    private Entry<ResourceLocation, Optional<StructureTemplate>> advance() {
                        while (names.hasNext()) {
                            ResourceLocation key = ResourceLocation.parse(names.next());
                            Optional<StructureTemplate> value = get(key);
                            if (value != null) return new Slot(key, value);
                        }
                        return null;
                    }

                    @Override public boolean hasNext() { return next != null; }

                    @Override
                    public Entry<ResourceLocation, Optional<StructureTemplate>> next() {
                        var now = next;
                        if (now == null) throw new java.util.NoSuchElementException();
                        last = now.getKey();
                        next = advance();
                        return now;
                    }

                    @Override
                    public void remove() {
                        if (last == null) throw new IllegalStateException();
                        NmsTemplateRepository.this.remove(last);
                        last = null;
                    }
                };
            }
        };
    }

    /** setValue 가 저장소에 쓰는 항목. */
    private final class Slot extends SimpleEntry<ResourceLocation, Optional<StructureTemplate>> {
        private static final long serialVersionUID = 1L;

        Slot(ResourceLocation key, Optional<StructureTemplate> value) { super(key, value); }

        @Override
        public Optional<StructureTemplate> setValue(Optional<StructureTemplate> value) {
            put(getKey(), value);
            return super.setValue(value);
        }
    }
}
