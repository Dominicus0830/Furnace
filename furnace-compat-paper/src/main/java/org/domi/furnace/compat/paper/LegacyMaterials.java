package org.domi.furnace.compat.paper;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;

/**
 * 현대 Material ↔ 옛(LEGACY_*) Material 대응. 표는 Paper 1.21.1 을 띄워 뽑은 것이다: 현대→옛은 {@code UnsafeValues.toLegacy}(1,480줄),
 * 옛→현대는 {@code CraftLegacy.fromLegacy(MaterialData, itemPriority)} 를 데이터 값 0..255 마다 부른 것(legacy-items.tsv, 범위로 묶음; 표에 없으면 공기).
 */
public final class LegacyMaterials {
    private LegacyMaterials() {}

    private static volatile Map<Material, Material> toLegacy;

    private static void load() {
        if (toLegacy != null) return;
        synchronized (LegacyMaterials.class) {
            if (toLegacy != null) return;
            Map<Material, Material> to = new EnumMap<>(Material.class);
            try (var in = LegacyMaterials.class.getResourceAsStream("/furnace-compat-legacy/to-legacy.tsv");
                 var r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                r.readLine();
                String line;
                while ((line = r.readLine()) != null) {
                    String[] c = line.split("\t");
                    if (c.length < 2) continue;
                    Material modern = Material.getMaterial(c[0]), legacy = Material.getMaterial(c[1]);
                    if (modern == null || legacy == null) continue;
                    to.put(modern, legacy);
                }
            } catch (java.io.IOException e) {
                throw new IllegalStateException("cannot read to-legacy.tsv", e);
            }
            toLegacy = to;
        }
    }

    /** Paper UnsafeValues#toLegacy: 현대 상수의 옛 상수(이미 옛 상수면 그대로, 표에 없으면 null). */
    public static Material toLegacy(Material material) {
        if (material == null) return null;
        if (material.isLegacy()) return material;
        load();
        return toLegacy.get(material);
    }

    /** Paper CraftLegacy.fromLegacy(Material): 현대 상수면 그대로, 옛 상수면 데이터 0 의 블록 우선 대응. */
    public static Material fromLegacy(Material material) {
        if (material == null || !material.isLegacy()) return material;
        return fromLegacy(material, 0, false);
    }

    /** Paper CraftLegacy.fromLegacy(옛 상수 + 데이터 값, itemPriority). 대응이 없으면 공기, 현대 상수면 그대로. */
    public static Material fromLegacy(Material material, int data, boolean itemPriority) {
        if (material == null || !material.isLegacy()) return material;
        Range[] ranges = (itemPriority ? Items.ITEM : Items.BLOCK).get(material);
        int d = data & 0xFF;
        if (ranges != null) {
            for (Range r : ranges) if (d >= r.lo && d <= r.hi) return r.to;
        }
        return Material.AIR;
    }

    private record Range(int lo, int hi, Material to) {}

    /** 옛→현대 표(처음 쓸 때 읽는다). */
    private static final class Items {
        static final Map<Material, Range[]> ITEM, BLOCK;

        static {
            Map<Material, List<Range>> item = new EnumMap<>(Material.class), block = new EnumMap<>(Material.class);
            try (var in = LegacyMaterials.class.getResourceAsStream("/furnace-compat-legacy/legacy-items.tsv");
                 var r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    String[] c = line.split("\t");
                    if (c.length < 5) continue;
                    Material legacy = Material.getMaterial(c[0]), modern = Material.getMaterial(c[4]);
                    if (legacy == null || modern == null) continue;
                    Range range = new Range(Integer.parseInt(c[1]), Integer.parseInt(c[2]), modern);
                    if (!c[3].equals("b")) item.computeIfAbsent(legacy, x -> new ArrayList<>()).add(range);
                    if (!c[3].equals("i")) block.computeIfAbsent(legacy, x -> new ArrayList<>()).add(range);
                }
            } catch (java.io.IOException e) {
                throw new IllegalStateException("cannot read legacy-items.tsv", e);
            }
            ITEM = freeze(item);
            BLOCK = freeze(block);
        }

        private static Map<Material, Range[]> freeze(Map<Material, List<Range>> m) {
            Map<Material, Range[]> out = new EnumMap<>(Material.class);
            m.forEach((key, list) -> out.put(key, list.toArray(new Range[0])));
            return out;
        }
    }
}
