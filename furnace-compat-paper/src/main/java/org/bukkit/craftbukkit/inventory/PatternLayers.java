// 현수막 메타와 방패 메타가 함께 쓰는 무늬 겹(minecraft:banner_patterns) 읽기·쓰기. Paper 에서 두 클래스는 상속 관계가 아니다.
package org.bukkit.craftbukkit.inventory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.bukkit.block.banner.Pattern;
import org.domi.furnace.api.nbt.NbtList;
import org.domi.furnace.api.nbt.Snbt;
import org.domi.furnace.compat.paper.BannerLayers;

final class PatternLayers {

    private static final String PATTERNS = "minecraft:banner_patterns";

    private PatternLayers() {}

    /**
     * Paper 의 메타는 아이템에서 읽을 때 앞의 20겹 가운데 알아볼 수 있는 것만 들고, 적용할 때 그것만 쓴다 — 인라인 무늬·모르는 무늬는 메타를
     * 거치면 사라지고, 읽을 수 있는 겹이 하나도 없으면 컴포넌트를 쓰지 않는다. 같은 결과가 되도록 만들 때 한 번 맞춰 둔다.
     */
    static void normalize(CraftMetaItem meta) {
        String raw = meta.work.components().get(PATTERNS);
        if (raw == null) return;
        List<Pattern> valid = Snbt.parse(raw) instanceof NbtList l ? BannerLayers.read(l, BannerLayers.ITEM_LIMIT) : List.of();
        store(meta, valid);
    }

    static void store(CraftMetaItem meta, List<Pattern> patterns) {
        if (patterns.isEmpty()) {
            meta.clearComponent(PATTERNS);
            return;
        }
        String snbt = Snbt.write(BannerLayers.write(patterns));
        if (!snbt.equals(meta.work.components().get(PATTERNS))) meta.setComponent(PATTERNS, snbt);
    }

    /** 메타가 든 겹 전부 — 20 겹 제한은 아이템에서 읽을 때({@link #normalize})만 걸린다(Paper 는 메타에 넣은 것을 제한 없이 들고 적용한다). */
    static List<Pattern> load(CraftMetaItem meta) {
        String raw = meta.work.components().get(PATTERNS);
        if (raw == null || !(Snbt.parse(raw) instanceof NbtList l)) return new ArrayList<>();
        return BannerLayers.read(l, Integer.MAX_VALUE);
    }

    static void add(CraftMetaItem meta, Pattern pattern) {
        List<Pattern> l = load(meta);
        l.add(pattern);
        store(meta, l);
    }

    static Pattern remove(CraftMetaItem meta, int i) {
        List<Pattern> l = load(meta);
        Pattern removed = l.remove(i);
        store(meta, l);
        return removed;
    }

    static void set(CraftMetaItem meta, int i, Pattern pattern) {
        List<Pattern> l = load(meta);
        l.set(i, pattern);
        store(meta, l);
    }

    static void serialize(CraftMetaItem meta, Map<String, Object> out) {
        List<Pattern> patterns = load(meta);
        if (!patterns.isEmpty()) out.put("patterns", List.copyOf(patterns));
    }

    static void deserialize(CraftMetaItem meta, Map<String, Object> map) {
        Object raw = map.get("patterns");
        if (raw == null) return;
        if (!(raw instanceof Iterable<?> list)) throw new IllegalArgumentException("patterns(" + raw + ") is not a valid " + Iterable.class);
        for (Object o : list) {
            if (!(o instanceof Pattern p)) throw new IllegalArgumentException("Object (" + (o == null ? "null" : o.getClass()) + ") in pattern list is not valid");
            add(meta, p);
        }
    }
}
