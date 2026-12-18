package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Paper UnsafeValues 의 serializeItem·deserializeItem·serializeEntity·deserializeEntity·getMaterial(String,int). 기대값은 Paper 1.21.1 jar(javap)의 동작. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class UnsafeSerializeApiTest {

    FurnaceTestServer server;
    TestPlayer tp;
    CraftWorld world;
    BlockPos at;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("Ser");
        server.tick(3);
        var loc = tp.player().location();
        at = new BlockPos((int) Math.floor(loc.x()) + 3, (int) Math.floor(loc.y()) + 1, (int) Math.floor(loc.z()) + 3);
        world = (CraftWorld) Compat.player(tp.player()).getWorld();
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void itemRoundTripKeepsTypeAmountAndName() {
        ItemStack in = new ItemStack(Material.DIAMOND_SWORD, 1);
        ItemMeta meta = in.getItemMeta();
        meta.setDisplayName("Hello");
        in.setItemMeta(meta);
        byte[] bytes = Bukkit.getUnsafe().serializeItem(in);
        ItemStack out = Bukkit.getUnsafe().deserializeItem(bytes);
        assertEquals(Material.DIAMOND_SWORD, out.getType());
        assertEquals(1, out.getAmount());
        assertEquals("Hello", out.getItemMeta().getDisplayName());
        assertEquals(in, out);
        assertThrows(IllegalArgumentException.class, () -> Bukkit.getUnsafe().serializeItem(new ItemStack(Material.AIR)));
        assertThrows(IllegalArgumentException.class, () -> Bukkit.getUnsafe().deserializeItem(new byte[0]));
    }

    @Test
    void entityRoundTripGivesAFreshEntityUnlessUuidIsKept() {
        server.onRegion(at, () -> {
            Location l = new Location(world, at.x() + 0.5, at.y(), at.z() + 0.5);
            org.bukkit.entity.Entity pig = world.spawnEntity(l, org.bukkit.entity.EntityType.PIG);
            byte[] bytes = Bukkit.getUnsafe().serializeEntity(pig);
            org.bukkit.entity.Entity copy = Bukkit.getUnsafe().deserializeEntity(bytes, world);
            assertEquals(org.bukkit.entity.EntityType.PIG, copy.getType());
            assertNotEquals(pig.getUniqueId(), copy.getUniqueId());
            org.bukkit.entity.Entity same = Bukkit.getUnsafe().deserializeEntity(bytes, world, true);
            assertEquals(pig.getUniqueId(), same.getUniqueId());
            pig.remove();
            return null;
        });
    }

    @Test
    void getMaterialUsesTheCurrentTableAndRejectsNewerVersions() {
        int current = Bukkit.getUnsafe().getDataVersion();
        assertEquals(Material.STONE, Bukkit.getUnsafe().getMaterial("STONE", current));
        assertThrows(IllegalArgumentException.class, () -> Bukkit.getUnsafe().getMaterial("STONE", current + 1));
        // 1.20.1(3465) 의 grass 는 1.20.3 부터 short_grass 다(Paper 는 데이터 픽서로 올린다)
        assertEquals(Material.SHORT_GRASS, Bukkit.getUnsafe().getMaterial("GRASS", 3465));
    }

    @Test
    void biomeKeyReadsAndWritesByKeyAndRejectsUnknownKeys() {
        server.onRegion(at, () -> {
            var u = Bukkit.getUnsafe();
            // 읽기는 바이옴 관리자가 흔든 값이라(Paper 도 같다) 둘레 칸을 모두 바꿔 흔들려도 같은 바이옴이 되게 한다
            for (int dx = -8; dx <= 8; dx += 4) for (int dy = -8; dy <= 8; dy += 4) for (int dz = -8; dz <= 8; dz += 4)
                u.setBiomeKey(world, at.x() + dx, at.y() + dy, at.z() + dz, org.bukkit.NamespacedKey.minecraft("desert"));
            // 쓴 값은 그 칸에 그대로 남고, 읽는 값은 흔든 바이옴(getComputedBiome)과 같다 — 흔들림이 이웃 청크로 넘어가도 안 흔들리는 검사
            assertEquals(org.bukkit.block.Biome.DESERT, world.getBiome(at.x(), at.y(), at.z()));
            assertEquals(world.getComputedBiome(at.x(), at.y(), at.z()).getKey(), u.getBiomeKey(world, at.x(), at.y(), at.z()));
            IllegalStateException e = assertThrows(IllegalStateException.class,
                    () -> u.setBiomeKey(world, at.x(), at.y(), at.z(), new org.bukkit.NamespacedKey("nope", "nothing")));
            assertEquals("Missing key in ResourceKey[minecraft:root / minecraft:worldgen/biome]: ResourceKey[minecraft:worldgen/biome / nope:nothing]", e.getMessage());
            return null;
        });
    }

    @Test
    void creativeCategoryTagsAndVersionFetcherFollowPaper() {
        var unsafe = Bukkit.getUnsafe();
        assertEquals(org.bukkit.inventory.CreativeCategory.BUILDING_BLOCKS, unsafe.getCreativeCategory(Material.STONE));
        assertEquals(null, unsafe.getCreativeCategory(Material.WATER));
        var fluids = io.papermc.paper.registry.tag.TagKey.create(io.papermc.paper.registry.RegistryKey.FLUID, net.kyori.adventure.key.Key.key("minecraft:water"));
        var tag = unsafe.getTag(fluids);
        assertEquals(fluids, tag.tagKey());
        assertEquals(true, tag.values().stream().anyMatch(v -> v.key().asString().equals("minecraft:flowing_water")));
        var missing = io.papermc.paper.registry.tag.TagKey.create(io.papermc.paper.registry.RegistryKey.ENTITY_TYPE, net.kyori.adventure.key.Key.key("furnace:nope"));
        assertEquals(null, unsafe.getTag(missing));
        var blocks = io.papermc.paper.registry.tag.TagKey.create(io.papermc.paper.registry.RegistryKey.BLOCK, net.kyori.adventure.key.Key.key("minecraft:logs"));
        assertThrows(UnsupportedOperationException.class, () -> unsafe.getTag(blocks));
        assertEquals(-1L, unsafe.getVersionFetcher().getCacheTime());
    }

    @Test
    void spawnEggColorsComeFromTheVanillaEggTable() {
        var unsafe = Bukkit.getUnsafe();
        assertEquals(org.bukkit.Color.fromRGB(56063), unsafe.getSpawnEggLayerColor(org.bukkit.entity.EntityType.ALLAY, 0));
        assertEquals(org.bukkit.Color.fromRGB(44543), unsafe.getSpawnEggLayerColor(org.bukkit.entity.EntityType.ALLAY, 1));
        assertEquals(null, unsafe.getSpawnEggLayerColor(org.bukkit.entity.EntityType.ARROW, 0));
    }

    @Test
    void internalPotionDataMirrorsThePotionType() {
        var data = Bukkit.getUnsafe().getInternalPotionData(org.bukkit.NamespacedKey.minecraft("strong_swiftness"));
        assertEquals(org.bukkit.potion.PotionEffectType.SPEED, data.getEffectType());
        assertEquals(1, data.getPotionEffects().size());
        assertEquals(1, data.getPotionEffects().get(0).getAmplifier());
        assertThrows(java.util.NoSuchElementException.class, () -> Bukkit.getUnsafe().getInternalPotionData(org.bukkit.NamespacedKey.minecraft("nope")));
    }
}
