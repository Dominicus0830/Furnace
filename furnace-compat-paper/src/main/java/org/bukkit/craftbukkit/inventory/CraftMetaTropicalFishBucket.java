package org.bukkit.craftbukkit.inventory;

import com.google.common.collect.ImmutableMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.craftbukkit.entity.CraftTropicalFish;
import org.bukkit.entity.TropicalFish;
import org.bukkit.inventory.meta.TropicalFishBucketMeta;

/** 열대어 양동이: 모양과 색(BucketVariantTag)과 담긴 엔티티 값(EntityTag). */
@DelegateDeserialization(CraftMetaItem.SerializableMeta.class)
class CraftMetaTropicalFishBucket extends CraftMetaItem implements TropicalFishBucketMeta {

    static final ItemMetaKey VARIANT = new ItemMetaKey("BucketVariantTag", "fish-variant");
    static final ItemMetaKey ENTITY_TAG = new ItemMetaKey("EntityTag", "entity-tag");

    private Integer variant;
    private CompoundTag entityTag;

    CraftMetaTropicalFishBucket(CraftMetaItem meta) {
        super(meta);
        if (meta instanceof CraftMetaTropicalFishBucket other) {
            variant = other.variant;
            entityTag = other.entityTag;
        }
    }

    CraftMetaTropicalFishBucket(CompoundTag tag) {
        super(tag);
        if (tag.contains(VARIANT.NBT, Tag.TAG_INT)) variant = tag.getInt(VARIANT.NBT);
        if (tag.contains(ENTITY_TAG.NBT)) entityTag = tag.getCompound(ENTITY_TAG.NBT).copy();
    }

    CraftMetaTropicalFishBucket(Map<String, Object> map) {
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
    boolean applicableTo(Material type) { return type == Material.TROPICAL_FISH_BUCKET; }

    @Override
    boolean isEmpty() { return super.isEmpty() && isBucketEmpty(); }

    boolean isBucketEmpty() { return !hasVariant() && entityTag == null; }

    @Override
    public DyeColor getPatternColor() { return CraftTropicalFish.getPatternColor(variant); }

    @Override
    public void setPatternColor(DyeColor color) {
        if (variant == null) variant = 0;
        variant = CraftTropicalFish.getData(color, getBodyColor(), getPattern());
    }

    @Override
    public DyeColor getBodyColor() { return CraftTropicalFish.getBodyColor(variant); }

    @Override
    public void setBodyColor(DyeColor color) {
        if (variant == null) variant = 0;
        variant = CraftTropicalFish.getData(getPatternColor(), color, getPattern());
    }

    @Override
    public TropicalFish.Pattern getPattern() { return CraftTropicalFish.getPattern(variant); }

    @Override
    public void setPattern(TropicalFish.Pattern pattern) {
        if (variant == null) variant = 0;
        variant = CraftTropicalFish.getData(getPatternColor(), getBodyColor(), pattern);
    }

    @Override
    public boolean hasVariant() { return variant != null; }

    @Override
    boolean equalsCommon(CraftMetaItem meta) {
        if (!super.equalsCommon(meta)) return false;
        return !(meta instanceof CraftMetaTropicalFishBucket that) || Objects.equals(variant, that.variant) && Objects.equals(entityTag, that.entityTag);
    }

    @Override
    boolean notUncommon(CraftMetaItem meta) { return super.notUncommon(meta) && (meta instanceof CraftMetaTropicalFishBucket || isBucketEmpty()); }

    @Override
    int applyHash() {
        int original = super.applyHash();
        int hash = original;
        if (hasVariant()) hash = 61 * hash + variant;
        if (entityTag != null) hash = 61 * hash + entityTag.hashCode();
        return original != hash ? CraftMetaTropicalFishBucket.class.hashCode() ^ hash : hash;
    }

    @Override
    public CraftMetaTropicalFishBucket clone() {
        CraftMetaTropicalFishBucket c = (CraftMetaTropicalFishBucket) super.clone();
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
