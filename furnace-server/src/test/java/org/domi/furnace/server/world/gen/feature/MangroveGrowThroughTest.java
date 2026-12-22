// 맹그로브의 can_grow_through: 뿌리는 진흙·이끼 양탄자·눈 등을, 줄기는 진흙·이끼 양탄자·맹그로브 원목 등을 뚫고 자란다(목록이 서로 다르다).
package org.domi.furnace.server.world.gen.feature;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.ItemContextExtension;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.ChunkColumn;
import org.domi.furnace.server.world.gen.WorldgenData;
import org.domi.furnace.server.world.gen.carver.WorldgenRandom;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(ItemContextExtension.class)
class MangroveGrowThroughTest {
    private static final BlockRegistry REG = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
    private static final ConfiguredFeature MANGROVE = BiomeFeatureData.load(WorldgenData.load("worldgen/" + GameVersion.RESOURCE_TAG),
            List.of("minecraft:mangrove_swamp"), REG).configuredFeatureById("minecraft:mangrove");

    /** 흙 위 y 60 진흙(뿌리가 뚫고 흙에서 멈춘다), y 61 을 cover 로, y from..to 를 fill 로 채운 땅에서 자란 횟수(씨앗 40개). */
    private static int grown(String cover, String fill, int from, int to) {
        int n = 0;
        for (long seed = 0; seed < 40; seed++) {
            ChunkColumn col = new ChunkColumn(0);
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                for (int y = 50; y <= 59; y++) col.setBlock(x, y, z, REG.defaultStateId("minecraft:dirt"));
                col.setBlock(x, 60, z, REG.defaultStateId("minecraft:mud"));
                col.setBlock(x, 61, z, REG.defaultStateId("minecraft:" + cover));
                for (int y = from; y <= to; y++) col.setBlock(x, y, z, REG.defaultStateId("minecraft:" + fill));
            }
            FeatureWorldView view = new FeatureWorldView(col, 0, 0, new int[ChunkColumn.SECTION_COUNT * 64]);
            WorldgenRandom random = new WorldgenRandom();
            random.setSeed(seed);
            if (MANGROVE.place(view, random, 8, 61, 8)) n++;
        }
        return n;
    }

    @Test
    void rootsGrowThroughTheirOwnTag() {
        assertTrue(grown("air", "air", 62, 61) > 0, "빈 땅에서는 자란다");
        assertTrue(grown("moss_carpet", "air", 62, 61) > 0, "이끼 양탄자");
        assertTrue(grown("snow", "air", 62, 61) > 0, "눈은 뿌리 목록에만 있다");
        assertEquals(0, grown("stone", "air", 62, 61), "돌은 못 뚫는다");
    }

    @Test
    void trunkUsesTheLogTag() {
        // 뿌리는 줄기 밑(offset 1..3)까지라 y 66 위의 칸은 줄기만 지난다
        assertTrue(grown("air", "moss_carpet", 66, 66) > 0, "이끼 양탄자는 줄기 목록에 있다");
        assertEquals(0, grown("air", "stone", 64, 66), "돌은 못 뚫는다");
    }
}
