package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import org.bukkit.Material;
import org.bukkit.craftbukkit.generator.OldCraftChunkData;
import org.bukkit.craftbukkit.legacy.CraftLegacy;
import org.bukkit.craftbukkit.tag.CraftBlockTag;
import org.bukkit.material.MaterialData;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 1.20.1 블록·옛 이름·태그 쪽에서 새로 채운 Paper 멤버. 옛 이름 기대값은 바닐라의 1.13 이전 데이터 값(양털 색 14 = 빨강 등). */
class NmsBlockAreaGapsTest {

    private static FurnaceTestServer server;

    @BeforeAll
    static void start() { server = FurnaceTestServer.builder().start(); }

    @AfterAll
    static void stop() { server.close(); }

    @Test
    void legacyDataToNmsStateAndItem() {
        assertEquals(Blocks.RED_WOOL.defaultBlockState(), CraftLegacy.fromLegacyData(Material.LEGACY_WOOL, (byte) 14));
        assertEquals(Blocks.GRANITE.defaultBlockState(), CraftLegacy.fromLegacyData(Material.LEGACY_STONE, (byte) 1));
        assertEquals(Items.RED_WOOL, CraftLegacy.fromLegacyData(Material.LEGACY_WOOL, (short) 14));
        assertEquals(Items.AIR, CraftLegacy.fromLegacyData(Material.LEGACY_AIR, (short) 0));
        assertThrows(IllegalArgumentException.class, () -> CraftLegacy.fromLegacyData(Material.STONE, (byte) 0));
    }

    @Test
    void nmsStateToLegacy() {
        assertEquals(new MaterialData(Material.LEGACY_WOOL, (byte) 14), CraftLegacy.toLegacy(Blocks.RED_WOOL.defaultBlockState()));
        assertEquals(Material.LEGACY_STONE, CraftLegacy.toLegacyMaterial(Blocks.GRANITE.defaultBlockState()));
        assertEquals((byte) 1, CraftLegacy.toLegacyData(Blocks.GRANITE.defaultBlockState()));
    }

    /** 뽑은 표와 Block#getData 의 옛 값 표(따로 뽑은 것)가 모든 상태에서 같다. */
    @Test
    void legacyDataMatchesBlockDataTable() {
        for (var block : BuiltInRegistries.BLOCK) {
            var state = block.defaultBlockState();
            MaterialData legacy = CraftLegacy.toLegacy(state);
            if (legacy.getItemType() == Material.LEGACY_AIR) continue;
            assertEquals(org.domi.furnace.compat.paper.LegacyBlockData.of(org.bukkit.craftbukkit.block.data.CraftBlockData.fromData(state).getAsString()),
                    legacy.getData(), state.toString());
        }
    }

    @Test
    void tagFromNmsKey() {
        var tag = new CraftBlockTag(BuiltInRegistries.BLOCK, TagKey.create(Registries.BLOCK, ResourceLocation.parse("minecraft:wool")));
        assertTrue(tag.isTagged(Material.RED_WOOL));
        assertEquals(16, tag.getValues().size());
    }

    @Test
    void oldChunkDataKeepsNmsSections() {
        var biomes = net.minecraft.core.RegistryAccess.SERVER.registryOrThrow(Registries.BIOME);
        var data = new OldCraftChunkData(-64, 320, biomes);
        data.setBlock(1, 70, 2, Blocks.GLOWSTONE.defaultBlockState());
        data.setBlock(3, 70, 2, Blocks.CHEST.defaultBlockState());
        assertEquals(Material.GLOWSTONE, data.getType(1, 70, 2));
        assertEquals(List.of(new BlockPos(1, 70, 2)), List.copyOf(data.getLights()));
        data.setRegion(0, -64, 0, 16, -63, 16, Material.STONE);
        assertEquals(Blocks.STONE.defaultBlockState(), data.getTypeId(15, -64, 15));
        assertNotNull(data.getBlockData(0, -64, 0));
    }
}
