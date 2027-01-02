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

    private static boolean booted;

    /** 바닐라 클래스까지 쓰는 갈래만 부른다(나머지는 JSON 만 읽는다). */
    static void boot() {
        if (!booted) Vanilla.boot();
        booted = true;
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
            if (known == null) {
                // 26.1 부터 접속 때 보내지 않는 데이터 팩 레지스트리에도 태그가 있다(예: villager_trade). 서버도 보내지 않으므로 뺀다
                if (!isSynchronized(registry)) {
                    System.out.println("클라이언트에 보내지 않는 레지스트리의 태그: " + registry);
                    continue;
                }
                throw new IllegalStateException("레지스트리 id를 알 수 없음: " + registry);
            }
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

    /** 접속 때 클라이언트에 보내는 데이터 팩 레지스트리인가. */
    static boolean isSynchronized(String registry) {
        boot();
        return net.minecraft.resources.RegistryDataLoader.SYNCHRONIZED_REGISTRIES.stream().anyMatch(r -> Vanilla.location(r.key()).toString().equals(registry));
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
        if (Files.exists(report)) {
            for (var e : read(report).entrySet()) m.put(e.getKey(), e.getValue().getAsJsonObject().get("components"));
        } else {
            // 26.1 부터 items.json 하나가 아니라 reports/minecraft/components/item/<이름>.json 으로 나뉜다. 이름순(items.json 과 같은 차례)
            Path dir = report.resolveSibling("minecraft/components/item");
            for (var e : tagFiles(dir).entrySet()) m.put(e.getKey(), e.getValue().get("components"));
            if (m.isEmpty()) throw new IllegalStateException("아이템 컴포넌트 보고서가 없다: " + dir);
        }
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
                JsonObject definition = b.has("definition") ? b.getAsJsonObject("definition") : BlockClasses.definition(block.getKey());
                if (b.has("definition") && Vanilla.exists("net.minecraft.world.entity.EntityTypes")) BlockClasses.check(block.getKey(), definition);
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
        if (!BlockClasses.WRONG.isEmpty())
            throw new IllegalStateException("블록 정의를 클래스에서 되살리는 규칙이 보고서와 다르다(" + BlockClasses.WRONG.size() + "):\n" + String.join("\n", BlockClasses.WRONG));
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

    /**
     * 26.3 부터 blocks.json 에 정의(종류·생성 인자)가 없고 블록 코덱도 없다. 블록 객체의 클래스 이름과 필드에서 같은 모양으로 되살린다.
     * 둘 다 가진 마지막 판(26.2)을 뽑을 때 모든 블록에서 보고서와 같은지 확인한다(check).
     */
    static final class BlockClasses {
        /** 클래스 이름(끝의 Block 을 뺀 것)을 그대로 풀면 보고서와 다른 것. */
        static final Map<String, String> TYPES = Map.ofEntries(Map.entry("TrapDoor", "trapdoor"), Map.entry("CarvedPumpkin", "jack_o_lantern"),
                Map.entry("WeatheringCopperBars", "weathering_copper_bar"), Map.entry("WeatheringCopperTrapDoor", "weathering_copper_trapdoor"),
                Map.entry("RedStoneOre", "redstone_ore"), Map.entry("EnchantingTable", "enchantment_table"), Map.entry("PiglinWallSkull", "piglinwallskull"),
                Map.entry("Snowy", "snowy_dirt"), Map.entry("Path", "dirt_path"), Map.entry("RedStoneWire", "redstone_wire"), Map.entry("TripWire", "tripwire"), Map.entry("CopperBulb", "copper_bulb_block"));
        /** 필드 이름을 그대로 풀면 보고서의 인자 이름과 다른 것. */
        static final Map<String, String> PARAMS = Map.ofEntries(Map.entry("candleBlock", "candle"), Map.entry("dustColor", "falling_dust_color"),
                Map.entry("weatherState", "weathering_state"), Map.entry("deadBlock", "dead"), Map.entry("xpRange", "experience"), Map.entry("hostBlock", "host"),
                Map.entry("precipitationType", "precipitation"), Map.entry("requiredBlock", "grows_on"), Map.entry("isSticky", "sticky"),
                Map.entry("treeGrower", "tree"), Map.entry("flameParticle", "particle_options"));
        /** 생성 인자가 아닌 필드(보고서에 없던 것). 모양·함수처럼 값으로 적을 수 없는 것은 encode 가 null 을 돌려주어 빠진다. */
        static final java.util.Set<String> NOT_PARAMS = java.util.Set.of("BaseFireBlock.fireDamage", "BaseRailBlock.isStraight", "BushBlock.shapeHeight", "FlowerBedBlock.shapeHeight",
                "FarmlandBlock.baseBlock", "PathBlock.baseBlock", "SpreadingSnowyBlock.baseBlock", "GrowingPlantBlock.growthDirection", "GrowingPlantBlock.scheduleFluidTicks",
                "GrowingPlantHeadBlock.growPerTickProbability", "MultifaceBlock.canMirrorX", "MultifaceBlock.canMirrorZ", "MultifaceBlock.canRotate",
                "RedStoneWireBlock.crossState", "RedStoneWireBlock.shouldSignal", "RedstoneWireBlock.crossState", "RedstoneWireBlock.shouldSignal",
                "SculkCatalystBlock.xpRange", "DropExperienceEntityBlock.xpRange", "StairBlock.base");
        static final List<String> WRONG = new ArrayList<>();

        static void check(String block, JsonObject expected) {
            JsonObject made = definition(block), want = expected.deepCopy();
            want.remove("properties");
            // 글로 적은 뒤 견준다(float 와 double 로 읽은 같은 소수가 다르다고 나오지 않게)
            if (!JsonParser.parseString(made.toString()).equals(JsonParser.parseString(want.toString()))) WRONG.add(block + " 보고서 " + want + " 규칙 " + made);
        }

        static JsonObject definition(String name) {
            boot();
            net.minecraft.world.level.block.Block block = null;
            for (var b : net.minecraft.core.registries.BuiltInRegistries.BLOCK)
                if (net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b).toString().equals(name)) block = b;
            if (block == null) throw new IllegalStateException("없는 블록: " + name);
            JsonObject out = new JsonObject();
            String type = block.getClass().getSimpleName();
            if (type.endsWith("Block") && !type.equals("Block")) type = type.substring(0, type.length() - 5);
            out.addProperty("type", "minecraft:" + TYPES.getOrDefault(type, snake(type)));
            for (Class<?> c = block.getClass(); c != net.minecraft.world.level.block.Block.class; c = c.getSuperclass()) {
                for (var f : c.getDeclaredFields()) {
                    if (java.lang.reflect.Modifier.isStatic(f.getModifiers()) || NOT_PARAMS.contains(c.getSimpleName() + "." + f.getName())) continue;
                    try {
                        f.setAccessible(true);
                        put(out, block, f.getName(), f.get(block));
                    } catch (IllegalAccessException e) {
                        throw new IllegalStateException(e);
                    }
                }
            }
            return out;
        }

        static void put(JsonObject out, Object block, String field, Object v) {
            String key = PARAMS.getOrDefault(field, snake(field));
            if (field.equals("type")) {
                switch (v.getClass().getSimpleName()) {
                    case "BlockSetType" -> key = "block_set_type";
                    case "WoodType" -> key = "wood_type";
                    default -> {
                        if (v.getClass().getName().contains("EyeblossomBlock")) {
                            out.addProperty("open", ((Enum<?>) v).name().equals("OPEN"));
                            return;
                        }
                        // 머리 종류는 인자로 받는 두 클래스에만 적혀 있었다(플레이어·위더·피글린 벽 머리는 클래스가 정한다)
                        String c = block.getClass().getSimpleName();
                        if (!c.equals("SkullBlock") && !c.equals("WallSkullBlock")) return;
                        key = "kind";
                    }
                }
            }
            if (field.equals("suspiciousStewEffects") && block.getClass().getSimpleName().equals("EyeblossomBlock")) return;   // open 이 정한다
            // 부모 클래스의 필드지만 그 클래스가 값을 정한 것(보고서에 없던 것)
            if (field.equals("xpRange") && block.getClass().getSimpleName().equals("SculkBlock")) return;
            if (field.endsWith("Sound") && block.getClass().getSimpleName().equals("TrappedChestBlock")) return;
            if (field.equals("interactions") && !block.getClass().getSimpleName().equals("LayeredCauldronBlock")) return;   // 빈 가마솥·용암 가마솥은 클래스가 정한다
            JsonElement json = encode(field, v);
            if (json != null) out.add(key, json);
        }

        /** 값 → 보고서에 적히던 JSON. 생성 인자일 수 없는 것(모양·함수·표)은 null. */
        @SuppressWarnings({"unchecked", "rawtypes"})
        static JsonElement encode(String field, Object v) {
            if (v == null || v instanceof java.util.function.Function || v instanceof java.util.function.Supplier || v instanceof Map || v instanceof java.util.Collection
                    || v instanceof java.util.Optional) return null;
            String type = v.getClass().getSimpleName();
            if (v instanceof Boolean b) return new com.google.gson.JsonPrimitive(b);
            if (v instanceof Number n) return new com.google.gson.JsonPrimitive(n);
            if (v instanceof net.minecraft.world.level.block.Block b) return text(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b));
            if (v instanceof net.minecraft.world.level.material.Fluid f) return text(net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(f));
            if (v instanceof net.minecraft.resources.ResourceKey<?> k) return text(Vanilla.location(k));
            if (v instanceof net.minecraft.tags.TagKey<?> k) return text(k.location());
            if (v instanceof net.minecraft.sounds.SoundEvent s) return text(Vanilla.soundId(s));
            if (v instanceof net.minecraft.util.StringRepresentable s) return text(s.getSerializedName());
            if (v instanceof net.minecraft.core.particles.ParticleType<?> p && field.equals("flameParticle")) return text(net.minecraft.core.registries.BuiltInRegistries.PARTICLE_TYPE.getKey(p));
            if (v instanceof net.minecraft.core.particles.ParticleOptions) return json(net.minecraft.core.particles.ParticleTypes.CODEC, v);
            if (v instanceof net.minecraft.world.level.block.state.BlockState st) return state(st);
            if (v instanceof net.minecraft.util.valueproviders.IntProvider) {
                Class<?> codecs = Vanilla.type("net.minecraft.util.valueproviders.IntProviders");
                return json(constant(codecs != null ? codecs : net.minecraft.util.valueproviders.IntProvider.class, "CODEC"), v);
            }
            return switch (type) {
                // 26.4.1 의 BlockSetType 은 이름이 없고 나무 대부분이 DEFAULT_WOOD 하나를 같이 쓴다: 상수 이름을 적는다
                case "BlockSetType", "WoodType" -> text(Vanilla.has(v.getClass(), "name", 0) ? Vanilla.call(v, "name") : constantName(v));
                case "TreeGrower" -> text(Vanilla.hasField(v.getClass(), "name") ? constantOf(v, "name") : constantName(v));
                case "SuspiciousStewEffects", "ColorRGBA" -> json(constant(v.getClass(), "CODEC"), v);
                case "Dispatcher" -> json(constant(Vanilla.type("net.minecraft.core.cauldron.CauldronInteractions"), "CODEC"), v);
                // 모양·퍼지는 방식·레드스톤 계산기·골렘 무늬·잎 소리: 클래스가 만드는 값
                case "MultifaceSpreader", "DefaultRedstoneWireEvaluator", "ExperimentalRedstoneWireEvaluator", "BlockPattern", "AmbientLeavesBlockSoundPlayer" -> null;
                default -> {
                    if (v instanceof net.minecraft.world.phys.shapes.VoxelShape) yield null;
                    throw new IllegalStateException("블록 필드 " + field + " 의 값을 적는 법을 모른다: " + v.getClass().getName());
                }
            };
        }

        static JsonElement text(Object v) {
            return new com.google.gson.JsonPrimitive(v.toString());
        }

        @SuppressWarnings({"unchecked", "rawtypes"})
        static JsonElement json(Object codec, Object v) {
            return (JsonElement) ((com.mojang.serialization.Codec) codec).encodeStart(com.mojang.serialization.JsonOps.INSTANCE, v).getOrThrow();
        }

        static Object constant(Class<?> type, String name) {
            try {
                return type.getField(name).get(null);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        /** 블록 상태. 26.3 의 코덱은 기본 상태를 이름만으로 줄여 적으므로 앞 판과 같은 모양({Name, Properties})으로 직접 적는다. */
        @SuppressWarnings({"unchecked", "rawtypes"})
        static JsonObject state(net.minecraft.world.level.block.state.BlockState st) {
            JsonObject o = new JsonObject();
            o.add("Name", text(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock())));
            JsonObject props = new JsonObject();
            for (net.minecraft.world.level.block.state.properties.Property p : st.getProperties()) props.addProperty(p.getName(), p.getName((Comparable) st.getValue(p)));
            if (props.size() > 0) o.add("Properties", props);
            return o;
        }

        /** 그 객체를 가진 상수의 이름(소문자). */
        static String constantName(Object v) {
            try {
                for (var f : v.getClass().getFields())
                    if (java.lang.reflect.Modifier.isStatic(f.getModifiers()) && f.get(null) == v) return f.getName().toLowerCase(java.util.Locale.ROOT);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
            throw new IllegalStateException("상수가 아닌 값: " + v);
        }

        static Object constantOf(Object o, String field) {
            try {
                var f = o.getClass().getDeclaredField(field);
                f.setAccessible(true);
                return f.get(o);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        /** 낙타 표기 → 밑줄 표기. */
        static String snake(String name) {
            return name.replaceAll("(?<!^)(?=[A-Z])", "_").toLowerCase(java.util.Locale.ROOT);
        }
    }
}
