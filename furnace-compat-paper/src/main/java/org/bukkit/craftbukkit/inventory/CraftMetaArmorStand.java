package org.bukkit.craftbukkit.inventory;

import com.destroystokyo.paper.inventory.meta.ArmorStandMeta;
import com.google.common.collect.ImmutableMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.bukkit.Material;
import org.bukkit.configuration.serialization.DelegateDeserialization;

/** 갑옷 거치대: 놓을 거치대의 상태(EntityTag). 정하지 않은 칸(null)과 거짓은 다르다. */
@DelegateDeserialization(CraftMetaItem.SerializableMeta.class)
public class CraftMetaArmorStand extends CraftMetaItem implements ArmorStandMeta {

    static final ItemMetaKey ENTITY_TAG = new ItemMetaKey("EntityTag", "entity-tag");
    static final ItemMetaKey INVISIBLE = new ItemMetaKey("Invisible", "invisible");
    static final ItemMetaKey NO_BASE_PLATE = new ItemMetaKey("NoBasePlate", "no-base-plate");
    static final ItemMetaKey SHOW_ARMS = new ItemMetaKey("ShowArms", "show-arms");
    static final ItemMetaKey SMALL = new ItemMetaKey("Small", "small");
    static final ItemMetaKey MARKER = new ItemMetaKey("Marker", "marker");

    private Boolean invisible;
    private Boolean noBasePlate;
    private Boolean showArms;
    private Boolean small;
    private Boolean marker;
    CompoundTag entityTag;

    CraftMetaArmorStand(CraftMetaItem meta) {
        super(meta);
        if (!(meta instanceof CraftMetaArmorStand other)) return;
        invisible = other.invisible;
        noBasePlate = other.noBasePlate;
        showArms = other.showArms;
        small = other.small;
        marker = other.marker;
        entityTag = other.entityTag;
    }

    CraftMetaArmorStand(CompoundTag tag) {
        super(tag);
        if (!tag.contains(ENTITY_TAG.NBT)) return;
        entityTag = tag.getCompound(ENTITY_TAG.NBT).copy();
        invisible = read(INVISIBLE);
        noBasePlate = read(NO_BASE_PLATE);
        showArms = read(SHOW_ARMS);
        small = read(SMALL);
        marker = read(MARKER);
    }

    private Boolean read(ItemMetaKey key) { return entityTag.contains(key.NBT) ? entityTag.getBoolean(key.NBT) : null; }

    CraftMetaArmorStand(Map<String, Object> map) {
        super(map);
        // Paper: 설정 파일에서 되읽으면 적히지 않은 칸도 거짓으로 정해진다
        invisible = SerializableMeta.getBoolean(map, INVISIBLE.BUKKIT);
        noBasePlate = SerializableMeta.getBoolean(map, NO_BASE_PLATE.BUKKIT);
        showArms = SerializableMeta.getBoolean(map, SHOW_ARMS.BUKKIT);
        small = SerializableMeta.getBoolean(map, SMALL.BUKKIT);
        marker = SerializableMeta.getBoolean(map, MARKER.BUKKIT);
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
        if (isArmorStandEmpty()) return;
        if (entityTag == null) entityTag = new CompoundTag();
        write(INVISIBLE, invisible);
        write(NO_BASE_PLATE, noBasePlate);
        write(SHOW_ARMS, showArms);
        write(SMALL, small);
        write(MARKER, marker);
        tag.put(ENTITY_TAG.NBT, entityTag);
    }

    private void write(ItemMetaKey key, Boolean value) {
        if (value != null) entityTag.putBoolean(key.NBT, value);
    }

    @Override
    boolean applicableTo(Material type) { return type == Material.ARMOR_STAND; }

    @Override
    boolean isEmpty() { return super.isEmpty() && isArmorStandEmpty(); }

    boolean isArmorStandEmpty() {
        return invisible == null && noBasePlate == null && showArms == null && small == null && marker == null && entityTag == null;
    }

    @Override
    boolean equalsCommon(CraftMetaItem meta) {
        if (!super.equalsCommon(meta)) return false;
        return !(meta instanceof CraftMetaArmorStand that) || invisible == that.invisible && noBasePlate == that.noBasePlate
                && showArms == that.showArms && small == that.small && marker == that.marker;
    }

    @Override
    boolean notUncommon(CraftMetaItem meta) { return super.notUncommon(meta) && (meta instanceof CraftMetaArmorStand || isArmorStandEmpty()); }

    @Override
    int applyHash() {
        int original = super.applyHash();
        int hash = original;
        hash += entityTag != null ? 73 * hash + entityTag.hashCode() : 0;
        for (boolean set : new boolean[] {isInvisible(), hasNoBasePlate(), shouldShowArms(), isSmall(), isMarker()}) hash += set ? 61 * hash + 1231 : 0;
        return original != hash ? CraftMetaArmorStand.class.hashCode() ^ hash : hash;
    }

    @Override
    ImmutableMap.Builder<String, Object> serialize(ImmutableMap.Builder<String, Object> builder) {
        super.serialize(builder);
        if (invisible != null) builder.put(INVISIBLE.BUKKIT, invisible);
        if (noBasePlate != null) builder.put(NO_BASE_PLATE.BUKKIT, noBasePlate);
        if (showArms != null) builder.put(SHOW_ARMS.BUKKIT, showArms);
        if (small != null) builder.put(SMALL.BUKKIT, small);
        if (marker != null) builder.put(MARKER.BUKKIT, marker);
        return builder;
    }

    @Override
    public CraftMetaArmorStand clone() {
        CraftMetaArmorStand c = (CraftMetaArmorStand) super.clone();
        if (entityTag != null) c.entityTag = entityTag.copy();
        return c;
    }

    @Override
    public boolean isInvisible() { return invisible != null && invisible; }

    @Override
    public boolean hasNoBasePlate() { return noBasePlate != null && noBasePlate; }

    @Override
    public boolean shouldShowArms() { return showArms != null && showArms; }

    @Override
    public boolean isSmall() { return small != null && small; }

    @Override
    public boolean isMarker() { return marker != null && marker; }

    @Override
    public void setInvisible(boolean invisible) { this.invisible = invisible; }

    @Override
    public void setNoBasePlate(boolean noBasePlate) { this.noBasePlate = noBasePlate; }

    @Override
    public void setShowArms(boolean showArms) { this.showArms = showArms; }

    @Override
    public void setSmall(boolean small) { this.small = small; }

    @Override
    public void setMarker(boolean marker) { this.marker = marker; }
}
