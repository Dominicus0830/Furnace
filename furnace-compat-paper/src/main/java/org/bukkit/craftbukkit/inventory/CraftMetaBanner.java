// Bukkit BannerMeta — 무늬 겹은 minecraft:banner_patterns 컴포넌트에서 읽고 쓴다(바탕 색은 아이템 종류가 정한다).
package org.bukkit.craftbukkit.inventory;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import org.bukkit.block.banner.Pattern;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.BannerMeta;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.compat.paper.ItemPdc;
import org.domi.furnace.compat.paper.MetaKind;

@DelegateDeserialization(SerializableMeta.class)
public class CraftMetaBanner extends CraftMetaItem implements BannerMeta {

    CraftMetaBanner(ItemStack work, EnumSet<ItemFlag> flags, ItemPdc pdc) {
        this(work, flags, pdc, true);
    }

    /** normalize=false 는 복제 — 이미 메타가 든 겹(20 겹이 넘어도)을 그대로 옮긴다. */
    CraftMetaBanner(ItemStack work, EnumSet<ItemFlag> flags, ItemPdc pdc, boolean normalize) {
        super(work, flags, pdc);
        if (normalize) PatternLayers.normalize(this);
    }

    @Override
    MetaKind kind() { return MetaKind.BANNER; }

    @Override
    public List<Pattern> getPatterns() { return PatternLayers.load(this); }

    @Override
    public void setPatterns(List<Pattern> patterns) { PatternLayers.store(this, new ArrayList<>(patterns)); }

    @Override
    public void addPattern(Pattern pattern) { PatternLayers.add(this, pattern); }

    @Override
    public Pattern getPattern(int i) { return PatternLayers.load(this).get(i); }

    @Override
    public Pattern removePattern(int i) { return PatternLayers.remove(this, i); }

    @Override
    public void setPattern(int i, Pattern pattern) { PatternLayers.set(this, i, pattern); }

    @Override
    public int numberOfPatterns() { return PatternLayers.load(this).size(); }

    @Override
    public CraftMetaBanner clone() {
        CraftMetaBanner c = new CraftMetaBanner(work, EnumSet.copyOf(flags), pdc.copy(), false);
        c.emptyLore = emptyLore;
        return c;
    }

    @Override
    void serializeKind(Map<String, Object> out) { PatternLayers.serialize(this, out); }

    @Override
    void deserializeKind(Map<String, Object> map) { PatternLayers.deserialize(this, map); }
}
