// furnace.yml growth·block-changes: 비율만큼 무작위 틱이 돌고, 정하지 않은 블록과 아무것도 정하지 않은 서버는 난수 차례까지 그대로다.
package org.domi.furnace.server.block;

import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.config.game.GameTest;
import org.domi.furnace.server.config.game.GameValues;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class RandomTickRatesTest {

    @BeforeAll
    static void install() {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static final Blocks B = Blocks.get();
    private static final int CANE = B.defaultState("minecraft:sugar_cane"), LEAVES = B.defaultState("minecraft:oak_leaves");

    private static final class Field extends BlockPlacementTest.TestLevel {
        GameValues game = GameValues.DEFAULT;

        @Override public GameValues game() { return game; }
    }

    /** 짝수 층은 사탕수수(위는 공기), y 8 부터는 이어지지 않은 잎. */
    private static Field field(String yaml) {
        var level = new Field();
        if (yaml != null) level.game = GameTest.values(yaml);
        for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
            if (y >= 8) level.setBlock(new Pos(x, y, z), LEAVES, 2 | 16);
            else if ((y & 1) == 0) level.setBlock(new Pos(x, y, z), CANE, 2 | 16);
        }
        level.randomTickSections(level.chunk(0, 0), 0, 0, 8192);   // 칸마다 평균 두 번
        return level;
    }

    /** 사탕수수가 자란 걸음의 합. */
    private static int growth(Field level) {
        int sum = 0;
        for (int x = 0; x < 16; x++) for (int y = 0; y < 8; y += 2) for (int z = 0; z < 16; z++) {
            int st = level.getBlockState(new Pos(x, y, z));
            if (B.blockOf(st) == B.blockOf(CANE)) sum += st - CANE;   // age 는 상태가 차례로 놓인다
        }
        return sum;
    }

    private static int leaves(Field level) {
        int n = 0;
        for (int x = 0; x < 16; x++) for (int y = 8; y < 16; y++) for (int z = 0; z < 16; z++) if (level.getBlockState(new Pos(x, y, z)) == LEAVES) n++;
        return n;
    }

    @Test
    void speedScalesGrowth() {
        int vanilla = growth(field(null));   // 1024 칸 × 2 번
        assertEquals(2048, vanilla, 250);
        assertEquals(6144, growth(field("growth: {speed-percent: 300}\n")), 750);
        assertEquals(1024, growth(field("growth: {speed-percent: 50}\n")), 200);
        assertEquals(0, growth(field("growth: {by-block: {sugar_cane: {speed-percent: 0}}}\n")));
        assertEquals(2048, growth(field("growth: {by-block: {wheat: {speed-percent: 0}}}\n")), 250, "다른 작물만 정하면 그대로");
        assertEquals(2048, growth(field("growth: {enabled: false, speed-percent: 0}\n")), 250, "꺼진 묶음");
    }

    @Test
    void blockChangesAreSeparateFromGrowth() {
        assertEquals(2048 * Math.exp(-2), leaves(field(null)), 120);
        var stopped = field("block-changes: {by-block: {'*_leaves': {speed-percent: 0}}}\n");
        assertEquals(2048, leaves(stopped), "잎은 사라지지 않는다");
        assertEquals(2048, growth(stopped), 250);
        assertEquals(2048 * Math.exp(-2), leaves(field("growth: {speed-percent: 0}\n")), 120, "성장만 멈춰도 잎은 사라진다");
    }

    @Test
    void defaultsKeepVanillaRandomOrder() {
        assertFalse(RandomTickRates.scaled(GameValues.DEFAULT));
        assertFalse(RandomTickRates.scaled(GameTest.values("growth: {speed-percent: 100}\n")));
        assertTrue(RandomTickRates.scaled(GameTest.values("growth: {by-block: {wheat: {speed-percent: 150}}}\n")));
    }

    @Test
    void everyRandomTickingBlockIsInOneList() {
        assertTrue(RandomTickRates.plants().containsAll(java.util.List.of("minecraft:wheat", "minecraft:carrots", "minecraft:potatoes", "minecraft:beetroots",
                "minecraft:melon_stem", "minecraft:pumpkin_stem", "minecraft:nether_wart", "minecraft:cocoa", "minecraft:sugar_cane", "minecraft:cactus", "minecraft:bamboo",
                "minecraft:bamboo_sapling", "minecraft:oak_sapling", "minecraft:mangrove_propagule", "minecraft:vine", "minecraft:kelp", "minecraft:twisting_vines",
                "minecraft:weeping_vines", "minecraft:cave_vines", "minecraft:sweet_berry_bush", "minecraft:chorus_flower", "minecraft:red_mushroom", "minecraft:pitcher_crop",
                "minecraft:torchflower_crop")), "빠진 식물: " + RandomTickRates.plants());
        assertTrue(RandomTickRates.changes().containsAll(java.util.List.of("minecraft:grass_block", "minecraft:mycelium", "minecraft:ice", "minecraft:snow", "minecraft:oak_leaves",
                "minecraft:turtle_egg", "minecraft:farmland", "minecraft:lava", "minecraft:copper_block", "minecraft:nether_portal", "minecraft:budding_amethyst",
                "minecraft:pointed_dripstone", "minecraft:redstone_ore")), "빠진 블록: " + RandomTickRates.changes());
    }
}
