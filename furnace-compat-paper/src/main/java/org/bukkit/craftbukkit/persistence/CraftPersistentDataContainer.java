package org.bukkit.craftbukkit.persistence;

import java.util.Set;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataAdapterContext;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

/**
 * Paper CraftPersistentDataContainer — 플러그인이 받는 영속 데이터 묶음은 아이템 메타·엔티티·블록 엔티티·중첩 묶음 모두 이 한 클래스다
 * (Paper 관측표 itemmeta.*.pdc·entity.*.pdc, T-264 P2c-4). Furnace 는 저장 방식이 둘이라 몸을 따로 둔다: 메모리 맵(ItemPdc — 메타·스냅숏·중첩)과
 * 주인 스레드에서 지금 값을 읽고 쓰는 살아 있는 몸(LivePdc — 엔티티·놓인 블록 엔티티). 이 클래스는 그 몸에 그대로 맡기고 어댑터 문맥만 Paper 처럼
 * 따로 쥔다. 몸을 받는 생성자·{@link #furnaceBody} 는
 * Furnace 전용이라 패키지 전용이고 호환 계층은 PdcViews 로 만든다. 플러그인은 Paper 처럼 형식 표를 받는 생성자로 메모리 묶음을 만든다.
 */
public class CraftPersistentDataContainer implements PersistentDataContainer {

    private final PersistentDataContainer body;
    private final CraftPersistentDataTypeRegistry registry;
    private final CraftPersistentDataAdapterContext adapterContext;

    CraftPersistentDataContainer(PersistentDataContainer body) { this(body, new CraftPersistentDataTypeRegistry()); }

    /** Paper: 빈 메모리 묶음. */
    public CraftPersistentDataContainer(CraftPersistentDataTypeRegistry registry) { this(new org.domi.furnace.compat.paper.ItemPdc(null), registry); }

    /** Paper: 태그들을 옮겨 담은 메모리 묶음(받은 지도와 이어지지 않는다). */
    public CraftPersistentDataContainer(java.util.Map<String, net.minecraft.nbt.Tag> tags, CraftPersistentDataTypeRegistry registry) {
        this(registry);
        putAll(tags);
    }

    private CraftPersistentDataContainer(PersistentDataContainer body, CraftPersistentDataTypeRegistry registry) {
        this.body = body;
        this.registry = registry;
        this.adapterContext = new CraftPersistentDataAdapterContext(registry);
        if (body instanceof org.domi.furnace.compat.paper.PdcBody b) b.useContext(adapterContext);
    }

    PersistentDataContainer furnaceBody() { return body; }

    public CraftPersistentDataTypeRegistry getDataTagTypeRegistry() { return registry; }

    private static PersistentDataContainer unwrap(PersistentDataContainer c) { return c instanceof CraftPersistentDataContainer w ? w.body : c; }

    @Override
    public <P, C> void set(NamespacedKey key, PersistentDataType<P, C> type, C value) { body.set(key, type, value); }

    @Override
    public <P, C> boolean has(NamespacedKey key, PersistentDataType<P, C> type) { return body.has(key, type); }

    @Override
    public boolean has(NamespacedKey key) { return body.has(key); }

    @Override
    public <P, C> C get(NamespacedKey key, PersistentDataType<P, C> type) { return body.get(key, type); }

    @Override
    public <P, C> C getOrDefault(NamespacedKey key, PersistentDataType<P, C> type, C defaultValue) { return body.getOrDefault(key, type, defaultValue); }

    @Override
    public Set<NamespacedKey> getKeys() { return body.getKeys(); }

    @Override
    public void remove(NamespacedKey key) { body.remove(key); }

    @Override
    public boolean isEmpty() { return body.isEmpty(); }

    @Override
    public PersistentDataAdapterContext getAdapterContext() { return adapterContext; }

    @Override
    public byte[] serializeToBytes() throws java.io.IOException { return body.serializeToBytes(); }

    @Override
    public void readFromBytes(byte[] bytes, boolean clear) throws java.io.IOException { body.readFromBytes(bytes, clear); }

    /** Paper {@code clear()}: 모든 항목을 지운다(주인 스레드 규칙은 몸이 따른다). */
    public void clear() {
        for (NamespacedKey key : new java.util.ArrayList<>(body.getKeys())) body.remove(key);
    }

    /**
     * Paper {@code toTagCompound()}: 항목들을 담은 새 compound(복사본 — 고쳐도 컨테이너는 그대로).
     * 몸이 낸 Paper 와 같은 바이트(이름 없는 compound)를 읽어 만든다. 내보낼 수 없는 값 종류가 있으면 IllegalStateException.
     */
    public net.minecraft.nbt.CompoundTag toTagCompound() {
        if (body instanceof org.domi.furnace.compat.paper.ItemPdc memory) return net.minecraft.nbt.CompoundTag.fromFurnace(memory.toNbt());
        try (java.io.DataInputStream in = new java.io.DataInputStream(new java.io.ByteArrayInputStream(body.serializeToBytes()))) {
            return net.minecraft.nbt.NbtIo.read(in);
        } catch (java.io.IOException e) {
            throw new IllegalStateException("cannot export the persistent data container as NBT", e);
        }
    }

