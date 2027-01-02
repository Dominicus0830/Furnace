package org.domi.furnace.server.gametest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.google.gson.JsonParser;
import java.util.List;
import org.domi.furnace.server.command.arguments.ResourceSelectorArgument;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.junit.jupiter.api.Test;

class TestDefinitionsTest {

    private static TestDefinitions.Instance instance(String json) {
        return TestDefinitions.instance("demo:a", JsonParser.parseString(json).getAsJsonObject());
    }

    @Test
    void instanceDefaults() {
        var t = instance("{\"type\":\"block_based\",\"environment\":\"minecraft:default\",\"structure\":\"demo:a\",\"max_ticks\":60}");
        assertEquals(0, t.setupTicks());
        assertEquals(true, t.required());
        assertEquals("none", t.rotation());
        assertEquals(1, t.maxAttempts());
        assertEquals(1, t.requiredSuccesses());
        assertThrows(IllegalArgumentException.class,
                () -> instance("{\"type\":\"block_based\",\"environment\":\"a:b\",\"structure\":\"demo:a\",\"max_ticks\":0}"));
    }

    @Test
    void selectorMatchesWildcards() throws CommandSyntaxException {
        var argument = new ResourceSelectorArgument("minecraft:test_instance", () -> List.of("demo:a", "demo:bb", "minecraft:always_pass"));
        assertEquals(List.of("demo:a", "demo:bb"), argument.parse(new StringReader("demo:*")));
        assertEquals(List.of("demo:a"), argument.parse(new StringReader("demo:?")));
        assertEquals(List.of("minecraft:always_pass"), argument.parse(new StringReader("always_*")));
        assertThrows(CommandSyntaxException.class, () -> argument.parse(new StringReader("nothing:*")));
    }
}
