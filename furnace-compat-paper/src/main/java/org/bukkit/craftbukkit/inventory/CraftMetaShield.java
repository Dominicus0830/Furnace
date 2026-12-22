// Bukkit ShieldMeta — 바탕 색은 minecraft:base_color, 무늬 겹은 현수막 아이템과 같은 minecraft:banner_patterns 컴포넌트에서 읽고 쓴다.
package org.bukkit.craftbukkit.inventory;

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
import org.domi.furnace.api.nbt.Snbt;
import org.domi.furnace.compat.paper.BannerLayers;
import org.domi.furnace.compat.paper.ItemPdc;
import org.domi.furnace.compat.paper.MetaKind;

/** Paper CraftMetaShield: 방패 메타. 블록 상태로는 바탕 색 현수막(놓이지 않은 것)으로 보인다. */
@DelegateDeserialization(SerializableMeta.class)
public class CraftMetaShield extends CraftMetaItem implements ShieldMeta, BlockStateMeta {

    private static final String BASE_COLOR = "minecraft:base_color";

    CraftMetaShield(ItemStack work, EnumSet<ItemFlag> flags, ItemPdc pdc) { this(work, flags, pdc, true); }

    private CraftMetaShield(ItemStack work, EnumSet<ItemFlag> flags, ItemPdc pdc, boolean normalize) {
        super(work, flags, pdc);
        if (normalize) CraftMetaBanner.normalizePatterns(this);
    }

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
    public List<Pattern> getPatterns() { return CraftMetaBanner.loadPatterns(this); }

    @Override
    public void setPatterns(List<Pattern> patterns) { CraftMetaBanner.storePatterns(this, new ArrayList<>(patterns)); }

    @Override
    public void addPattern(Pattern pattern) { CraftMetaBanner.addPattern(this, pattern); }

    @Override
    public Pattern getPattern(int i) { return CraftMetaBanner.loadPatterns(this).get(i); }

    @Override
    public Pattern removePattern(int i) { return CraftMetaBanner.removePattern(this, i); }

    @Override
    public void setPattern(int i, Pattern pattern) { CraftMetaBanner.setPattern(this, i, pattern); }

    @Override
    public int numberOfPatterns() { return CraftMetaBanner.loadPatterns(this).size(); }

    @Override
    public boolean hasBlockState() { return getBaseColor() != null || numberOfPatterns() > 0; }

    @Override
    public BlockState getBlockState() {
        DyeColor base = getBaseColor();
        Material banner = Material.valueOf((base == null ? DyeColor.WHITE : base).name() + "_BANNER");
        Banner state = (Banner) banner.createBlockData().createBlockState();
        state.setPatterns(getPatterns());
        return state;
    }

    @Override
    public void setBlockState(BlockState blockState) {
        if (blockState == null) throw new IllegalArgumentException("blockState must not be null");
        if (!(blockState instanceof Banner banner)) throw new IllegalArgumentException("Invalid blockState");
        setBaseColor(banner.getBaseColor());
        setPatterns(banner.getPatterns());
    }

    @Override
    public void clearBlockState() {
        setBaseColor(null);
        setPatterns(List.of());
    }

    @Override
    public CraftMetaShield clone() {
        CraftMetaShield c = new CraftMetaShield(work, EnumSet.copyOf(flags), pdc.copy(), false);
        c.emptyLore = emptyLore;
        return c;
    }

    @Override
    void serializeKind(Map<String, Object> out) {
        DyeColor base = getBaseColor();
        if (base != null) out.put("base-color", base.toString());
        CraftMetaBanner.serializePatterns(this, out);
    }

    @Override
    void deserializeKind(Map<String, Object> map) {
        Object base = map.get("base-color");
        if (base != null) {
            if (!(base instanceof String name)) throw new IllegalArgumentException("base-color(" + base + ") is not a valid " + String.class);
            setBaseColor(DyeColor.valueOf(name));
        }
        CraftMetaBanner.deserializePatterns(this, map);
    }
}
