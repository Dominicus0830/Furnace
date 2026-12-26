package org.bukkit.craftbukkit.inventory;

import java.util.Map;
import java.util.Objects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.bukkit.Material;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.domi.furnace.compat.paper.MetaKind;

/** 놓거나 부으면 엔티티가 되는 아이템(물고기 양동이·액자·그림): 엔티티 값(EntityTag)을 그대로 든다. */
@DelegateDeserialization(CraftMetaItem.SerializableMeta.class)
public class CraftMetaEntityTag extends CraftMetaItem {

    static final ItemMetaKey ENTITY_TAG = new ItemMetaKey("EntityTag", "entity-tag");

    CompoundTag entityTag;

    CraftMetaEntityTag(CraftMetaItem meta) {
        super(meta);
        if (meta instanceof CraftMetaEntityTag other) entityTag = other.entityTag;
    }

    CraftMetaEntityTag(CompoundTag tag) {
        super(tag);
        if (tag.contains(ENTITY_TAG.NBT)) entityTag = tag.getCompound(ENTITY_TAG.NBT).copy();
    }

    CraftMetaEntityTag(Map<String, Object> map) { super(map); }

    @Override
    void deserializeInternal(CompoundTag tag, Object context) {
        super.deserializeInternal(tag, context);
        if (tag.contains(ENTITY_TAG.NBT)) entityTag = tag.getCompound(ENTITY_TAG.NBT);
    }

    @Override
    void serializeInternal(Map<String, Tag> internalTags) {
        if (entityTag != null && !entityTag.isEmpty()) internalTags.put(ENTITY_TAG.NBT, entityTag);
    }

    @Override
    void applyToItem(CompoundTag tag) {
        super.applyToItem(tag);
        if (entityTag != null) tag.put(ENTITY_TAG.NBT, entityTag);
    }

    @Override
    boolean applicableTo(Material type) { return MetaKind.of(type) == MetaKind.ENTITY_TAG; }

    @Override
    boolean isEmpty() { return super.isEmpty() && isEntityTagEmpty(); }

    boolean isEntityTagEmpty() { return entityTag == null; }

    @Override
    boolean equalsCommon(CraftMetaItem meta) {
        return super.equalsCommon(meta) && (!(meta instanceof CraftMetaEntityTag that) || Objects.equals(entityTag, that.entityTag));
    }

    @Override
    boolean notUncommon(CraftMetaItem meta) { return super.notUncommon(meta) && (meta instanceof CraftMetaEntityTag || isEntityTagEmpty()); }

    @Override
    int applyHash() {
        int hash = super.applyHash();
        return entityTag != null ? CraftMetaEntityTag.class.hashCode() ^ (73 * hash + entityTag.hashCode()) : hash;
    }

    @Override
    public CraftMetaEntityTag clone() {
        CraftMetaEntityTag c = (CraftMetaEntityTag) super.clone();
        if (entityTag != null) c.entityTag = entityTag.copy();
        return c;
    }
}
