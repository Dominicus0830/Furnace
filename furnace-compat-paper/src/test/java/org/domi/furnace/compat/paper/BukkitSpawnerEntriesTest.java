package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.bukkit.Material;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.block.TrialSpawner;
import org.bukkit.block.spawner.SpawnRule;
import org.bukkit.block.spawner.SpawnerEntry;
import org.bukkit.entity.EntitySnapshot;
import org.bukkit.entity.EntityType;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** BaseSpawner 의 EntitySnapshot·SpawnerEntry 판: 생성기 블록과 시련 생성기가 NBT 로 왕복한다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitSpawnerEntriesTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        org.bukkit.Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        server.tick(3);
    }

    @AfterAll
    void stop() { server.close(); }

    private static EntitySnapshot snap(String id) {
        var tag = new net.minecraft.nbt.CompoundTag();
        tag.putString("id", id);
        return org.bukkit.craftbukkit.entity.CraftEntitySnapshot.create(tag);
    }

    @Test
    void creatureSpawnerRoundTrips() {
        var sp = (CreatureSpawner) Material.SPAWNER.createBlockData().createBlockState();
        assertNull(sp.getSpawnedEntity());
        assertTrue(sp.getPotentialSpawns().isEmpty());
        sp.setSpawnedEntity(snap("minecraft:zombie"));
        assertEquals(EntityType.ZOMBIE, sp.getSpawnedEntity().getEntityType());
        assertEquals(1, sp.getPotentialSpawns().size());
        assertNull(sp.getPotentialSpawns().get(0).getSpawnRule());
        sp.addPotentialSpawn(snap("minecraft:skeleton"), 3, new SpawnRule(0, 7, 2, 15));
        var list = sp.getPotentialSpawns();
        assertEquals(2, list.size());
        assertEquals(3, list.get(1).getSpawnWeight());
        assertEquals(new SpawnRule(0, 7, 2, 15), list.get(1).getSpawnRule());
        sp.setPotentialSpawns(List.of(new SpawnerEntry(snap("minecraft:creeper"), 5, null)));
        assertEquals(EntityType.CREEPER, sp.getPotentialSpawns().get(0).getSnapshot().getEntityType());
        assertThrows(IllegalArgumentException.class, () -> sp.addPotentialSpawn(null, 1, null));
        sp.setSpawnedEntity((EntitySnapshot) null);
        assertNull(sp.getSpawnedEntity());
        assertTrue(sp.getPotentialSpawns().isEmpty());
    }

    @Test
    void trialSpawnerConfigurationRoundTrips() {
        var ts = (TrialSpawner) Material.TRIAL_SPAWNER.createBlockData().createBlockState();
        var cfg = ts.getNormalConfiguration();
        assertNull(cfg.getSpawnedEntity());
        cfg.setSpawnedEntity(snap("minecraft:husk"));
        assertEquals(EntityType.HUSK, cfg.getSpawnedEntity().getEntityType());
        cfg.addPotentialSpawn(snap("minecraft:zombie"), 2, null);
        assertEquals(2, cfg.getPotentialSpawns().size());
        var copy = (TrialSpawner) ((org.bukkit.craftbukkit.block.CraftBlockEntityState) ts).copy();
        assertEquals(2, copy.getNormalConfiguration().getPotentialSpawns().size());
    }
}
