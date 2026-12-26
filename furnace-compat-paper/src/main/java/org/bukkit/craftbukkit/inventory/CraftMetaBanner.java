package org.bukkit.craftbukkit.inventory;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.block.banner.Pattern;
import org.bukkit.block.banner.PatternType;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.inventory.meta.BannerMeta;
import org.domi.furnace.compat.paper.MetaKind;

/** 현수막: 무늬 목록(BlockEntityTag.Patterns). 쓸 때는 무늬가 없어도 BlockEntityTag 를 새로 만든다(Paper — 그 안의 다른 값은 남지 않는다). */
@DelegateDeserialization(CraftMetaItem.SerializableMeta.class)
public class CraftMetaBanner extends CraftMetaItem implements BannerMeta {

    static final ItemMetaKey BASE = new ItemMetaKey("Base", "base-color");
    static final ItemMetaKey PATTERNS = new ItemMetaKey("Patterns", "patterns");
    static final ItemMetaKey COLOR = new ItemMetaKey("Color", "color");
    static final ItemMetaKey PATTERN = new ItemMetaKey("Pattern", "pattern");
    /** 읽을 때 받아들이는 무늬 수(Paper). */
    private static final int MOST_READ = 20;

    private DyeColor base;
    private List<Pattern> patterns = new ArrayList<>();

    CraftMetaBanner(CraftMetaItem meta) {
        super(meta);
        if (!(meta instanceof CraftMetaBanner other)) return;
        base = other.base;
        patterns = new ArrayList<>(other.patterns);
    }

    @SuppressWarnings("deprecation")
    CraftMetaBanner(CompoundTag tag) {
        super(tag);
        CompoundTag entity = tag.getCompound("BlockEntityTag");
        if (entity.contains(BASE.NBT)) base = DyeColor.getByWoolData((byte) entity.getInt(BASE.NBT));
        ListTag list = entity.getList(PATTERNS.NBT, Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(list.size(), MOST_READ); i++) {
            CompoundTag p = list.getCompound(i);
            DyeColor color = DyeColor.getByWoolData((byte) p.getInt(COLOR.NBT));
            PatternType pattern = PatternType.getByIdentifier(p.getString(PATTERN.NBT));
            if (color != null && pattern != null) patterns.add(new Pattern(color, pattern));
        }
    }

    CraftMetaBanner(Map<String, Object> map) {
        super(map);
        String name = SerializableMeta.getString(map, BASE.BUKKIT, true);
        if (name != null) base = DyeColor.legacyValueOf(name);
        Iterable<?> from = SerializableMeta.getObject(Iterable.class, map, PATTERNS.BUKKIT, true);
        if (from == null) return;
        for (Object o : from) {
            Preconditions.checkArgument(o instanceof Pattern, "Object (%s) in pattern list is not valid", o.getClass());
            addPattern((Pattern) o);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    void applyToItem(CompoundTag tag) {
        super.applyToItem(tag);
        CompoundTag entity = new CompoundTag();
        if (base != null) entity.putInt(BASE.NBT, base.getWoolData());
        ListTag list = new ListTag();
        for (Pattern p : patterns) {
            CompoundTag out = new CompoundTag();
            out.putInt(COLOR.NBT, p.getColor().getWoolData());
            out.putString(PATTERN.NBT, p.getPattern().getIdentifier());
            list.add(out);
        }
        entity.put(PATTERNS.NBT, list);
        tag.put("BlockEntityTag", entity);
    }

    @Override
    public DyeColor getBaseColor() { return base; }

    @Override
    public void setBaseColor(DyeColor color) { base = color; }

    @Override
    public List<Pattern> getPatterns() { return new ArrayList<>(patterns); }

    @Override
    public void setPatterns(List<Pattern> patterns) { this.patterns = new ArrayList<>(patterns); }

    @Override
    public void addPattern(Pattern pattern) { patterns.add(pattern); }

    @Override
    public Pattern getPattern(int i) { return patterns.get(i); }

    @Override
    public Pattern removePattern(int i) { return patterns.remove(i); }

    @Override
    public void setPattern(int i, Pattern pattern) { patterns.set(i, pattern); }

    @Override
    public int numberOfPatterns() { return patterns.size(); }

    @Override
    ImmutableMap.Builder<String, Object> serialize(ImmutableMap.Builder<String, Object> builder) {
        super.serialize(builder);
        if (base != null) builder.put(BASE.BUKKIT, base.toString());
        if (!patterns.isEmpty()) builder.put(PATTERNS.BUKKIT, ImmutableList.copyOf(patterns));
        return builder;
    }

    @Override
    int applyHash() {
        int original = super.applyHash();
        int hash = original;
        if (base != null) hash = 31 * hash + base.hashCode();
        if (!patterns.isEmpty()) hash = 31 * hash + patterns.hashCode();
        return original != hash ? CraftMetaBanner.class.hashCode() ^ hash : hash;
    }

    @Override
    public boolean equalsCommon(CraftMetaItem meta) {
        return super.equalsCommon(meta) && (!(meta instanceof CraftMetaBanner that) || base == that.base && patterns.equals(that.patterns));
    }

    private boolean isBannerEmpty() { return patterns.isEmpty() && base == null; }

    @Override
    boolean notUncommon(CraftMetaItem meta) { return super.notUncommon(meta) && (meta instanceof CraftMetaBanner || isBannerEmpty()); }

    @Override
    boolean isEmpty() { return super.isEmpty() && isBannerEmpty(); }

    @Override
    boolean applicableTo(Material type) { return MetaKind.of(type) == MetaKind.BANNER; }

    @Override
    public CraftMetaBanner clone() {
        CraftMetaBanner c = (CraftMetaBanner) super.clone();
        c.patterns = new ArrayList<>(patterns);
        return c;
    }
}