    /** Paper {@code putAll(CompoundTag)}: compound 의 모든 항목을 넣는다(같은 이름은 바꾸고 없는 이름은 그대로 — 저장물 읽기가 쓴다). */
    public void putAll(net.minecraft.nbt.CompoundTag compound) {
        if (body instanceof org.domi.furnace.compat.paper.ItemPdc memory) {
            memory.putAll(compound.furnace());
            return;
        }
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        try (java.io.DataOutputStream out = new java.io.DataOutputStream(bytes)) {
            net.minecraft.nbt.NbtIo.write(compound, out);
            out.flush();
            body.readFromBytes(bytes.toByteArray(), false);
        } catch (java.io.IOException e) {
            throw new IllegalStateException("cannot read the persistent data container from NBT", e);
        }
    }

    /** Paper {@code putAll(Map)}. */
    public void putAll(java.util.Map<String, net.minecraft.nbt.Tag> tags) {
        net.minecraft.nbt.CompoundTag compound = new net.minecraft.nbt.CompoundTag();
        tags.forEach(compound::put);
        putAll(compound);
    }

    /** Paper {@code put}: 항목 하나(이름은 "공간:이름" 꼴 그대로). */
    public void put(String key, net.minecraft.nbt.Tag tag) { putAll(java.util.Map.of(key, tag)); }

    /** Paper {@code getTag}: 항목 하나의 값(사본, 없으면 null). */
    public net.minecraft.nbt.Tag getTag(String key) { return toTagCompound().get(key); }

    /**
     * Paper {@code getRaw()}: 항목 지도. 플러그인(NBT-API)이 이 지도를 직접 고치므로 읽기·쓰기가 몸에 바로 닿는 보기다.
     * 값은 사본이라 꺼낸 태그를 고친 뒤에는 다시 {@code put} 해야 남는다.
     */
    public java.util.Map<String, net.minecraft.nbt.Tag> getRaw() {
        return new java.util.AbstractMap<>() {
            @Override
            public java.util.Set<Entry<String, net.minecraft.nbt.Tag>> entrySet() {
                return new java.util.AbstractSet<>() {
                    @Override
                    public java.util.Iterator<Entry<String, net.minecraft.nbt.Tag>> iterator() {
                        net.minecraft.nbt.CompoundTag now = toTagCompound();
                        java.util.Iterator<String> keys = new java.util.ArrayList<>(now.getAllKeys()).iterator();
                        return new java.util.Iterator<>() {
                            private String last;

                            @Override
                            public boolean hasNext() { return keys.hasNext(); }

                            @Override
                            public Entry<String, net.minecraft.nbt.Tag> next() {
                                last = keys.next();
                                return new SimpleEntry<>(last, now.get(last)) {
                                    @Override
                                    public net.minecraft.nbt.Tag setValue(net.minecraft.nbt.Tag value) {
                                        CraftPersistentDataContainer.this.put(getKey(), value);
                                        return super.setValue(value);
                                    }
                                };
                            }

                            @Override
                            public void remove() {
                                if (last == null) throw new IllegalStateException();
                                removeRaw(last);
                                last = null;
                            }
                        };
                    }

                    @Override
                    public int size() { return toTagCompound().getAllKeys().size(); }
                };
            }

            @Override
            public net.minecraft.nbt.Tag get(Object key) { return key instanceof String k ? getTag(k) : null; }

            @Override
            public boolean containsKey(Object key) { return get(key) != null; }

            @Override
            public net.minecraft.nbt.Tag put(String key, net.minecraft.nbt.Tag value) {
                net.minecraft.nbt.Tag before = getTag(key);
                CraftPersistentDataContainer.this.put(key, value);
                return before;
            }

            @Override
            public net.minecraft.nbt.Tag remove(Object key) {
                net.minecraft.nbt.Tag before = get(key);
                if (before != null) removeRaw((String) key);
                return before;
            }
        };
    }

    /** Paper {@code getTagsCloned()}: 항목들의 사본 지도. */
    public java.util.Map<String, net.minecraft.nbt.Tag> getTagsCloned() {
        java.util.Map<String, net.minecraft.nbt.Tag> out = new java.util.HashMap<>();
        if (isEmpty()) return out;
        net.minecraft.nbt.CompoundTag now = toTagCompound();   // 이미 사본이다
        for (String key : now.getAllKeys()) out.put(key, now.get(key));
        return out;
    }

    /** Paper {@code serialize()}: 설정 파일에 적는 꼴. */
    @SuppressWarnings("unchecked")
    public java.util.Map<String, Object> serialize() {
        return (java.util.Map<String, Object>) org.bukkit.craftbukkit.util.CraftNBTTagConfigSerializer.serialize(toTagCompound());
    }

    private void removeRaw(String key) {
        if (body instanceof org.domi.furnace.compat.paper.PdcBody b) {
            b.removeRaw(key);
            return;
        }
        NamespacedKey parsed = NamespacedKey.fromString(key);
        if (parsed != null) body.remove(parsed);
    }

    /** Paper: 항목 지도끼리 견준다. */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CraftPersistentDataContainer c)) return false;
        return isEmpty() ? c.isEmpty() : toTagCompound().equals(c.toTagCompound());
    }

    @Override
    public int hashCode() { return 3 + toTagCompound().hashCode(); }
}
