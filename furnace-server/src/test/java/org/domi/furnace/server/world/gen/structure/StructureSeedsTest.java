// furnace.yml seeds.*(Spigot seed-*): 정하지 않으면 데이터 팩 값 그대로, 정하면 그 세트의 솔트만 바뀐다.
package org.domi.furnace.server.world.gen.structure;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Set;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.config.game.GameFixtures;
import org.domi.furnace.server.config.game.GameValues;
import org.domi.furnace.server.world.BlockRegistry;
import org.junit.jupiter.api.Test;

class StructureSeedsTest {

    private static final BlockRegistry BLOCKS = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
    private static final long SEED = 4242L;

    private static StructureEngine engine(GameValues values) {
        StructureEngine e = new StructureEngine(BLOCKS, SEED, Set.of());
        e.seeds(values);
        return e;
    }

    private static StructureRegistry.SetDef set(StructureEngine e, String id) { return e.registry().sets().get("minecraft:" + id); }

    private static String chunks(StructureEngine e) {
        StringBuilder out = new StringBuilder();
        for (int x = -200; x < 200; x++) {
            for (int z = -200; z < 200; z++) {
                if (e.isStructureChunk(set(e, "villages"), x, z)) out.append(x).append(',').append(z).append(' ');
            }
        }
        return out.toString();
    }

    @Test
    void defaultValuesKeepThePackSalts() {
        StructureEngine plain = new StructureEngine(BLOCKS, SEED, Set.of()), seeded = engine(GameValues.DEFAULT);
        assertSame(set(seeded, "villages"), seeded.registry().original("minecraft:villages"));
        assertEquals(set(plain, "villages").spread(), set(seeded, "villages").spread());
        assertEquals(chunks(plain), chunks(seeded));
    }

    @Test
    void configuredSeedMovesOnlyThatStructure() {
        StructureEngine plain = engine(GameValues.DEFAULT),
                seeded = engine(GameFixtures.values("seeds:\n  village: 12345\n  mineshaft: 7\n  buriedtreasure: 9\n"));
        assertEquals(12345, set(seeded, "villages").spread().salt());
        assertEquals(10387312, seeded.registry().original("minecraft:villages").spread().salt(), "배제 구역은 원래 것을 본다");
        assertEquals(set(plain, "igloos").spread(), set(seeded, "igloos").spread());
        assertEquals(FrequencyReductionMethod.SALTED_LEGACY_TYPE_3, set(seeded, "mineshafts").spread().frequencyReductionMethod());
        assertEquals(FrequencyReductionMethod.SALTED_LEGACY_TYPE_2, set(seeded, "buried_treasures").spread().frequencyReductionMethod());
        assertNotEquals(chunks(plain), chunks(seeded));
    }

    @Test
    void saltedBuriedTreasureWithTheVanillaSaltMatchesVanilla() {
        for (int x = 0; x < 300; x++) {
            assertEquals(FrequencyReductionMethod.LEGACY_TYPE_2.shouldGenerate(SEED, 0, x, -x, 0.01F),
                    FrequencyReductionMethod.SALTED_LEGACY_TYPE_2.shouldGenerate(SEED, 10387320, x, -x, 0.01F));
        }
    }
}
