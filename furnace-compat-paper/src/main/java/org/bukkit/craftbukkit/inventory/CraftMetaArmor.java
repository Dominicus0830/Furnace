package org.bukkit.craftbukkit.inventory;

import com.google.common.collect.ImmutableMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;
import org.domi.furnace.compat.paper.MetaKind;

/** 방어구 장식(Trim:{material,pattern}). */
@DelegateDeserialization(CraftMetaItem.SerializableMeta.class)
public class CraftMetaArmor extends CraftMetaItem implements ArmorMeta {

    static final ItemMetaKey TRIM = new ItemMetaKey("Trim", "trim");
    static final ItemMetaKey TRIM_MATERIAL = new ItemMetaKey("material");
    static final ItemMetaKey TRIM_PATTERN = new ItemMetaKey("pattern");

    private ArmorTrim trim;

    CraftMetaArmor(CraftMetaItem meta) {
        super(meta);
        if (meta instanceof CraftMetaArmor other) trim = other.trim;
    }

    CraftMetaArmor(CompoundTag tag) {
        super(tag);
        CompoundTag from = tag.getCompound(TRIM.NBT);
        if (from.contains(TRIM_MATERIAL.NBT, Tag.TAG_STRING) && from.contains(TRIM_PATTERN.NBT, Tag.TAG_STRING)) {
            trim = trim(from.getString(TRIM_MATERIAL.NBT), from.getString(TRIM_PATTERN.NBT));
        }
    }

    CraftMetaArmor(Map<String, Object> map) {
        super(map);
        Map<?, ?> from = SerializableMeta.getObject(Map.class, map, TRIM.BUKKIT, true);
        if (from != null) trim = trim(SerializableMeta.getString(from, TRIM_MATERIAL.BUKKIT, true), SerializableMeta.getString(from, TRIM_PATTERN.BUKKIT, true));
    }

    /** 둘 중 하나라도 모르는 이름이면 장식이 없는 것이다. */
    private ArmorTrim trim(String materialName, String patternName) {
        TrimMaterial material = getRegistry(Registry.TRIM_MATERIAL, materialName);
        TrimPattern pattern = getRegistry(Registry.TRIM_PATTERN, patternName);
        return material != null && pattern != null ? new ArmorTrim(material, pattern) : null;
    }

    public <T extends Keyed> T getRegistry(Registry<T> registry, String value) {
        NamespacedKey key = value == null || value.isEmpty() ? null : NamespacedKey.fromString(value);
        return key == null ? null : registry.get(key);
    }

    @Override
    void applyToItem(CompoundTag itemTag) {
        super.applyToItem(itemTag);
        if (!hasTrim()) return;
        CompoundTag out = new CompoundTag();
        out.putString(TRIM_MATERIAL.NBT, trim.getMaterial().getKey().toString());
        out.putString(TRIM_PATTERN.NBT, trim.getPattern().getKey().toString());
        itemTag.put(TRIM.NBT, out);
    }

    @Override
    boolean applicableTo(Material type) {
        MetaKind kind = MetaKind.of(type);
        return kind == MetaKind.ARMOR || kind == MetaKind.COLORABLE_ARMOR;
    }

    @Override
    boolean equalsCommon(CraftMetaItem that) {
        return super.equalsCommon(that) && (!(that instanceof CraftMetaArmor other) || Objects.equals(trim, other.trim));
    }

    @Override
    boolean notUncommon(CraftMetaItem meta) { return super.notUncommon(meta) && (meta instanceof CraftMetaArmor || !hasTrim()); }

    @Override
    boolean isEmpty() { return super.isEmpty() && !hasTrim(); }

    @Override
    int applyHash() {
        int hash = super.applyHash();
        return hasTrim() ? CraftMetaArmor.class.hashCode() ^ (61 * hash + trim.hashCode()) : hash;
    }

    @Override
    public CraftMetaArmor clone() { return (CraftMetaArmor) super.clone(); }

    @Override
    ImmutableMap.Builder<String, Object> serialize(ImmutableMap.Builder<String, Object> builder) {
        super.serialize(builder);
        if (hasTrim()) {
            Map<String, String> out = new HashMap<>();
            out.put(TRIM_MATERIAL.BUKKIT, trim.getMaterial().getKey().toString());
            out.put(TRIM_PATTERN.BUKKIT, trim.getPattern().getKey().toString());
            builder.put(TRIM.BUKKIT, out);
        }
        return builder;
    }

    @Override
    public boolean hasTrim() { return trim != null; }

    @Override
    public void setTrim(ArmorTrim trim) { this.trim = trim; }

    @Override
    public ArmorTrim getTrim() { return trim; }
}
