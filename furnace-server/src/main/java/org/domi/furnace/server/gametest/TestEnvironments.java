// 바닐라 TestEnvironmentDefinition 의 setup·teardown.
package org.domi.furnace.server.gametest;

import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.world.GameRules;
import org.domi.furnace.server.world.World;
import org.domi.furnace.server.world.WorldClock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@VanillaPort("net.minecraft.gametest.framework.TestEnvironmentDefinition")
final class TestEnvironments {

    private static final Logger log = LoggerFactory.getLogger("Furnace");

    private TestEnvironments() {}

    static void setup(ServerCore server, World world, TestDefinitions.Environment env) { apply(server, world, env, true); }

    static void teardown(ServerCore server, World world, TestDefinitions.Environment env) { apply(server, world, env, false); }

    private static void apply(ServerCore server, World world, TestDefinitions.Environment env, boolean setup) {
        switch (env) {
            case TestDefinitions.AllOf all -> all.parts().forEach(p -> apply(server, world, p, setup));
            case TestDefinitions.GameRules rules -> {
                var target = server.rulesOf(world);
                rules.values().forEach((name, value) -> {
                    String key = name.startsWith("minecraft:") ? name.substring(10) : name;
                    GameRules.Rule rule = GameRules.RULES.get(key);
                    if (rule == null) throw new IllegalArgumentException("Unknown game rule: " + name);
                    int v = !setup ? rule.defaultValue() : rule.isBoolean() ? (Boolean.parseBoolean(value) ? 1 : 0) : Integer.parseInt(value);
                    target.set(key, v);
                });
            }
            case TestDefinitions.TimeOfDay time -> {
                if (setup) world.clock().setDayTime(time.time());
            }
            case TestDefinitions.Weather weather -> {
                WorldClock clock = world.clock();
                if (!setup) clock.resetWeatherCycle();
                else if (weather.type().equals("clear")) clock.setWeatherParameters(world.dimension(), 100000, 0, false, false);
                else clock.setWeatherParameters(world.dimension(), 0, 100000, true, weather.type().equals("thunder"));
            }
            case TestDefinitions.Functions functions -> {
                String id = setup ? functions.setup() : functions.teardown();
                if (id == null) return;
                var function = server.functions().library().function(ResourceId.parse(id));
                if (function.isPresent()) server.functions().execute(function.get(), CommandSource.console(server).withPermission(2).withSilent().withLevel(world));
                else log.error("Test Batch failed for non-existent function {}", id);
            }
        }
    }
}
