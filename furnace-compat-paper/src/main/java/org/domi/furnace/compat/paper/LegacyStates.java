package org.domi.furnace.compat.paper;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import org.bukkit.Material;
import org.bukkit.craftbukkit.block.data.CraftBlockData;
import org.bukkit.material.MaterialData;

/**
 * 옛 종류·데이터 값 ↔ NMS 블록 상태·아이템(Paper 1.21.1 CraftLegacy 의 materialToData·materialToItem·dataToMaterial). 표는 Paper 1.21.1
 * 서버의 CraftLegacy 에 모든 옛 상수 × 데이터 0~255 와 모든 블록 상태를 물어 뽑았다. 줄은 "키 \t 값 번호 \t 결과", '*' 는 그 키의 기본값이다.
 */
public final class LegacyStates {
    private LegacyStates() {}

    private static volatile Map<String, String> states, items, legacy;

    public static BlockState blockState(Material material, byte data) {
        Map<String, String> t = states;
        if (t == null) states = t = read("from-legacy-state.tsv", false);
        String found = find(t, material.name(), Integer.toString(data & 255));
        return state(found == null ? "minecraft:air" : found);
    }

    public static Item item(Material material, byte data) {
        Map<String, String> t = items;
        if (t == null) items = t = read("from-legacy-item.tsv", false);
        String found = find(t, material.name(), Integer.toString(data & 255));
        return BuiltInRegistries.ITEM.getValue(ResourceLocation.parse(found == null ? "minecraft:air" : found));
    }

    public static MaterialData legacy(BlockState state) {
        Map<String, String> t = legacy;
        if (t == null) legacy = t = read("to-legacy-state.tsv", true);
        String full = CraftBlockData.fromData(state).getAsString();
        int i = full.indexOf('[');
        String found = find(t, i < 0 ? full : full.substring(0, i), i < 0 ? "" : LegacyBlockData.normalize(full.substring(i)));
        if (found == null) return new MaterialData(Material.LEGACY_AIR);
        int tab = found.indexOf('\t');
        return new MaterialData(Material.valueOf(found.substring(0, tab)), (byte) Integer.parseInt(found.substring(tab + 1)));
    }

    private static String find(Map<String, String> table, String key, String sub) {
        String v = table.get(key + "\t" + sub);
        return v != null ? v : table.get(key + "\t*");
    }

    private static BlockState state(String text) {
        return CraftBlockData.newData((Material) null, text).getState();
    }

    /** properties: 둘째 칸이 속성 문자열("[a=1,b=2]")인 표. */
    private static Map<String, String> read(String name, boolean properties) {
        Map<String, String> out = new HashMap<>();
        try (var in = LegacyStates.class.getResourceAsStream("/furnace-compat-legacy/" + name);
             var r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            for (String line; (line = r.readLine()) != null; ) {
                String[] f = line.split("\t", 3);
                String sub = properties && !f[1].equals("*") ? LegacyBlockData.normalize(f[1]) : f[1];
                out.put(f[0] + "\t" + sub, f[2]);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out;
    }
}
