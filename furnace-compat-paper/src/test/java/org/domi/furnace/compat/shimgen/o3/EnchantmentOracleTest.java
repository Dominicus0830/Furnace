package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 12-05 마법 부여 정의 정답기. 정답은 바닐라 서버 jar 의 내장 데이터 팩(data/minecraft/enchantment/*.json 과 아이템·마법 부여 태그)이다 —
 * 바닐라 서버는 늘 이 팩을 쓴다. shim 쪽은 같은 data/ 를 바닐라 뿌리로 데이터 팩을 시작한 Furnace 서버에서, 손 Enchantment 접근자를 거친
 * Paper 몸통(최대 레벨·비용·붙는 아이템·앞 아이템·함께 못 붙는 것)과 Bukkit Enchantment 값을 읽어 줄마다 견준다. CI 로그에는 숫자만.
 */
@Tag("full-shells")
class EnchantmentOracleTest {

    /** 붙는/앞 아이템을 볼 표본(무기·도구·갑옷·기타, 아무것에도 안 붙는 것 포함). */
    static final List<String> ITEMS = List.of("minecraft:diamond_sword", "minecraft:diamond_axe", "minecraft:diamond_pickaxe", "minecraft:bow",
            "minecraft:crossbow", "minecraft:trident", "minecraft:mace", "minecraft:fishing_rod", "minecraft:diamond_helmet", "minecraft:diamond_chestplate",
            "minecraft:diamond_leggings", "minecraft:diamond_boots", "minecraft:turtle_helmet", "minecraft:elytra", "minecraft:shears",
            "minecraft:flint_and_steel", "minecraft:carrot_on_a_stick", "minecraft:shield", "minecraft:carved_pumpkin", "minecraft:compass",
            "minecraft:brush", "minecraft:book", "minecraft:stick");

    @Test
    void enchantmentDefinitionsMatchTheVanillaBuiltInPack() throws Exception {
        Path jar = null;
        for (String line : Files.readAllLines(Path.of(System.getProperty("furnace.vdiff.classpath")), StandardCharsets.UTF_8)) {
            if (line.isBlank()) continue;
            try (ZipFile z = new ZipFile(line.trim())) {
                if (z.getEntry("data/minecraft/enchantment/sharpness.json") != null) {
                    jar = Path.of(line.trim());
                    break;
                }
            } catch (java.io.IOException notAZip) {
                // 폴더·다른 것
            }
        }
        assertTrue(jar != null, "no vanilla jar with the built-in data pack on the vanilla classpath");
        Path root = Files.createTempDirectory("o3-enchant-vanilla");
        Map<String, JsonObject> defs = new TreeMap<>();
        Map<String, JsonObject> itemTags = new TreeMap<>(), enchTags = new TreeMap<>();
        try (ZipFile z = new ZipFile(jar.toFile())) {
            var it = z.entries();
            while (it.hasMoreElements()) {
                ZipEntry e = it.nextElement();
                String n = e.getName();
                if (e.isDirectory() || !n.startsWith("data/")) continue;
                Path target = root.resolve(n).normalize();
                assertTrue(target.startsWith(root), n);
                Files.createDirectories(target.getParent());
                try (InputStream in = z.getInputStream(e)) {
                    Files.copy(in, target);
                }
                if (n.startsWith("data/minecraft/enchantment/")) defs.put(id(n, "data/minecraft/enchantment/"), json(target));
                else if (n.startsWith("data/minecraft/tags/item/")) itemTags.put(id(n, "data/minecraft/tags/item/"), json(target));
                else if (n.startsWith("data/minecraft/tags/enchantment/")) enchTags.put(id(n, "data/minecraft/tags/enchantment/"), json(target));
            }
        }
        List<String> ids = new ArrayList<>(defs.keySet());
        String[] wantNms = expected(defs, itemTags, enchTags, ids, false).split("\n");
        String[] wantBukkit = expected(defs, itemTags, enchTags, ids, true).split("\n");

        ClassLoader old = Thread.currentThread().getContextClassLoader();
        String nms, bukkit, effects;
        try (URLClassLoader shim = new URLClassLoader("shim", ShimLoaderUrls.urls().toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> sp = Class.forName(ShimEnchantmentProbe.class.getName(), true, shim);
            assertTrue(sp.getClassLoader() == shim, "shim probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            sp.getMethod("init", String.class).invoke(null, root.toString());
            try {
                nms = (String) sp.getMethod("nms", List.class, List.class).invoke(null, ids, ITEMS);
                bukkit = (String) sp.getMethod("bukkit", List.class, List.class).invoke(null, ids, ITEMS);
                effects = (String) sp.getMethod("effects", List.class).invoke(null, ids);
            } finally {
                sp.getMethod("close").invoke(null);
            }
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
        List<String> differ = new ArrayList<>();
        StringBuilder table = new StringBuilder("# enchantment oracle (names - build output only)\n\n");
        compare("nms", wantNms, canonical(nms).split("\n"), differ, table);
        compare("bukkit", wantBukkit, bukkit.split("\n"), differ, table);
        // 효과: 바닐라 JSON 과 shim 효과 지도를 같은 코덱으로 다시 쓴 JSON 을 값으로 견준다(키 순서·숫자 꼴 무관).
        String[] gotEffects = effects.split("\n");
        for (int i = 0; i < ids.size(); i++) {
            String id = ids.get(i), line = i < gotEffects.length ? gotEffects[i] : "-";
            JsonElement want = defs.get(id).has("effects") ? defs.get(id).get("effects") : new JsonObject();
            boolean same = line.startsWith(id + " {") && sameJson(want, JsonParser.parseString(line.substring(id.length() + 1)));
            if (!same) {
                differ.add("effects " + id);
                table.append("- effects\n  vanilla: ").append(id).append(' ').append(want).append("\n  shim:    ").append(line).append('\n');
            }
        }
        Path report = Path.of("build/reports/enchantment-oracle.md");
        Files.createDirectories(report.getParent());
        Files.writeString(report, table);
        System.out.printf("[enchantment oracle] enchantments=%d nms same=%d bukkit same=%d effects same=%d differ=%d%n", ids.size(),
                wantNms.length - differ.stream().filter(s -> s.startsWith("nms")).count(),
                wantBukkit.length - differ.stream().filter(s -> s.startsWith("bukkit")).count(),
                ids.size() - differ.stream().filter(s -> s.startsWith("effects")).count(), differ.size());
        assertTrue(ids.size() >= 42, "vanilla 1.21.1 has 42 enchantments: " + ids.size());
        assertEquals(List.of(), differ, "see build/reports/enchantment-oracle.md");
    }

    /** JSON 값 같음: 숫자는 값으로(1 과 1.0 같음), 객체는 키 순서 무관. */
    static boolean sameJson(JsonElement a, JsonElement b) {
        if (a.isJsonObject() && b.isJsonObject()) {
            var x = a.getAsJsonObject();
            var y = b.getAsJsonObject();
            if (!x.keySet().equals(y.keySet())) return false;
            for (String k : x.keySet()) if (!sameJson(x.get(k), y.get(k))) return false;
            return true;
        }
        if (a.isJsonArray() && b.isJsonArray()) {
            var x = a.getAsJsonArray();
            var y = b.getAsJsonArray();
            if (x.size() != y.size()) return false;
            for (int i = 0; i < x.size(); i++) if (!sameJson(x.get(i), y.get(i))) return false;
            return true;
        }
        if (a.isJsonPrimitive() && b.isJsonPrimitive() && a.getAsJsonPrimitive().isNumber() && b.getAsJsonPrimitive().isNumber()) {
            return a.getAsBigDecimal().compareTo(b.getAsBigDecimal()) == 0;
        }
        return a.equals(b);
    }

    private static void compare(String side, String[] want, String[] got, List<String> differ, StringBuilder table) {
        for (int i = 0; i < Math.max(want.length, got.length); i++) {
            String w = i < want.length ? want[i] : "-", g = i < got.length ? got[i] : "-";
            if (!w.equals(g)) {
                differ.add(side + " " + w.split(" ", 2)[0]);
                table.append("- ").append(side).append("\n  vanilla: ").append(w).append("\n  shim:    ").append(g).append('\n');
            }
        }
    }

    /** 바닐라 정의 JSON 에서 바로 셈한 줄(바닐라 Enchantment 레코드의 메서드 뜻 그대로). */
    static String expected(Map<String, JsonObject> defs, Map<String, JsonObject> itemTags, Map<String, JsonObject> enchTags, List<String> ids, boolean bukkit) {
        StringBuilder sb = new StringBuilder();
        for (String id : ids) {
            JsonObject d = defs.get(id);
            int max = d.get("max_level").getAsInt();
            StringBuilder min = new StringBuilder(), mx = new StringBuilder(), slots = new StringBuilder(), bits = new StringBuilder(), compat = new StringBuilder();
            for (int l = 1; l <= max; l++) {
                min.append(l > 1 ? "," : "").append(cost(d.getAsJsonObject("min_cost"), l));
                mx.append(l > 1 ? "," : "").append(cost(d.getAsJsonObject("max_cost"), l));
            }
            for (JsonElement s : d.getAsJsonArray("slots")) slots.append(slots.isEmpty() ? "" : ",").append(s.getAsString());
            Set<String> supported = members(d.get("supported_items"), itemTags);
            Set<String> primary = d.has("primary_items") ? members(d.get("primary_items"), itemTags) : null;
            for (String item : ITEMS) {
                boolean sup = supported.contains(item);
                bits.append(sup ? 1 : 0);
                if (!bukkit) bits.append(sup && (primary == null || primary.contains(item)) ? 1 : 0);
            }
            for (String other : ids) {
                boolean ok = !id.equals(other) && !exclusive(defs.get(id), enchTags).contains(other) && !exclusive(defs.get(other), enchTags).contains(id);
                compat.append(ok ? 1 : 0);
            }
            sb.append(id).append(" max=").append(max);
            if (bukkit) {
                sb.append(" start=1 weight=").append(d.get("weight").getAsInt()).append(" anvil=").append(d.get("anvil_cost").getAsInt())
                        .append(" min=[").append(min).append("] max=[").append(mx).append("] treasure=").append(tagged("minecraft:treasure", id, enchTags))
                        .append(" curse=").append(tagged("minecraft:curse", id, enchTags));
            } else {
                sb.append(" minLevel=1 weight=").append(d.get("weight").getAsInt()).append(" anvil=").append(d.get("anvil_cost").getAsInt())
                        .append(" min=[").append(min).append("] max=[").append(mx).append("] slots=[").append(slots)
                        .append("] supported=").append(repr(d.get("supported_items")))
                        .append(" primary=").append(d.has("primary_items") ? repr(d.get("primary_items")) : "-")
                        .append(" exclusive=").append(d.has("exclusive_set") ? repr(d.get("exclusive_set")) : "[]")
                        .append(" desc=").append(canonicalJson(d.get("description")));
            }
            sb.append(" items=").append(bits).append(" compat=").append(compat).append('\n');
        }
        return sb.toString();
    }

    private static int cost(JsonObject c, int level) { return c.get("base").getAsInt() + c.get("per_level_above_first").getAsInt() * (level - 1); }

    private static Set<String> exclusive(JsonObject d, Map<String, JsonObject> enchTags) {
        return d.has("exclusive_set") ? members(d.get("exclusive_set"), enchTags) : Set.of();
    }

    private static boolean tagged(String tag, String id, Map<String, JsonObject> tags) {
        return tags.containsKey(tag) && members(new com.google.gson.JsonPrimitive("#" + tag), tags).contains(id);
    }

    /** 바닐라 HolderSet 꼴(태그 문자열·id 하나·id 목록) → 표시 꼴(태그 "#id", 아니면 "[a,b]"). */
    private static String repr(JsonElement e) {
        if (e.isJsonPrimitive() && e.getAsString().startsWith("#")) return "#" + ns(e.getAsString().substring(1));
        List<String> out = new ArrayList<>();
        if (e.isJsonPrimitive()) out.add(ns(e.getAsString()));
        else for (JsonElement x : e.getAsJsonArray()) out.add(ns(x.getAsString()));
        return "[" + String.join(",", out) + "]";
    }

    /** 묶음의 항목 id(태그는 안의 태그까지 풀어서, 바닐라 TagLoader 처럼 required=false 항목도 담는다). */
    private static Set<String> members(JsonElement e, Map<String, JsonObject> tags) {
        Set<String> out = new LinkedHashSet<>();
        if (e.isJsonArray()) {
            for (JsonElement x : e.getAsJsonArray()) out.add(ns(x.getAsString()));
        } else if (e.getAsString().startsWith("#")) {
            expand(ns(e.getAsString().substring(1)), tags, out);
        } else {
            out.add(ns(e.getAsString()));
        }
        return out;
    }

    private static void expand(String tag, Map<String, JsonObject> tags, Set<String> out) {
        JsonObject t = tags.get(tag);
        if (t == null) return;
        for (JsonElement v : t.getAsJsonArray("values")) {
            String s = v.isJsonObject() ? v.getAsJsonObject().get("id").getAsString() : v.getAsString();
            if (s.startsWith("#")) expand(ns(s.substring(1)), tags, out);
            else out.add(ns(s));
        }
    }

    private static String ns(String id) { return id.indexOf(':') < 0 ? "minecraft:" + id : id; }

    private static String id(String path, String prefix) { return "minecraft:" + path.substring(prefix.length(), path.length() - ".json".length()); }

    private static JsonObject json(Path p) throws java.io.IOException { return JsonParser.parseString(Files.readString(p)).getAsJsonObject(); }

    /** shim 줄의 desc= 칸(JSON)을 키 순 꼴로 바꾼다 — 칸 순서만 다른 같은 글은 같게. */
    private static String canonical(String lines) {
        StringBuilder sb = new StringBuilder();
        for (String line : lines.split("\n")) {
            int a = line.indexOf(" desc="), b = line.indexOf(" items=");
            if (a < 0 || b < 0) {
                sb.append(line).append('\n');
                continue;
            }
            sb.append(line, 0, a + 6).append(canonicalJson(JsonParser.parseString(line.substring(a + 6, b)))).append(line.substring(b)).append('\n');
        }
        return sb.toString();
    }

    private static String canonicalJson(JsonElement e) {
        if (e.isJsonObject()) {
            TreeMap<String, String> m = new TreeMap<>();
            for (var en : e.getAsJsonObject().entrySet()) m.put(en.getKey(), canonicalJson(en.getValue()));
            StringBuilder sb = new StringBuilder("{");
            m.forEach((k, v) -> sb.append(sb.length() > 1 ? "," : "").append('"').append(k).append("\":").append(v));
            return sb.append('}').toString();
        }
        if (e.isJsonArray()) {
            StringBuilder sb = new StringBuilder("[");
            for (JsonElement x : e.getAsJsonArray()) sb.append(sb.length() > 1 ? "," : "").append(canonicalJson(x));
            return sb.append(']').toString();
        }
        return e.toString();
    }
}
