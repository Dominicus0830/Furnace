package org.domi.furnace.compat.paper;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.material.MaterialData;

/**
 * 현대 Material ↔ 옛(LEGACY_*) Material·데이터 값 대응(Paper 1.21.1 CraftLegacy). 두 표는 Paper 1.21.1 서버의 CraftLegacy 에 모든 상수와
 * 데이터 값 0~255 를 물어 뽑았다: to-legacy.tsv(현대 → 옛 종류·데이터), from-legacy.tsv(옛 종류·데이터 → 현대, 공기가 되는 줄은 뺐다). 다시 뽑기: tools/compat/legacy-tables.
 */
public final class LegacyMaterials {
    private LegacyMaterials() {}

    private record Modern(Material blockFirst, Material itemFirst) {}

    private record Tables(Map<Material, MaterialData> toLegacy, Map<MaterialData, Modern> fromLegacy) {}

    private static volatile Tables tables;

    private static Tables tables() {
        Tables t = tables;
        if (t != null) return t;
        synchronized (LegacyMaterials.class) {
            if (tables != null) return tables;
            Map<Material, MaterialData> to = new EnumMap<>(Material.class);
            read("to-legacy.tsv", c -> to.put(Material.valueOf(c[0]), new MaterialData(Material.valueOf(c[1]), Byte.parseByte(c[2]))));
            Map<MaterialData, Modern> from = new HashMap<>();
            read("from-legacy.tsv", c -> from.put(new MaterialData(Material.valueOf(c[0]), (byte) Integer.parseInt(c[1])),
                    new Modern(Material.valueOf(c[2]), Material.valueOf(c[3]))));
            return tables = new Tables(to, from);
        }
    }

    private static void read(String name, java.util.function.Consumer<String[]> row) {
        try (var in = LegacyMaterials.class.getResourceAsStream("/furnace-compat-legacy/" + name);
             var r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            r.readLine();
            String line;
            while ((line = r.readLine()) != null) row.accept(line.split("\t"));
        } catch (IOException e) {
            throw new IllegalStateException("cannot read " + name, e);
        }
    }

    /** Paper CraftLegacy#toLegacy: 현대 상수의 옛 상수(이미 옛 상수면 그대로, 대응이 없으면 LEGACY_AIR). */
    public static Material toLegacy(Material material) {
        return material == null || material.isLegacy() ? material : toLegacyData(material).getItemType();
    }

    /** Paper CraftLegacy#toLegacyData(Material): 현대 상수의 옛 종류와 데이터 값(새 객체). */
    public static MaterialData toLegacyData(Material material) {
        com.google.common.base.Preconditions.checkArgument(!material.isLegacy(), "toLegacy on legacy Material");
        MaterialData found = tables().toLegacy().get(material);
        return found == null ? new MaterialData(Material.LEGACY_AIR) : found.clone();
    }

    /** 옛 상수(데이터 0)의 현대 상수. 현대 상수면 그대로. */
    public static Material fromLegacy(Material material) {
        return material == null || !material.isLegacy() ? material : fromLegacy(new MaterialData(material), false);
    }

    /** Paper CraftLegacy.fromLegacy(옛 상수 + 데이터 값, itemPriority). 대응이 없으면 공기, 현대 상수면 그대로. */
    public static Material fromLegacy(Material material, int data, boolean itemPriority) {
        return material == null || !material.isLegacy() ? material : fromLegacy(new MaterialData(material, (byte) data), itemPriority);
    }

    /** Paper CraftLegacy#fromLegacyData(Material, short): 옛 종류·데이터 값의 아이템(없거나 아이템이 아니면 공기). */
    public static Material fromLegacyItem(Material material, short data) {
        MaterialData key = new MaterialData(material, (byte) data);
        Material found = fromLegacy(key, true);
        // 블록만 대응하는 옛 상수(벽 표지판, 밀밭 등)는 그 블록의 아이템(표지판, 밀 씨앗)이 된다
        if (material.isBlock() && found.isBlock() && found == fromLegacy(key, false)) {
            var block = org.bukkit.craftbukkit.util.CraftMagicNumbers.getBlock(found);
            found = org.bukkit.craftbukkit.util.CraftMagicNumbers.getMaterial(block.asItem());
        }
        return found != null && found.isItem() ? found : Material.AIR;
    }

    /** 옛 종류·데이터 값의 현대 상수(대응이 없으면 공기). 아이템과 블록이 다른 종류(화분, 침대 등)는 itemPriority 가 아이템 쪽을 먼저 고른다. */
    public static Material fromLegacy(MaterialData data, boolean itemPriority) {
        Material material = data.getItemType();
        if (material == null || !material.isLegacy()) return material;
        Modern found = tables().fromLegacy().get(data.getClass() == MaterialData.class ? data : new MaterialData(material, data.getData()));
        if (found == null) return Material.AIR;
        return itemPriority ? found.itemFirst() : found.blockFirst();
    }
}
