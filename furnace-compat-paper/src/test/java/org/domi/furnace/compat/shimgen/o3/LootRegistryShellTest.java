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
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 12-17 다시 읽히는 전리품 레지스트리(MinecraftServer#getLootData) 정답기. 정답은 바닐라 서버 jar 의 내장 팩
 * (data/minecraft/loot_tables/*.json 의 id 와 type — 없으면 generic). 1.20.1 getKeys 에는 minecraft:empty 가 없다.
 * 내장 팩에는 조건·아이템 수정자 파일이 없어서, 시험 뿌리에 하나씩 더해 Paper 코덱으로 풀고 다시 쓴 JSON 이 원문과 값으로 같은지 본다.
 * CI 로그에는 숫자만.
 */
@Tag("full-shells")
class LootRegistryShellTest {

    static final String PREDICATE = "{\"condition\":\"minecraft:random_chance\",\"chance\":0.25}";
    static final String MODIFIER = "{\"function\":\"minecraft:set_count\",\"count\":3.0,\"add\":false}";

    @Test
    void reloadableLootRegistriesMatchTheVanillaBuiltInPack() throws Exception {
        Path jar = null;
        for (String line : Files.readAllLines(Path.of(System.getProperty("furnace.vdiff.classpath")), StandardCharsets.UTF_8)) {
            if (line.isBlank()) continue;
            try (ZipFile z = new ZipFile(line.trim())) {
                if (z.getEntry("data/minecraft/loot_tables/blocks/stone.json") != null) {
                    jar = Path.of(line.trim());
                    break;
                }
            } catch (java.io.IOException notAZip) {
                // 폴더·다른 것
            }
        }
        assertTrue(jar != null, "no vanilla jar with the built-in data pack on the vanilla classpath");
        Path root = Files.createTempDirectory("o3-loot-vanilla");
        Map<String, String> want = new TreeMap<>();
        String prefix = "data/minecraft/loot_tables/";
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
                if (n.startsWith(prefix) && n.endsWith(".json")) {
                    JsonObject j = JsonParser.parseString(Files.readString(target)).getAsJsonObject();
                    String type = j.has("type") ? j.get("type").getAsString() : "minecraft:generic";
                    want.put("minecraft:" + n.substring(prefix.length(), n.length() - ".json".length()), type.substring(type.indexOf(':') + 1));
                }
            }
        }
        Files.createDirectories(root.resolve("data/furnace_test/predicates"));
        Files.createDirectories(root.resolve("data/furnace_test/item_modifiers"));
        Files.writeString(root.resolve("data/furnace_test/predicates/quarter.json"), PREDICATE);
        Files.writeString(root.resolve("data/furnace_test/item_modifiers/three.json"), MODIFIER);

        ClassLoader old = Thread.currentThread().getContextClassLoader();
        String tables, predicate, modifier;
        try (URLClassLoader shim = new URLClassLoader("shim", ShimLoaderUrls.urls().toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> sp = Class.forName(ShimLootProbe.class.getName(), true, shim);
            assertTrue(sp.getClassLoader() == shim, "shim probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            sp.getMethod("init", String.class).invoke(null, root.toString());
            try {
                tables = (String) sp.getMethod("tables").invoke(null);
                var decoded = sp.getMethod("decoded", String.class, String.class, String.class);
                predicate = (String) decoded.invoke(null, "predicate", "PREDICATE", "furnace_test:quarter");
                modifier = (String) decoded.invoke(null, "item_modifier", "MODIFIER", "furnace_test:three");
            } finally {
                sp.getMethod("close").invoke(null);
            }
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
        StringBuilder expected = new StringBuilder();
        want.forEach((id, type) -> expected.append(id).append(' ').append(type).append('\n'));
        String[] w = expected.toString().split("\n"), g = tables.split("\n");
        List<String> differ = new ArrayList<>();
        StringBuilder table = new StringBuilder("# loot registry oracle (names - build output only)\n\n");
        for (int i = 0; i < Math.max(w.length, g.length); i++) {
            String a = i < w.length ? w[i] : "-", b = i < g.length ? g[i] : "-";
            if (!a.equals(b)) {
                differ.add(a);
                table.append("- vanilla: ").append(a).append("\n  shim:    ").append(b).append('\n');
            }
        }
        boolean predicateSame = predicate.startsWith("predicate furnace_test:quarter {")
                && sameJson(JsonParser.parseString(PREDICATE), JsonParser.parseString(predicate.substring("predicate furnace_test:quarter ".length())));
        boolean modifierSame = modifier.startsWith("item_modifier furnace_test:three {")
                && sameJson(JsonParser.parseString(MODIFIER), JsonParser.parseString(modifier.substring("item_modifier furnace_test:three ".length())));
        table.append("\n").append(predicate).append('\n').append(modifier).append('\n');
        Path report = Path.of("build/reports/loot-registry-oracle.md");
        Files.createDirectories(report.getParent());
        Files.writeString(report, table);
        System.out.printf("[loot registry oracle] tables=%d same=%d differ=%d predicate=%s modifier=%s%n", w.length, w.length - differ.size(), differ.size(),
                predicateSame, modifierSame);
        assertTrue(w.length > 1000, "vanilla 1.20.1 has over a thousand loot tables: " + w.length);
        assertEquals(List.of(), differ, "see build/reports/loot-registry-oracle.md");
        assertTrue(predicateSame, predicate);
        assertTrue(modifierSame, modifier);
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
}
