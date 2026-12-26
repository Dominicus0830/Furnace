package org.bukkit.craftbukkit.inventory;

import com.google.common.collect.ImmutableMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.bukkit.Material;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.entity.Axolotl;
import org.bukkit.inventory.meta.AxolotlBucketMeta;

/** 아홀로틀 양동이: 변종(Variant)과 담긴 엔티티 값(EntityTag). */
@DelegateDeserialization(CraftMetaItem.SerializableMeta.class)
public class CraftMetaAxolotlBucket extends CraftMetaItem implements AxolotlBucketMeta {

    static final ItemMetaKey VARIANT = new ItemMetaKey("Variant", "axolotl-variant");
    static final ItemMetaKey ENTITY_TAG = new ItemMetaKey("EntityTag", "entity-tag");

    private Integer variant;
    private CompoundTag entityTag;

    CraftMetaAxolotlBucket(CraftMetaItem meta) {
        super(meta);
        if (meta instanceof CraftMetaAxolotlBucket other) {
            variant = other.variant;
            entityTag = other.entityTag;
        }
    }

    CraftMetaAxolotlBucket(CompoundTag tag) {
        super(tag);
        if (tag.contains(VARIANT.NBT, Tag.TAG_INT)) variant = tag.getInt(VARIANT.NBT);
        if (tag.contains(ENTITY_TAG.NBT)) entityTag = tag.getCompound(ENTITY_TAG.NBT).copy();
    }

    CraftMetaAxolotlBucket(Map<String, Object> map) {
        super(map);
        variant = SerializableMeta.getObject(Integer.class, map, VARIANT.BUKKIT, true);
    }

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
        if (hasVariant()) tag.putInt(VARIANT.NBT, variant);
        if (entityTag != null) tag.put(ENTITY_TAG.NBT, entityTag);
    }

    @Override
    boolean applicableTo(Material type) { return type == Material.AXOLOTL_BUCKET; }

    @Override
    boolean isEmpty() { return super.isEmpty() && isBucketEmpty(); }

    boolean isBucketEmpty() { return !hasVariant() && entityTag == null; }

    @Override
    public Axolotl.Variant getVariant() { return Axolotl.Variant.values()[variant]; }

    @Override
    public void setVariant(Axolotl.Variant variant) { this.variant = (variant == null ? Axolotl.Variant.LUCY : variant).ordinal(); }

    @Override
    public boolean hasVariant() { return variant != null; }

    @Override
    boolean equalsCommon(CraftMetaItem meta) {
        if (!super.equalsCommon(meta)) return false;
        return !(meta instanceof CraftMetaAxolotlBucket that) || Objects.equals(variant, that.variant) && Objects.equals(entityTag, that.entityTag);
    }

    @Override
    boolean notUncommon(CraftMetaItem meta) { return super.notUncommon(meta) && (meta instanceof CraftMetaAxolotlBucket || isBucketEmpty()); }

    @Override
    int applyHash() {
        int original = super.applyHash();
        int hash = original;
        if (hasVariant()) hash = 61 * hash + variant;
        if (entityTag != null) hash = 61 * hash + entityTag.hashCode();
        return original != hash ? CraftMetaAxolotlBucket.class.hashCode() ^ hash : hash;
    }

    @Override
    public CraftMetaAxolotlBucket clone() {
        CraftMetaAxolotlBucket c = (CraftMetaAxolotlBucket) super.clone();
        if (entityTag != null) c.entityTag = entityTag.copy();
        return c;
    }

    @Override
    ImmutableMap.Builder<String, Object> serialize(ImmutableMap.Builder<String, Object> builder) {
        super.serialize(builder);
        if (hasVariant()) builder.put(VARIANT.BUKKIT, variant);
        return builder;
    }
}
