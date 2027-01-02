package org.domi.furnace.server.gametest;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.domi.furnace.server.data.DynamicRegistries;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 지금 서버의 test_instance·test_environment 항목(데이터 팩 + 내장). */
public final class TestRegistry {

    private static final Logger log = LoggerFactory.getLogger("Furnace");

    private TestRegistry() {}

    public static List<String> ids() {
        DynamicRegistries r = DynamicRegistries.current();
        if (r == null) return List.of();
        List<String> out = new ArrayList<>(r.definitions("minecraft:test_instance").keySet());
        java.util.Collections.sort(out);
        return out;
    }

    public static Optional<TestDefinitions.Instance> instance(String id) {
        DynamicRegistries r = DynamicRegistries.current();
        JsonObject o = r == null ? null : r.definition("minecraft:test_instance", id);
        if (o == null) return Optional.empty();
        try {
            return Optional.of(TestDefinitions.instance(id, o));
        } catch (RuntimeException e) {
            log.error("Failed to parse {} (minecraft:test_instance): {}", id, e.getMessage());
            return Optional.empty();
        }
    }

    /** environment 는 Instance.environment(): id 또는 인라인 JSON 글. */
    public static TestDefinitions.Environment environment(String environment) {
        DynamicRegistries r = DynamicRegistries.current();
        var json = environment.startsWith("{") ? com.google.gson.JsonParser.parseString(environment) : new com.google.gson.JsonPrimitive(environment);
        return TestDefinitions.environment(json, id -> r == null ? null : r.definition("minecraft:test_environment", id));
    }
}
