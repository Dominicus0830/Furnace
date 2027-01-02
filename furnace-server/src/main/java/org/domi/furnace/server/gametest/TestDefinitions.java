// 게임 시험의 정의: test_instance·test_environment 레지스트리(데이터 팩 JSON)를 읽어 쓰는 값.
package org.domi.furnace.server.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.domi.furnace.server.VanillaPort;

@VanillaPort({"net.minecraft.gametest.framework.TestData", "net.minecraft.gametest.framework.GameTestInstance",
        "net.minecraft.gametest.framework.TestEnvironmentDefinition"})
public final class TestDefinitions {

    private TestDefinitions() {}

    /** 시험 하나. type 은 block_based 또는 function, function 은 function 일 때만. */
    public record Instance(String id, String type, String function, String environment, String structure, int maxTicks, int setupTicks,
                           boolean required, String rotation, boolean manualOnly, int maxAttempts, int requiredSuccesses, boolean skyAccess) {}

    /** 배치 환경. 종류마다 쓰는 칸만 값이 있다. */
    public sealed interface Environment {}

    public record AllOf(List<Environment> parts) implements Environment {}

    public record GameRules(Map<String, String> values) implements Environment {}

    public record TimeOfDay(int time) implements Environment {}

    public record Weather(String type) implements Environment {}

    public record Functions(String setup, String teardown) implements Environment {}

    private static String id(String s) { return s.indexOf(':') < 0 ? "minecraft:" + s : s; }

    private static int integer(JsonObject o, String key, int def, int min) {
        int v = o.has(key) ? o.get(key).getAsInt() : def;
        if (v < min) throw new IllegalArgumentException("Value " + key + " must be at least " + min + ": " + v);
        return v;
    }

    private static boolean bool(JsonObject o, String key, boolean def) { return o.has(key) ? o.get(key).getAsBoolean() : def; }

    private static String required(JsonObject o, String key) {
        if (!o.has(key)) throw new IllegalArgumentException("No key " + key + " in " + o);
        return o.get(key).getAsString();
    }

    public static Instance instance(String instanceId, JsonObject o) {
        String type = id(required(o, "type"));
        if (!type.equals("minecraft:block_based") && !type.equals("minecraft:function"))
            throw new IllegalArgumentException("Unknown test instance type: " + type);
        String function = type.equals("minecraft:function") ? id(required(o, "function")) : null;
        if (!o.has("environment")) throw new IllegalArgumentException("No key environment in " + o);
        // 인라인 환경은 id 가 없다 — 배치를 가를 때 JSON 글을 열쇠로 쓴다
        JsonElement env = o.get("environment");
        String environment = env.isJsonPrimitive() ? id(env.getAsString()) : env.toString();
        String rotation = o.has("rotation") ? o.get("rotation").getAsString() : "none";
        if (!List.of("none", "clockwise_90", "180", "counterclockwise_90").contains(rotation))
            throw new IllegalArgumentException("Unknown rotation: " + rotation);
        if (!o.has("max_ticks")) throw new IllegalArgumentException("No key max_ticks in " + o);
        return new Instance(instanceId, type, function, environment, id(required(o, "structure")), integer(o, "max_ticks", 0, 1),
                integer(o, "setup_ticks", 0, 0), bool(o, "required", true), rotation, bool(o, "manual_only", false),
                integer(o, "max_attempts", 1, 1), integer(o, "required_successes", 1, 1), bool(o, "sky_access", false));
    }

    /** named: id 로 가리키는 환경을 찾는다(없으면 null). */
    public static Environment environment(JsonElement json, java.util.function.Function<String, JsonObject> named) {
        return environment(json, named, 0);
    }

    private static Environment environment(JsonElement json, java.util.function.Function<String, JsonObject> named, int depth) {
        if (depth > 32) throw new IllegalArgumentException("Test environments nest too deeply");
        if (json.isJsonPrimitive()) {
            JsonObject o = named.apply(id(json.getAsString()));
            if (o == null) throw new IllegalArgumentException("Unknown test environment: " + id(json.getAsString()));
            return environment(o, named, depth + 1);
        }
        JsonObject o = json.getAsJsonObject();
        return switch (id(required(o, "type"))) {
            case "minecraft:all_of" -> {
                List<Environment> parts = new ArrayList<>();
                for (JsonElement e : o.getAsJsonArray("definitions")) parts.add(environment(e, named, depth + 1));
                yield new AllOf(parts);
            }
            case "minecraft:game_rules" -> {
                Map<String, String> values = new LinkedHashMap<>();
                for (String list : new String[] {"bool_rules", "int_rules"}) {
                    for (JsonElement e : o.getAsJsonArray(list)) {
                        JsonObject r = e.getAsJsonObject();
                        values.put(required(r, "rule"), r.get("value").getAsString());
                    }
                }
                yield new GameRules(values);
            }
            case "minecraft:time_of_day" -> new TimeOfDay(integer(o, "time", -1, 0));
            case "minecraft:weather" -> {
                String w = required(o, "weather");
                if (!w.equals("clear") && !w.equals("rain") && !w.equals("thunder")) throw new IllegalArgumentException("Unknown weather: " + w);
                yield new Weather(w);
            }
            case "minecraft:function" -> new Functions(o.has("setup") ? id(o.get("setup").getAsString()) : null,
                    o.has("teardown") ? id(o.get("teardown").getAsString()) : null);
            default -> throw new IllegalArgumentException("Unknown test environment type: " + o.get("type"));
        };
    }
}
