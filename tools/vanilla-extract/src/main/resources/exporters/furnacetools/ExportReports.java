package furnacetools;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.PrintStream;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import java.util.zip.GZIPOutputStream;

/**
 * 바닐라 데이터 생성기 출력(generated/)을 서버 표로 바꾼다. 첫 인자가 종류:
 * tags {@code <generated> <registries.txt> <출력> <판>} / builtin {@code <registries.json> <출력> <판>} / block-tags {@code <generated> <출력> <판>}
 * / item-components {@code <items.json> <출력.gz>} / block-definitions {@code <blocks.json> <출력> <판>} / damage-types {@code <damage_type 폴더> <출력> <판>}.
 */
public class ExportReports {
    public static void main(String[] a) throws IOException {
        switch (a[0]) {
            case "tags" -> tags(Path.of(a[1]), Path.of(a[2]), a[3], a[4]);
            case "builtin" -> builtin(Path.of(a[1]), a[2], a[3]);
            case "block-tags" -> blockTags(Path.of(a[1]), a[2], a[3]);
            case "item-components" -> itemComponents(Path.of(a[1]), a[2]);
            case "block-definitions" -> blockDefinitions(Path.of(a[1]), a[2], a[3]);
            case "damage-types" -> damageTypes(Path.of(a[1]), a[2], a[3]);
            default -> throw new IllegalArgumentException(a[0]);
        }
    }

    static JsonObject read(Path p) throws IOException {
        try (var r = Files.newBufferedReader(p, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(r).getAsJsonObject();
        }
    }

    static PrintStream open(String path) throws IOException {
        return new PrintStream(new FileOutputStream(path), false, "UTF-8");
    }

    /** 폴더 아래 태그 JSON 전부: minecraft:상대경로(확장자 없이) → 내용. 이름순. */
    static Map<String, JsonObject> tagFiles(Path base) throws IOException {
        Map<String, JsonObject> raw = new TreeMap<>();
        try (Stream<Path> files = Files.walk(base)) {
            for (Path f : files.filter(x -> x.toString().endsWith(".json")).toList()) {
                String name = base.relativize(f).toString().replace('\\', '/');
                raw.put("minecraft:" + name.substring(0, name.length() - 5), read(f));
            }
        }
        return raw;
    }

    /** '#' 참조를 재귀로 펼친다(첫 등장 순서, 중복 제거). required=false 항목만 없어도 건너뛴다. */
    static List<String> resolve(String tag, Map<String, JsonObject> raw, java.util.Set<String> known, Map<String, List<String>> cache, List<String> stack) {
        List<String> done = cache.get(tag);
        if (done != null) return done;
        if (stack.contains(tag)) throw new IllegalStateException("태그 순환: " + tag);
        JsonObject json = raw.get(tag);
        if (json == null) throw new IllegalStateException("없는 태그 참조: " + tag);
        stack.add(tag);
        LinkedHashSet<String> result = new LinkedHashSet<>();
        for (JsonElement v : json.getAsJsonArray("values")) {
            boolean entry = v.isJsonObject();
            String e = entry ? v.getAsJsonObject().get("id").getAsString() : v.getAsString();
            boolean required = !entry || !v.getAsJsonObject().has("required") || v.getAsJsonObject().get("required").getAsBoolean();
            List<String> items = e.startsWith("#") ? resolve(e.substring(1), raw, known, cache, stack) : List.of(e);
            for (String item : items) {
                if (result.contains(item)) continue;
                if (!known.contains(item)) {
                    if (!required) continue;
                    throw new IllegalStateException("레지스트리에 없는 항목: " + item + " in " + tag);
                }
                result.add(item);
            }
        }
        stack.remove(stack.size() - 1);
        List<String> out = new ArrayList<>(result);
        cache.put(tag, out);
        return out;
    }

    static void tags(Path generated, Path registries, String out, String mc) throws IOException {
        Map<String, Map<String, Integer>> ids = new HashMap<>();
        for (var r : read(generated.resolve("reports/registries.json")).entrySet()) {
            Map<String, Integer> m = new HashMap<>();
            for (var e : r.getValue().getAsJsonObject().getAsJsonObject("entries").entrySet())
                m.put(e.getKey(), e.getValue().getAsJsonObject().get("protocol_id").getAsInt());
            ids.put(r.getKey(), m);
        }
        Map<String, Map<String, Integer>> dynamic = new HashMap<>();
        for (String line : Files.readAllLines(registries, StandardCharsets.UTF_8)) {
            line = line.strip();
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] p = line.split(" ", 2);
            Map<String, Integer> m = dynamic.computeIfAbsent(p[0], k -> new HashMap<>());
            m.put(p[1], m.size());
        }
        Path root = generated.resolve("data/minecraft/tags");
        List<String> dirs;
        try (Stream<Path> s = Files.list(root)) {
            dirs = s.map(p -> p.getFileName().toString()).sorted().toList();
        }
        List<String> lines = new ArrayList<>();
        for (String dir : dirs) {
            String tagDir = dir, registry = "minecraft:" + dir;
            if (dir.equals("worldgen")) {
                if (!Files.isDirectory(root.resolve("worldgen/biome"))) continue;
                tagDir = "worldgen/biome";
                registry = "minecraft:worldgen/biome";
            }
            Map<String, Integer> known = ids.containsKey(registry) ? ids.get(registry) : dynamic.get(registry);
            if (known == null) throw new IllegalStateException("레지스트리 id를 알 수 없음: " + registry);
            Map<String, JsonObject> raw = tagFiles(root.resolve(tagDir));
            Map<String, List<String>> cache = new HashMap<>();
            for (String tag : raw.keySet()) {
                StringBuilder line = new StringBuilder(registry).append(' ').append(tag).append(' ');
                List<String> entries = resolve(tag, raw, known.keySet(), cache, new ArrayList<>());
                for (int i = 0; i < entries.size(); i++) line.append(i == 0 ? "" : " ").append(known.get(entries.get(i)));
                lines.add(line.toString());
            }
        }
        try (PrintStream o = open(out)) {
            o.print("# 자동 생성: tools/vanilla-data/extract_tags.py (바닐라 " + mc + " 데이터 생성기 출력). 직접 수정하지 말 것.\n");
            o.print(String.join("\n", lines) + "\n");
        }
    }

