package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.lang.reflect.Proxy;
import java.util.Map;
import org.domi.furnace.api.world.World;
import org.domi.furnace.api.world.WorldSettings;
import org.junit.jupiter.api.Test;
import org.spigotmc.SpigotWorldConfig;

/** SpigotWorldConfig 의 구조물 시드 = 그 월드의 furnace.yml seeds.* 값. Paper 몸통의 구조물 자리 계산이 이 값을 읽는다. */
class SpigotWorldSeedsTest {

    private static SpigotWorldConfig config(Map<String, Integer> seeds) {
        ClassLoader l = SpigotWorldSeedsTest.class.getClassLoader();
        var settings = (WorldSettings) Proxy.newProxyInstance(l, new Class<?>[] {WorldSettings.class}, (p, m, a) -> {
            if (!m.getName().equals("getInt")) throw new UnsupportedOperationException(m.getName());
            return seeds.getOrDefault((String) a[0], -1);
        });
        var world = (World) Proxy.newProxyInstance(l, new Class<?>[] {World.class}, (p, m, a) -> {
            if (!m.getName().equals("settings")) throw new UnsupportedOperationException(m.getName());
            return settings;
        });
        return new SpigotWorldConfig("w", world);
    }

    @Test
    void unsetSeedsKeepTheSpigotDefaults() {
        SpigotWorldConfig c = config(Map.of());
        assertEquals(10387312, c.villageSeed);
        assertEquals(987234911, c.slimeSeed);
        assertNull(c.mineshaftSeed);
        assertNull(c.strongholdSeed);
    }

    @Test
    void configuredSeedsAreSeen() {
        SpigotWorldConfig c = config(Map.of("seeds.village", 5, "seeds.endcity", 0, "seeds.mineshaft", 7, "seeds.stronghold", 9));
        assertEquals(5, c.villageSeed);
        assertEquals(0, c.endCitySeed);
        assertEquals(7, c.mineshaftSeed);
        assertEquals(9L, c.strongholdSeed);
    }
}
