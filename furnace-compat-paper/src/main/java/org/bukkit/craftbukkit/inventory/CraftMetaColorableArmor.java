package org.bukkit.craftbukkit.inventory;

import com.google.common.collect.ImmutableMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.inventory.meta.ColorableArmorMeta;
import org.domi.furnace.compat.paper.MetaKind;

/** 가죽 방어구: 장식과 색. */
@DelegateDeserialization(CraftMetaItem.SerializableMeta.class)
public class CraftMetaColorableArmor extends CraftMetaArmor implements ColorableArmorMeta {

    private Color color = CraftItemFactory.DEFAULT_LEATHER_COLOR;

    CraftMetaColorableArmor(CraftMetaItem meta) {
        super(meta);
        CraftMetaLeatherArmor.readColor(this, meta);
    }

    CraftMetaColorableArmor(CompoundTag tag) {
        super(tag);
        CraftMetaLeatherArmor.readColor(this, tag);
    }

    CraftMetaColorableArmor(Map<String, Object> map) {
        super(map);
        CraftMetaLeatherArmor.readColor(this, map);
    }

    @Override
    void applyToItem(CompoundTag itemTag) {
        super.applyToItem(itemTag);
        CraftMetaLeatherArmor.applyColor(this, itemTag);
    }

    @Override
    boolean isEmpty() { return super.isEmpty() && isLeatherArmorEmpty(); }

    boolean isLeatherArmorEmpty() { return !hasColor(); }

    @Override
    boolean applicableTo(Material type) { return MetaKind.of(type) == MetaKind.COLORABLE_ARMOR; }

    @Override
    public CraftMetaColorableArmor clone() { return (CraftMetaColorableArmor) super.clone(); }

    @Override
    public Color getColor() { return color; }

    @Override
    public void setColor(Color color) { this.color = color == null ? CraftItemFactory.DEFAULT_LEATHER_COLOR : color; }

    boolean hasColor() { return CraftMetaLeatherArmor.hasColor(this); }

    @Override
    ImmutableMap.Builder<String, Object> serialize(ImmutableMap.Builder<String, Object> builder) {
        super.serialize(builder);
        CraftMetaLeatherArmor.serialize(this, builder);
        return builder;
    }

    @Override
    boolean equalsCommon(CraftMetaItem meta) {
        return super.equalsCommon(meta) && (!(meta instanceof CraftMetaColorableArmor that) || color.equals(that.color));
    }

    @Override
    boolean notUncommon(CraftMetaItem meta) { return super.notUncommon(meta) && (meta instanceof CraftMetaColorableArmor || isLeatherArmorEmpty()); }

    @Override
    int applyHash() {
        int hash = super.applyHash();
        return hasColor() ? CraftMetaColorableArmor.class.hashCode() ^ hash ^ color.hashCode() : hash;
    }
}
