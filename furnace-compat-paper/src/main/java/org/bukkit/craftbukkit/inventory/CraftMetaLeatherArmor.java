package org.bukkit.craftbukkit.inventory;

import com.google.common.collect.ImmutableMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.domi.furnace.compat.paper.MetaKind;

/** 가죽 말 갑옷의 색(display.color). 가죽 방어구에도 붙일 수 있다. 정하지 않은 색은 기본 가죽색이다. */
@DelegateDeserialization(CraftMetaItem.SerializableMeta.class)
class CraftMetaLeatherArmor extends CraftMetaItem implements LeatherArmorMeta {

    static final ItemMetaKey COLOR = new ItemMetaKey("color");

    private Color color = CraftItemFactory.DEFAULT_LEATHER_COLOR;

    CraftMetaLeatherArmor(CraftMetaItem meta) {
        super(meta);
        readColor(this, meta);
    }

    CraftMetaLeatherArmor(CompoundTag tag) {
        super(tag);
        readColor(this, tag);
    }

    CraftMetaLeatherArmor(Map<String, Object> map) {
        super(map);
        readColor(this, map);
    }

    @Override
    void applyToItem(CompoundTag itemTag) {
        super.applyToItem(itemTag);
        applyColor(this, itemTag);
    }

    @Override
    boolean isEmpty() { return super.isEmpty() && isLeatherArmorEmpty(); }

    boolean isLeatherArmorEmpty() { return !hasColor(); }

    @Override
    boolean applicableTo(Material type) {
        MetaKind kind = MetaKind.of(type);
        return kind == MetaKind.LEATHER_ARMOR || kind == MetaKind.COLORABLE_ARMOR;
    }

    @Override
    public CraftMetaLeatherArmor clone() { return (CraftMetaLeatherArmor) super.clone(); }

    @Override
    public Color getColor() { return color; }

    @Override
    public void setColor(Color color) { this.color = color == null ? CraftItemFactory.DEFAULT_LEATHER_COLOR : color; }

    boolean hasColor() { return hasColor(this); }

    @Override
    ImmutableMap.Builder<String, Object> serialize(ImmutableMap.Builder<String, Object> builder) {
        super.serialize(builder);
        serialize(this, builder);
        return builder;
    }

    @Override
    boolean equalsCommon(CraftMetaItem meta) {
        return super.equalsCommon(meta) && (!(meta instanceof CraftMetaLeatherArmor that) || color.equals(that.color));
    }

    @Override
    boolean notUncommon(CraftMetaItem meta) { return super.notUncommon(meta) && (meta instanceof CraftMetaLeatherArmor || isLeatherArmorEmpty()); }

    @Override
    int applyHash() {
        int hash = super.applyHash();
        return hasColor() ? CraftMetaLeatherArmor.class.hashCode() ^ hash ^ color.hashCode() : hash;
    }

    // ---- CraftMetaColorableArmor 와 같이 쓰는 색 규칙

    static void readColor(LeatherArmorMeta meta, CraftMetaItem other) {
        if (other instanceof CraftMetaLeatherArmor armor) meta.setColor(armor.color);
    }

    static void readColor(LeatherArmorMeta meta, CompoundTag tag) {
        CompoundTag display = tag.getCompound(DISPLAY.NBT);
        if (!display.contains(COLOR.NBT)) return;
        try {
            meta.setColor(Color.fromRGB(display.getInt(COLOR.NBT)));
        } catch (IllegalArgumentException outOfRange) {
            // 색 범위를 넘는 값은 기본색으로 둔다
        }
    }

    static void readColor(LeatherArmorMeta meta, Map<String, Object> map) {
        meta.setColor(SerializableMeta.getObject(Color.class, map, COLOR.BUKKIT, true));
    }

    static boolean hasColor(LeatherArmorMeta meta) { return !CraftItemFactory.DEFAULT_LEATHER_COLOR.equals(meta.getColor()); }

    static void applyColor(LeatherArmorMeta meta, CompoundTag tag) {
        if (hasColor(meta)) ((CraftMetaItem) meta).setDisplayTag(tag, COLOR.NBT, IntTag.valueOf(meta.getColor().asRGB()));
    }

    static void serialize(LeatherArmorMeta meta, ImmutableMap.Builder<String, Object> builder) {
        if (hasColor(meta)) builder.put(COLOR.BUKKIT, meta.getColor());
    }
}
