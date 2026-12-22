// 데이터 팩 구조물이 쓰는 시작 높이 종류(바닐라 heightproviders) — 범위와 난수 소비 횟수.
package org.domi.furnace.server.world.gen.carver;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

class HeightProviderTest {

    private static HeightProvider of(String json) { return HeightProvider.fromJson(JsonParser.parseString(json).getAsJsonObject()); }

    private static int sample(String json, LegacyRandom r) { return of(json).sample(r, -64, 384); }

    private static final String RANGE = "\"min_inclusive\":{\"above_bottom\":10},\"max_inclusive\":{\"absolute\":0}";   // -54..0

    @Test
    void constantTakesNoRandom() {
        LegacyRandom r = new LegacyRandom(7), same = new LegacyRandom(7);
        assertEquals(30, sample("{\"absolute\":30}", r));
        assertEquals(319 - 5, sample("{\"type\":\"minecraft:constant\",\"value\":{\"below_top\":5}}", r));
        assertEquals(same.nextLong(), r.nextLong());
    }

    /** 식을 난수 호출 그대로 풀어 견준다(net.minecraft.world.level.levelgen.heightproviders). */
    @Test
    void rangesFollowVanillaDraws() {
        for (long seed = 0; seed < 200; seed++) {
            LegacyRandom r = new LegacyRandom(seed);
            assertEquals(-54 + r.nextInt(55), sample("{\"type\":\"uniform\"," + RANGE + "}", new LegacyRandom(seed)));
            r = new LegacyRandom(seed);
            assertEquals(-54 + r.nextInt(r.nextInt(55 - 8) + 8), sample("{\"type\":\"minecraft:biased_to_bottom\",\"inner\":8," + RANGE + "}", new LegacyRandom(seed)));
            r = new LegacyRandom(seed);
            int top = r.nextInt(54 - 8 + 1) - 54 + 8, mid = r.nextInt(top - 1 + 54 + 1) - 54;
            assertEquals(r.nextInt(mid - 1 + 8 + 54 + 1) - 54, sample("{\"type\":\"minecraft:very_biased_to_bottom\",\"inner\":8," + RANGE + "}", new LegacyRandom(seed)));
            r = new LegacyRandom(seed);
            assertEquals(-54 + r.nextInt(54 - 17 + 1) + r.nextInt(17 + 1), sample("{\"type\":\"minecraft:trapezoid\",\"plateau\":20," + RANGE + "}", new LegacyRandom(seed)));
            r = new LegacyRandom(seed);
            int w = r.nextInt(4);
            assertEquals(w < 1 ? 5 : -54 + r.nextInt(55), sample("{\"type\":\"minecraft:weighted_list\",\"distribution\":[{\"weight\":1,\"data\":{\"absolute\":5}},"
                    + "{\"weight\":3,\"data\":{\"type\":\"minecraft:uniform\"," + RANGE + "}}]}", new LegacyRandom(seed)));
        }
    }

    @Test
    void badDefinitionsAreRejectedWhenRead() {
        assertThrows(IllegalArgumentException.class, () -> of("{\"type\":\"minecraft:nope\"}"));
        assertThrows(IllegalArgumentException.class, () -> of("{\"type\":\"minecraft:uniform\",\"min_inclusive\":{\"absolute\":1}}"));
        assertThrows(IllegalArgumentException.class, () -> of("{\"somewhere\":3}"));
    }
}