    static void builtin(Path report, String out, String mc) throws IOException {
        List<String> regs = new ArrayList<>(List.of("minecraft:block", "minecraft:item", "minecraft:entity_type", "minecraft:fluid", "minecraft:game_event",
                "minecraft:instrument", "minecraft:cat_variant", "minecraft:point_of_interest_type",
                // 아이템 컴포넌트 네트워크 인코딩용(태그 없음)
                "minecraft:data_component_type", "minecraft:potion", "minecraft:mob_effect", "minecraft:attribute", "minecraft:sound_event",
                "minecraft:map_decoration_type", "minecraft:armor_material",
                // 메뉴 종류(open_screen 의 menuTypeId)
                "minecraft:menu",
                // 통계(award_stats 패킷의 종류·값 번호)
                "minecraft:stat_type", "minecraft:custom_stat",
                // 엔티티 데이터 값 종류(호환 계층 레지스트리 번호 — 엔티티 데이터 설계 D4)
                "minecraft:villager_type", "minecraft:villager_profession", "minecraft:frog_variant",
                // 입자 종류(엔티티 데이터 칸 particle·particles)
                "minecraft:particle_type"));
        JsonObject reports = read(report);
        // 나머지 내장 레지스트리 전부(이름순). 블록 엔티티 종류는 서버 코드 표(GameRegistriesImpl)
        reports.keySet().stream().filter(k -> !regs.contains(k) && !k.equals("minecraft:block_entity_type")).sorted().toList().forEach(regs::add);
        try (PrintStream o = open(out)) {
            o.print("# 자동 생성: tools/vanilla-data/extract_builtin_registries.py (바닐라 " + mc + " reports/registries.json). 직접 수정하지 말 것.\n");
            for (String reg : regs) {
                // 판마다 없어지는 레지스트리가 있다(예: armor_material 은 1.21.3 부터 없다)
                if (!reports.has(reg)) {
                    System.out.println("이 판에 없는 레지스트리: " + reg);
                    continue;
                }
                TreeMap<Integer, String> byId = new TreeMap<>();
                for (var e : reports.getAsJsonObject(reg).getAsJsonObject("entries").entrySet())
                    byId.put(e.getValue().getAsJsonObject().get("protocol_id").getAsInt(), e.getKey());
                int i = 0;
                for (var e : byId.entrySet()) {
                    if (e.getKey() != i++) throw new IllegalStateException("번호가 비었다: " + reg + " " + e.getValue());
                    o.print(reg + " " + e.getValue() + "\n");
                }
            }
        }
    }

    static void blockTags(Path generated, String out, String mc) throws IOException {
        var blocks = read(generated.resolve("reports/registries.json")).getAsJsonObject("minecraft:block").getAsJsonObject("entries").keySet();
        Map<String, JsonObject> raw = tagFiles(generated.resolve("data/minecraft/tags/block"));
        Map<String, List<String>> cache = new HashMap<>();
        try (PrintStream o = open(out)) {
            o.print("# 자동 생성: tools/vanilla-data/extract_block_tags.py (바닐라 " + mc + "). 직접 수정하지 말 것.\n");
            for (String tag : raw.keySet()) o.print(tag + " " + String.join(" ", resolve(tag, raw, blocks, cache, new ArrayList<>())) + "\n");
        }
    }

