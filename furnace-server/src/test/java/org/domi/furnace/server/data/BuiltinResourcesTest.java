package org.domi.furnace.server.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.domi.furnace.api.GameVersion;
import org.junit.jupiter.api.Test;

class BuiltinResourcesTest {

    private static final String W = "worldgen/" + GameVersion.RESOURCE_TAG + "/";

    @Test
    void mapsBundledNamesToVanillaJarPaths() {
        assertEquals("data/minecraft/structures/igloo/top.nbt", BuiltinResources.vanillaPath(W + "structure/igloo/top.nbt"));
        assertEquals("data/minecraft/worldgen/biome/plains.json", BuiltinResources.vanillaPath(W + "worldgen/biome/plains.json"));
        assertEquals("data/minecraft/worldgen/noise_settings/end.json", BuiltinResources.vanillaPath(W + "noise_settings/end.json"));
        assertEquals("data/minecraft/tags/worldgen/biome/is_end.json", BuiltinResources.vanillaPath(W + "tags/worldgen/biome/is_end.json"));
        assertEquals("data/minecraft/structures", BuiltinResources.vanillaPath(W + "structure"));
        assertEquals("assets/minecraft/lang/en_us.json", BuiltinResources.vanillaPath("lang/en_us.json"));
    }

    @Test
    void furnaceTablesStayBundled() {
        assertNull(BuiltinResources.vanillaPath(W + "block_tags.txt"));
        assertNull(BuiltinResources.vanillaPath(W + "biome_parameters.json"));
        assertNull(BuiltinResources.vanillaPath("blocks/" + GameVersion.RESOURCE_TAG + ".txt"));
    }
}
