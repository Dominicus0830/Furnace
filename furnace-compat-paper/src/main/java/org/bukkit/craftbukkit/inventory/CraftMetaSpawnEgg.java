package org.bukkit.craftbukkit.inventory;

import java.util.Map;
import java.util.Objects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.bukkit.Material;
import org.bukkit.Registry;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.craftbukkit.util.CraftNamespacedKey;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.meta.SpawnEggMeta;
import org.domi.furnace.compat.paper.MetaKind;

/**
 * 생성 알: 생성할 엔티티의 값(EntityTag). spawnedType 은 1.13 이전 저장물(알 하나가 내구도·id 로 종류를 정하던 때)을 되읽을 때만 있고,
 * 그때는 스택에 넣으면 아이템 종류가 그 엔티티의 알로 바뀐다({@link #updateMaterial}).
 */
@DelegateDeserialization(CraftMetaItem.SerializableMeta.class)
public class CraftMetaSpawnEgg extends CraftMetaItem implements SpawnEggMeta {

    static final ItemMetaKey ENTITY_TAG = new ItemMetaKey("EntityTag", "entity-tag");
    static final ItemMetaKey ENTITY_ID = new ItemMetaKey("id");

    private EntityType spawnedType;
    private CompoundTag entityTag;

    CraftMetaSpawnEgg(CraftMetaItem meta) {
        super(meta);
        if (meta instanceof CraftMetaSpawnEgg other) {
            spawnedType = other.spawnedType;
            updateMaterial(null);
        }
    }

    CraftMetaSpawnEgg(CompoundTag tag) {
        super(tag);
        if (tag.contains(ENTITY_TAG.NBT)) entityTag = tag.getCompound(ENTITY_TAG.NBT).copy();
    }

    CraftMetaSpawnEgg(Map<String, Object> map) {
        super(map);
        readType(map);
    }

    @SuppressWarnings("deprecation")
    private void readType(Map<?, ?> map) {
        String type = SerializableMeta.getString(map, ENTITY_ID.BUKKIT, true);
        if (type != null) spawnedType = EntityType.fromName(type);
    }

    @Override
    @SuppressWarnings("deprecation")
    void deserializeInternal(CompoundTag tag, Object context) {
        super.deserializeInternal(tag, context);
        if (!tag.contains(ENTITY_TAG.NBT)) return;
        entityTag = tag.getCompound(ENTITY_TAG.NBT);
        if (context instanceof Map<?, ?> map) readType(map);
        if (spawnedType != null) entityTag.remove(ENTITY_ID.NBT);
        if (entityTag.contains(ENTITY_ID.NBT)) {
            spawnedType = EntityType.fromName(new net.minecraft.resources.ResourceLocation(entityTag.getString(ENTITY_ID.NBT)).getPath());
        }
    }

    @Override
    void serializeInternal(Map<String, Tag> internalTags) {
        if (entityTag != null && !entityTag.isEmpty()) internalTags.put(ENTITY_TAG.NBT, entityTag);
    }

    @Override
    void applyToItem(CompoundTag tag) {
        super.applyToItem(tag);
        if (isSpawnEggEmpty()) return;
        if (entityTag == null) entityTag = new CompoundTag();
        tag.put(ENTITY_TAG.NBT, entityTag);
    }

    @Override
    boolean applicableTo(Material type) { return MetaKind.of(type) == MetaKind.SPAWN_EGG; }

    @Override
    boolean isEmpty() { return super.isEmpty() && isSpawnEggEmpty(); }

    boolean isSpawnEggEmpty() { return !hasSpawnedType() && entityTag == null; }

    boolean hasSpawnedType() { return spawnedType != null; }

    @Override
    public EntityType getSpawnedType() { throw new UnsupportedOperationException("Must check item type to get spawned type"); }

    @Override
    public void setSpawnedType(EntityType type) { throw new UnsupportedOperationException("Must change item type to set spawned type"); }

    @Override
    public EntityType getCustomSpawnedType() {
        if (entityTag == null) return null;
        org.bukkit.NamespacedKey key = CraftNamespacedKey.fromStringOrNull(entityTag.getString(ENTITY_ID.NBT));
        return key == null ? null : Registry.ENTITY_TYPE.get(key);
    }

    @Override
    public void setCustomSpawnedType(EntityType type) {
        if (type == null) {
            if (entityTag != null) entityTag.remove(ENTITY_ID.NBT);
            return;
        }
        if (entityTag == null) entityTag = new CompoundTag();
        entityTag.putString(ENTITY_ID.NBT, type.getKey().toString());
    }

    @Override
    boolean equalsCommon(CraftMetaItem meta) {
        if (!super.equalsCommon(meta)) return false;
        if (!(meta instanceof CraftMetaSpawnEgg that)) return true;
        return hasSpawnedType() ? spawnedType == that.spawnedType : !that.hasSpawnedType() && Objects.equals(entityTag, that.entityTag);
    }

    @Override
    boolean notUncommon(CraftMetaItem meta) { return super.notUncommon(meta) && (meta instanceof CraftMetaSpawnEgg || isSpawnEggEmpty()); }

    @Override
    int applyHash() {
        int original = super.applyHash();
        int hash = original;
        if (hasSpawnedType()) hash = 73 * hash + spawnedType.hashCode();
        if (entityTag != null) hash = 73 * hash + entityTag.hashCode();
        return original != hash ? CraftMetaSpawnEgg.class.hashCode() ^ hash : hash;
    }

    @Override
    public CraftMetaSpawnEgg clone() {
        CraftMetaSpawnEgg c = (CraftMetaSpawnEgg) super.clone();
        if (entityTag != null) c.entityTag = entityTag.copy();
        return c;
    }

    @Override
    @SuppressWarnings("deprecation")
    final Material updateMaterial(Material material) {
        if (spawnedType == null) {   // 1.8 이전: 내구도가 엔티티 번호였다
            spawnedType = EntityType.fromId(getDamage());
            setDamage(0);
        }
        if (spawnedType == null) return super.updateMaterial(material);
        if (entityTag != null) entityTag.remove(ENTITY_ID.NBT);
        Material egg = Material.getMaterial(spawnedType.name() + "_SPAWN_EGG");
        return egg != null ? egg : super.updateMaterial(material);
    }
}
