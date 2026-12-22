package org.bukkit.craftbukkit.persistence;

import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;

/** Paper DirtyCraftPersistentDataContainer — 바뀌었는지 기억하는 메모리 묶음(청크·구조물 시작·습격처럼 저장할지 정해야 하는 곳이 쓴다). */
public final class DirtyCraftPersistentDataContainer extends CraftPersistentDataContainer {

    private boolean dirty;

    public DirtyCraftPersistentDataContainer(Map<String, Tag> tags, CraftPersistentDataTypeRegistry registry) {
        super(tags, registry);
        dirty = false;   // 처음 담은 값은 바뀐 것이 아니다
    }

    public DirtyCraftPersistentDataContainer(CraftPersistentDataTypeRegistry registry) { super(registry); }

    /** Furnace: 주인에게서 읽고 쓰는 몸을 감싼다(서버 청크가 든 구조물 시작점). */
    DirtyCraftPersistentDataContainer(org.bukkit.persistence.PersistentDataContainer body) { super(body); }

    public boolean dirty() { return dirty; }

    public void dirty(boolean dirty) { this.dirty = dirty; }

    @Override
    public <T, Z> void set(NamespacedKey key, PersistentDataType<T, Z> type, Z value) {
        super.set(key, type, value);
        dirty(true);
    }

    @Override
    public void remove(NamespacedKey key) {
        super.remove(key);
        dirty(true);
    }

    @Override
    public void put(String key, Tag tag) {
        super.put(key, tag);
        dirty(true);
    }

    @Override
    public void putAll(CompoundTag compound) {
        super.putAll(compound);
        dirty(true);
    }

    @Override
    public void putAll(Map<String, Tag> tags) {
        super.putAll(tags);
        dirty(true);
    }
}
