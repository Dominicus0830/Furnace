// Paper 1.21.1 CraftMetaShield — 무늬는 minecraft:banner_patterns, 바탕 색은 minecraft:base_color. BlockStateMeta 로는 현수막 상태로 보인다.
package org.bukkit.craftbukkit.inventory;

import com.google.common.base.Preconditions;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.block.Banner;
import org.bukkit.block.BlockState;
import org.bukkit.block.banner.Pattern;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.ShieldMeta;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.nbt.NbtList;
import org.domi.furnace.api.nbt.Snbt;
import org.domi.furnace.compat.paper.BannerLayers;
import org.domi.furnace.compat.paper.ItemPdc;
import org.domi.furnace.compat.paper.MetaKind;

@DelegateDeserialization(SerializableMeta.class)
public class CraftMetaShield extends CraftMetaItem implements ShieldMeta, BlockStateMeta {

    static final String PATTERNS = "minecraft:banner_patterns";
    static final String BASE_COLOR = "minecraft:base_color";

    CraftMetaShield(ItemStack work, EnumSet<ItemFlag> flags, ItemPdc pdc) { super(work, flags, pdc); }

    @Override
    MetaKind kind() { return MetaKind.SHIELD; }

    @Override
    public DyeColor getBaseColor() {
        String raw = work.components().get(BASE_COLOR);
        return raw != null && Snbt.parse(raw) instanceof String name ? BannerLayers.dye(name) : null;
    }

    @Override
    public void setBaseColor(DyeColor color) {
        if (color == null) clearComponent(BASE_COLOR);
        else setComponent(BASE_COLOR, Snbt.write(color.name().toLowerCase(Locale.ROOT)));
    }

    @Override
    public List<Pattern> getPatterns() {
        String raw = work.components().get(PATTERNS);
        if (raw == null || !(Snbt.parse(raw) instanceof NbtList l)) return new ArrayList<>();
        return BannerLayers.read(l, Integer.MAX_VALUE);
    }

    @Override
    public void setPatterns(List<Pattern> patterns) {
        if (patterns.isEmpty()) clearComponent(PATTERNS);
        else setComponent(PATTERNS, Snbt.write(BannerLayers.write(new ArrayList<>(patterns))));
    }

    @Override
    public void addPattern(Pattern pattern) {
        List<Pattern> l = getPatterns();
        l.add(pattern);
        setPatterns(l);
    }

    @Override
    public Pattern getPattern(int i) { return getPatterns().get(i); }

    @Override
    public Pattern removePattern(int i) {
        List<Pattern> l = getPatterns();
        Pattern removed = l.remove(i);
        setPatterns(l);
        return removed;
    }

    @Override
    public void setPattern(int i, Pattern pattern) {
        List<Pattern> l = getPatterns();
        l.set(i, pattern);
        setPatterns(l);
    }

    @Override
    public int numberOfPatterns() { return getPatterns().size(); }

    @Override
    public boolean hasBlockState() { return getBaseColor() != null || numberOfPatterns() > 0; }

    @Override
    public void clearBlockState() {
        clearComponent(BASE_COLOR);
        clearComponent(PATTERNS);
    }

    @Override
    public BlockState getBlockState() {
        DyeColor color = getBaseColor();
        Material material = Material.getMaterial((color == null ? DyeColor.WHITE : color).name() + "_BANNER");
        Banner banner = (Banner) org.bukkit.craftbukkit.block.data.CraftBlockData.newData(material, null).createBlockState();
        banner.setPatterns(getPatterns());
        return banner;
    }

    @Override
    public void setBlockState(BlockState blockState) {
        Preconditions.checkArgument(blockState != null, "blockState must not be null");
        Preconditions.checkArgument(blockState instanceof Banner, "Invalid blockState");
        Banner banner = (Banner) blockState;
        setBaseColor(banner.getBaseColor());
        setPatterns(banner.getPatterns());
    }

    @Override
    public CraftMetaShield clone() { return (CraftMetaShield) super.clone(); }

    @Override
    void serializeKind(Map<String, Object> out) {
        DyeColor color = getBaseColor();
        if (color != null) out.put("base-color", color.name());
        List<Pattern> patterns = getPatterns();
        if (!patterns.isEmpty()) out.put("patterns", List.copyOf(patterns));
    }

    @Override
    void deserializeKind(Map<String, Object> map) {
        if (map.get("base-color") instanceof String name) setBaseColor(DyeColor.valueOf(name));
        Object raw = map.get("patterns");
        if (raw == null) return;
        if (!(raw instanceof Iterable<?> list)) throw new IllegalArgumentException("patterns(" + raw + ") is not a valid " + Iterable.class);
        for (Object o : list) {
            Preconditions.checkArgument(o instanceof Pattern, "Object (%s) in pattern list is not valid", o == null ? null : o.getClass());
            addPattern((Pattern) o);
        }
    }
}