    static void itemComponents(Path report, String out) throws IOException {
        Map<String, JsonElement> m = new LinkedHashMap<>();
        for (var e : read(report).entrySet()) m.put(e.getKey(), e.getValue().getAsJsonObject().get("components"));
        Gson gson = new GsonBuilder().disableHtmlEscaping().serializeNulls().create();
        try (Writer w = new OutputStreamWriter(new GZIPOutputStream(new FileOutputStream(out)), StandardCharsets.UTF_8)) {
            gson.toJson(m, w);
        }
    }

    static void blockDefinitions(Path report, String out, String mc) throws IOException {
        Gson gson = new GsonBuilder().disableHtmlEscaping().serializeNulls().create();
        try (PrintStream o = open(out)) {
            o.print("# 자동 생성: tools/vanilla-data/extract_block_definitions.py (바닐라 " + mc + " reports/blocks.json). 직접 수정하지 말 것.\n");
            for (var block : read(report).entrySet()) {
                JsonObject b = block.getValue().getAsJsonObject();
                JsonObject definition = b.getAsJsonObject("definition");
                JsonArray states = b.getAsJsonArray("states");
                int first = Integer.MAX_VALUE, initial = -1;
                for (JsonElement s : states) {
                    int id = s.getAsJsonObject().get("id").getAsInt();
                    first = Math.min(first, id);
                    if (initial < 0 && s.getAsJsonObject().has("default") && s.getAsJsonObject().get("default").getAsBoolean()) initial = id;
                }
                TreeMap<String, List<String>> props = new TreeMap<>();
                if (b.has("properties"))
                    for (var p : b.getAsJsonObject("properties").entrySet())
                        props.put(p.getKey(), p.getValue().getAsJsonArray().asList().stream().map(JsonElement::getAsString).toList());
                // 혼합 기수 배치 검사: 마지막 속성이 가장 빨리 바뀐다
                for (JsonElement s : states) {
                    int index = 0;
                    for (var p : props.entrySet())
                        index = index * p.getValue().size() + p.getValue().indexOf(s.getAsJsonObject().getAsJsonObject("properties").get(p.getKey()).getAsString());
                    if (s.getAsJsonObject().get("id").getAsInt() != first + index) throw new IllegalStateException("상태 배치가 다르다: " + block.getKey());
                }
                String spec = props.isEmpty() ? "-"
                        : String.join(";", props.entrySet().stream().map(p -> p.getKey() + "=" + String.join("|", p.getValue())).toList());
                TreeMap<String, Object> params = new TreeMap<>();
                for (var e : definition.entrySet()) if (!e.getKey().equals("type") && !e.getKey().equals("properties")) params.put(e.getKey(), sorted(e.getValue()));
                o.print(block.getKey() + " " + definition.get("type").getAsString() + " " + first + " " + initial + " " + spec + " " + gson.toJson(params) + "\n");
            }
        }
    }

    /** 객체 열쇠를 이름순으로(파이썬 sort_keys 와 같게). */
    static Object sorted(JsonElement e) {
        if (e.isJsonObject()) {
            TreeMap<String, Object> m = new TreeMap<>();
            for (var x : e.getAsJsonObject().entrySet()) m.put(x.getKey(), sorted(x.getValue()));
            return m;
        }
        if (e.isJsonArray()) return e.getAsJsonArray().asList().stream().map(ExportReports::sorted).toList();
        return e;
    }

    static void damageTypes(Path dir, String out, String mc) throws IOException {
        List<Path> files;
        try (Stream<Path> s = Files.list(dir)) {
            files = s.filter(p -> p.toString().endsWith(".json")).sorted().toList();
        }
        try (PrintStream o = open(out)) {
            o.print("# 바닐라 " + mc + " damage_type (tools/vanilla-data/extract_damage_types.py 로 생성)\n");
            o.print("# id message_id scaling exhaustion effects death_message_type\n");
            for (Path f : files) {
                JsonObject d = read(f);
                String name = f.getFileName().toString();
                o.print("minecraft:" + name.substring(0, name.length() - 5) + " " + d.get("message_id").getAsString() + " " + d.get("scaling").getAsString() + " "
                        + d.get("exhaustion").getAsDouble() + " " + (d.has("effects") ? d.get("effects").getAsString() : "hurt") + " "
                        + (d.has("death_message_type") ? d.get("death_message_type").getAsString() : "default") + "\n");
            }
        }
    }
}
