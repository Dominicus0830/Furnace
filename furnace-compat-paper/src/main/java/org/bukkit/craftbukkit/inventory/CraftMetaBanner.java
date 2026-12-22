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
import org.domi.furnace.api.nbt.NbtList;
import org.domi.furnace.api.nbt.Snbt;
import org.domi.furnace.compat.paper.BannerLayers;
import org.domi.furnace.compat.paper.ItemPdc;
import org.domi.furnace.compat.paper.MetaKind;

@DelegateDeserialization(SerializableMeta.class)
public class CraftMetaBanner extends CraftMetaItem implements BannerMeta {

    private static final String PATTERNS = "minecraft:banner_patterns";

    CraftMetaBanner(ItemStack work, EnumSet<ItemFlag> flags, ItemPdc pdc) {
        this(work, flags, pdc, true);
    }

    /** normalize=false 는 복제 — 이미 메타가 든 겹(20 겹이 넘어도)을 그대로 옮긴다. */
    CraftMetaBanner(ItemStack work, EnumSet<ItemFlag> flags, ItemPdc pdc, boolean normalize) {
        super(work, flags, pdc);
        if (normalize) normalizePatterns(this);
    }

    @Override
    MetaKind kind() { return MetaKind.BANNER; }

    @Override
    public List<Pattern> getPatterns() { return loadPatterns(this); }

    @Override
    public void setPatterns(List<Pattern> patterns) { storePatterns(this, new ArrayList<>(patterns)); }

    @Override
    public void addPattern(Pattern pattern) { addPattern(this, pattern); }

    @Override
    public Pattern getPattern(int i) { return loadPatterns(this).get(i); }

    @Override
    public Pattern removePattern(int i) { return removePattern(this, i); }

    @Override
    public void setPattern(int i, Pattern pattern) { setPattern(this, i, pattern); }

    @Override
    public int numberOfPatterns() { return loadPatterns(this).size(); }

    @Override
    public CraftMetaBanner clone() {
        CraftMetaBanner c = new CraftMetaBanner(work, EnumSet.copyOf(flags), pdc.copy(), false);
        c.emptyLore = emptyLore;
        return c;
    }

    @Override
    void serializeKind(Map<String, Object> out) { serializePatterns(this, out); }

    @Override
    void deserializeKind(Map<String, Object> map) { deserializePatterns(this, map); }

    // 아래는 방패 메타(CraftMetaShield)와 함께 쓴다 — Paper 에서 두 클래스는 상속 관계가 아니다.

    /**
     * Paper 의 메타는 아이템에서 읽을 때 앞의 20겹 가운데 알아볼 수 있는 것만 들고, 적용할 때 그것만 쓴다 — 인라인 무늬·모르는 무늬는 메타를
     * 거치면 사라지고, 읽을 수 있는 겹이 하나도 없으면 컴포넌트를 쓰지 않는다. 같은 결과가 되도록 만들 때 한 번 맞춰 둔다.
     */
    static void normalizePatterns(CraftMetaItem meta) {
        String raw = meta.work.components().get(PATTERNS);
        if (raw == null) return;
        List<Pattern> valid = Snbt.parse(raw) instanceof NbtList l ? BannerLayers.read(l, BannerLayers.ITEM_LIMIT) : List.of();
        storePatterns(meta, valid);
    }

    static void storePatterns(CraftMetaItem meta, List<Pattern> patterns) {
        if (patterns.isEmpty()) {
            meta.clearComponent(PATTERNS);
            return;
        }
        String snbt = Snbt.write(BannerLayers.write(patterns));
        if (!snbt.equals(meta.work.components().get(PATTERNS))) meta.setComponent(PATTERNS, snbt);
    }

    /** 메타가 든 겹 전부 — 20 겹 제한은 아이템에서 읽을 때({@link #normalizePatterns})만 걸린다(Paper 는 메타에 넣은 것을 제한 없이 들고 적용한다). */
    static List<Pattern> loadPatterns(CraftMetaItem meta) {
        String raw = meta.work.components().get(PATTERNS);
        if (raw == null || !(Snbt.parse(raw) instanceof NbtList l)) return new ArrayList<>();
        return BannerLayers.read(l, Integer.MAX_VALUE);
    }

    static void addPattern(CraftMetaItem meta, Pattern pattern) {
        List<Pattern> l = loadPatterns(meta);
        l.add(pattern);
        storePatterns(meta, l);
    }

    static Pattern removePattern(CraftMetaItem meta, int i) {
        List<Pattern> l = loadPatterns(meta);
        Pattern removed = l.remove(i);
        storePatterns(meta, l);
        return removed;
    }

    static void setPattern(CraftMetaItem meta, int i, Pattern pattern) {
        List<Pattern> l = loadPatterns(meta);
        l.set(i, pattern);
        storePatterns(meta, l);
    }

    static void serializePatterns(CraftMetaItem meta, Map<String, Object> out) {
        List<Pattern> patterns = loadPatterns(meta);
        if (!patterns.isEmpty()) out.put("patterns", List.copyOf(patterns));
    }

    static void deserializePatterns(CraftMetaItem meta, Map<String, Object> map) {
        Object raw = map.get("patterns");
        if (raw == null) return;
        if (!(raw instanceof Iterable<?> list)) throw new IllegalArgumentException("patterns(" + raw + ") is not a valid " + Iterable.class);
        for (Object o : list) {
            if (!(o instanceof Pattern p)) throw new IllegalArgumentException("Object (" + (o == null ? "null" : o.getClass()) + ") in pattern list is not valid");
            addPattern(meta, p);
        }
    }
}
