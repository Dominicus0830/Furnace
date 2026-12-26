// 발전 과제 조건 읽기(받나 거절하나)와 견주기를 바닐라 1.20.1 에서 뽑은 정답(ExportCriteriaOracle)과 견준다.
package org.domi.furnace.server.advancement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Predicate;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.BlockPlacementTest.TestLevel;
import org.domi.furnace.server.command.arguments.TagParser;
import org.domi.furnace.server.data.PackRepository;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.Entities;
import org.domi.furnace.server.entity.LootEntities;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.loot.Bounds;
import org.domi.furnace.server.loot.DamageSourcePredicate;
import org.domi.furnace.server.loot.EntityPredicate;
import org.domi.furnace.server.loot.ItemPredicate;
import org.domi.furnace.server.loot.LocationPredicate;
import org.domi.furnace.server.loot.LootBlockState;
import org.domi.furnace.server.loot.LootContext;
import org.domi.furnace.server.loot.LootData;
import org.domi.furnace.server.loot.LootEntity;
import org.domi.furnace.server.loot.LootParams;
import org.domi.furnace.server.loot.LootRegistries;
import org.domi.furnace.server.loot.LootStack;
import org.domi.furnace.server.loot.LootWorld;
import org.domi.furnace.server.loot.StateProperties;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.net.registry.TagSet;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.gen.carver.LegacyRandom;
import org.domi.furnace.server.world.gen.noise.NoiseRandom;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class CriteriaOracleTest {

    private static final LootWorld WORLD = new LootWorld() {
        public NoiseRandom random() { return new LegacyRandom(1L); }
        public NoiseRandom randomSequence(ResourceId id) { return new LegacyRandom(1L); }
    };

    private static List<String[]> samples, oracle;
    private static LootRegistries regs;
    private static LootContext context;

    @BeforeAll
    static void read() throws Exception {
        samples = lines("criteria-samples.txt");
        oracle = lines("criteria_oracle_" + GameVersion.RESOURCE_TAG + ".txt");
        PackRepository repo = new PackRepository(null, null);
        repo.reload();
        TagRegistries tags = new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"));
        ItemContext.install(tags);
        try (var rm = repo.openResourceManager()) {
            // 바닐라 데이터 팩이 없는 곳에서도 돌게 태그는 함께 실린 표에서 읽는다
            TagSet known = TagSet.load("registries/tags-" + GameVersion.RESOURCE_TAG + ".txt");
            Map<String, Map<String, int[]>> ids = new HashMap<>();
            for (String r : known.registries()) ids.put(r, known.tagsOf(r));
            ItemContext.installTags(known);
            regs = new LootRegistries(tags, ids);
            context = new LootContext(LootData.load(rm, regs), WORLD, new LootParams(), new LegacyRandom(1L));
        }
    }

    private static List<String[]> lines(String file) throws IOException {
        List<String[]> out = new ArrayList<>();
        try (InputStream in = CriteriaOracleTest.class.getResourceAsStream("/advancement/" + file)) {
            for (String l : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
                if (!l.isBlank() && !l.startsWith("#")) out.add(l.split("\t", 4));
            }
        }
        return out;
    }

    private static List<String> probes(String kind) {
        List<String> out = samples.stream().filter(l -> l[0].equals(kind)).map(l -> l[1]).toList();
        assertFalse(out.isEmpty(), kind);
        return out;
    }

    private static JsonObject wrap(String key, JsonElement e) {
        JsonObject o = new JsonObject();
        o.add(key, e);
        return o;
    }

    private static Criterion criterion(String trigger, JsonElement conditions) {
        JsonObject o = wrap("conditions", conditions);
        o.addProperty("trigger", trigger);
        return Criterion.parse(o, regs);
    }

    private static Consumer<JsonElement> reader(String kind) {
        return switch (kind) {
            case "ints" -> Bounds::ints;
            case "doubles" -> Bounds::doubles;
            case "nbt" -> e -> ItemPredicate.parse(wrap("nbt", e), regs);
            case "light", "block", "fluid" -> e -> LocationPredicate.parse(wrap(kind, e), regs);
            case "location" -> e -> LocationPredicate.parse(e, regs);
            case "distance" -> EntityPredicate.Distance::parse;
            case "damage" -> e -> criterion("entity_hurt_player", wrap("damage", e));
            case "damage_source" -> e -> DamageSourcePredicate.parse(e, regs);
            case "item" -> e -> ItemPredicate.parse(e, regs);
            case "items" -> e -> ItemPredicate.parseArray(e, regs);
            case "effects" -> e -> EntityPredicate.effects(e, regs);
            case "state" -> StateProperties::parse;
            case "entity" -> e -> EntityPredicate.parse(e, regs);
            default -> e -> criterion(kind, e);
        };
    }

    /** 틀마다 값을 하나씩 넣어, 바닐라가 받는 것은 받고 거절하는 것은 거절하는지. */
    @Test
    void readingAcceptsWhatVanillaAccepts() {
        List<String> values = probes("v"), wrong = new ArrayList<>();
        int seen = 0;
        for (String[] l : oracle) {
            if (!l[0].equals("P")) continue;
            Consumer<JsonElement> reader = reader(l[1]);
            for (int i = 0; i < values.size(); i++) {
                String json = l[2].replace("$", values.get(i));
                boolean accepted = true;
                String why = "";
                try {
                    reader.accept(JsonParser.parseString(json));
                } catch (RuntimeException e) {
                    accepted = false;
                    why = " (" + e + ")";
                }
                if (accepted != (l[3].charAt(i) == '1')) wrong.add(l[1] + " " + json + (accepted ? " 를 받음" : " 를 거절" + why));
                seen++;
            }
        }
        assertEquals(probes("k").size() * values.size(), seen);
        assertEquals("", String.join("\n", wrong));
    }

    private static <T> String bits(List<T> of, Predicate<T> test) {
        StringBuilder b = new StringBuilder();
        for (T t : of) b.append(test.test(t) ? '1' : '0');
        return b.toString();
    }

    private static double[] numbers(String s) { return java.util.Arrays.stream(s.split(" ")).mapToDouble(Double::parseDouble).toArray(); }

    private static LootStack stack(String s) {
        try {
            String[] p = s.split(" ", 3);
            var tag = TagParser.parseTag(p[2]);
            return new LootStack(p[0], Integer.parseInt(p[1]), tag.isEmpty() ? null : tag);
        } catch (Exception e) {
            throw new AssertionError(s, e);
        }
    }

    private static LootEntity withEffects(String s) {
        Map<String, LootEntity.Effect> m = new HashMap<>();
        for (String x : s.isEmpty() ? new String[0] : s.split(";")) {
            String[] p = x.split(" ");
            m.put(p[0], new LootEntity.Effect(Integer.parseInt(p[1]), Integer.parseInt(p[2]), Boolean.parseBoolean(p[3]), Boolean.parseBoolean(p[4])));
        }
        return new LootEntity() {
            @Override public String type() { return "minecraft:zombie"; }
            @Override public Map<String, Effect> effects() { return m; }
        };
    }

    private static LootEntity entity(TestLevel level, String s) {
        try {
            var tag = TagParser.parseTag(s.substring(s.indexOf(' ') + 1));
            tag.put("id", s.substring(0, s.indexOf(' ')));
            return LootEntities.of(Entities.load(level, tag));
        } catch (Exception e) {
            throw new AssertionError(s, e);
        }
    }

    private static List<LootBlockState> states(String block) {
        BlockRegistry blocks = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        return new TreeSet<>(blocks.stateIdsForBlock(block)).stream().map(id -> LootBlockState.of(blocks, id)).toList();
    }

    /** 읽은 조건이 바닐라와 같은 것에 맞는지. */
    @Test
    void matchingAgreesWithVanilla() {
        TestLevel level = new TestLevel();
        List<LootStack> stacks = probes("s").stream().map(CriteriaOracleTest::stack).toList();
        List<LootEntity> effects = samples.stream().filter(l -> l[0].equals("f")).map(l -> withEffects(l[1])).toList();
        List<LootEntity> entities = probes("e").stream().map(s -> entity(level, s)).toList();
        List<String> want = new ArrayList<>(), mine = new ArrayList<>();
        for (String[] l : oracle) {
            if (!l[0].equals("M")) continue;
            JsonElement json = JsonParser.parseString(l[2]);
            String bits;
            try {
                bits = switch (l[1].split(":", 2)[0]) {
                    case "ints" -> { Bounds b = Bounds.ints(json); yield bits(probes("i"), x -> b.matches(Integer.parseInt(x))); }
                    case "doubles" -> { Bounds b = Bounds.doubles(json); yield bits(probes("d"), x -> b.matches(Double.parseDouble(x))); }
                    case "doubles_sqr" -> { Bounds b = Bounds.doubles(json); yield bits(probes("d"), x -> b.matchesSqr(Double.parseDouble(x))); }
                    case "item" -> { ItemPredicate p = ItemPredicate.parse(json, regs); yield bits(stacks, s -> p.test(s, regs)); }
                    case "damage" -> {
                        Criterion c = criterion("entity_hurt_player", wrap("damage", json));
                        yield bits(probes("h"), x -> {
                            String[] n = x.split(" ");
                            return c.matcher().test(new Criterion.HurtEvent(null, context, new double[3], null,
                                    Float.parseFloat(n[0]), Float.parseFloat(n[1]), Boolean.parseBoolean(n[2])), regs);
                        });
                    }
                    case "distance" -> {
                        EntityPredicate.Distance d = EntityPredicate.Distance.parse(json);
                        yield bits(probes("x"), x -> {
                            double[] n = numbers(x);
                            return d == null || d.matches(new double[] {n[0], n[1], n[2]}, new double[] {n[3], n[4], n[5]});
                        });
                    }
                    case "effects" -> { var p = EntityPredicate.effects(json, regs); yield bits(effects, e -> EntityPredicate.effectsMatch(p, e)); }
                    case "state" -> {
                        String block = l[1].substring(6);
                        StateProperties p = StateProperties.parse(json).check(block);
                        yield bits(states(block), p::matches);
                    }
                    case "entity" -> { EntityPredicate p = EntityPredicate.parse(json, regs); yield bits(entities, e -> p == null || p.matches(context, null, e)); }
                    default -> throw new AssertionError(l[1]);
                };
            } catch (RuntimeException e) {
                bits = "reject";
            }
            if (bits.equals(l[3])) continue;
            want.add(l[1] + " " + l[2] + " " + l[3]);
            mine.add(l[1] + " " + l[2] + " " + bits);
        }
        assertEquals(String.join("\n", want), String.join("\n", mine));
    }
}
