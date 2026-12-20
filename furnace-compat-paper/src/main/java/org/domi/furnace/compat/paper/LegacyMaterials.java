package org.domi.furnace.compat.paper;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Map;
import org.bukkit.Material;

/**
 * 현대 Material ↔ 옛(LEGACY_*) Material 대응. 현대→옛 표는 러너가 Paper 1.21.1 의 {@code UnsafeValues.toLegacy} 로 뽑은 것(1,480줄, 예외 없음)이다.
 * 옛→현대는 데이터 0 만의 근사다: 같은 이름의 현대 상수가 있으면 그것, 아니면 표에서 그 옛 상수로 가는 첫 현대 상수(Paper 의 CraftLegacy.fromLegacy 는
 * 데이터 값까지 보지만 여기는 이름·표만 본다).
 */
public final class LegacyMaterials {
    private LegacyMaterials() {}

    private static volatile Map<Material, Material> toLegacy;
    private static volatile Map<Material, Material> fromLegacy;

    private static void load() {
        if (toLegacy != null) return;
        synchronized (LegacyMaterials.class) {
            if (toLegacy != null) return;
            Map<Material, Material> to = new EnumMap<>(Material.class), from = new EnumMap<>(Material.class);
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
                    Material cur = from.get(legacy);
                    if (cur == null || (modern.name().equals(c[1].substring("LEGACY_".length())) && !cur.name().equals(c[1].substring("LEGACY_".length())))) from.put(legacy, modern);
                }
            } catch (java.io.IOException e) {
                throw new IllegalStateException("cannot read to-legacy.tsv", e);
            }
            fromLegacy = from;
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

    /** 옛 상수의 현대 상수(근사, 위 설명). 현대 상수면 그대로. */
    public static Material fromLegacy(Material material) {
        if (material == null) return null;
        if (!material.isLegacy()) return material;
        load();
        return fromLegacy.get(material);
    }
}
