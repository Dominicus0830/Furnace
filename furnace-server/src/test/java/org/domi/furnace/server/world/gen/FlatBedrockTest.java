// furnace.yml world-generation.flat-bedrock: 바닥은 맨 아래 한 층, 네더 천장은 맨 위 한 층만 기반암이고 다른 블록은 그대로다.
package org.domi.furnace.server.world.gen;

import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.server.world.ChunkColumn;
import org.junit.jupiter.api.Test;

class FlatBedrockTest {
    private static final int BEDROCK = NoiseWorldSourceBaseColumnTest.id("minecraft:bedrock");

    private static NoiseWorldSource source(boolean nether) {
        var b = NoiseWorldSourceBaseColumnTest.BLOCKS;
        var r = NoiseWorldSourceBaseColumnTest.REGISTRIES;
        return nether ? NoiseWorldSource.nether(12345L, b, r) : NoiseWorldSource.overworld(42L, b, r);
    }

    private static void check(boolean nether, int floor, int roof) {
        NoiseWorldSource rough = source(nether), flat = source(nether);
        boolean[] on = {true};
        flat.surfaceSystem().flatBedrock(() -> on[0]);
        ChunkColumn a = rough.generate(3, 5), b = flat.generate(3, 5);
        int removed = 0;
        for (int y = a.minY(); y <= a.maxY(); y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            int was = a.getBlock(x, y, z), now = b.getBlock(x, y, z);
            boolean want = y == floor || y == roof;
            assertEquals(want, now == BEDROCK, "y " + y);
            if (was != now) {
                assertEquals(BEDROCK, was, "기반암이 아닌 블록은 그대로다 y " + y);
                removed++;
            }
        }
        assertTrue(removed > 200, "평소에는 들쭉날쭉하다: " + removed);
        on[0] = false;
        ChunkColumn c = flat.generate(4, 5), d = rough.generate(4, 5);
        for (int y = c.minY(); y <= c.maxY(); y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) assertEquals(d.getBlock(x, y, z), c.getBlock(x, y, z));
    }

    @Test
    void overworldFloor() { check(false, -64, Integer.MIN_VALUE); }

    @Test
    void netherFloorAndRoof() { check(true, 0, 127); }
}
