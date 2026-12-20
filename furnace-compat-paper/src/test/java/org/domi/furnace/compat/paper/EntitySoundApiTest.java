package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.EquipmentSlot;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** LivingEntity 소리 getter. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EntitySoundApiTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("McSnd");
        server.tick(3);
        var loc = tp.player().location();
        origin = new BlockPos((int) Math.floor(loc.x()), -20, (int) Math.floor(loc.z()));
        server.loadChunk(origin.chunkX(), origin.chunkZ());
        world = Compat.world(server.overworld());
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T owner(Supplier<T> task) { return server.onRegion(origin, task); }

    @Test
    void soundGettersFollowVanillaTables() {
        var zombie = (LivingEntity) owner(() -> world.spawnEntity(new Location(world, origin.x() + 9.5, origin.y(), origin.z() + 0.5), EntityType.ZOMBIE));
        owner(() -> {
            assertEquals(org.bukkit.Sound.ENTITY_ZOMBIE_HURT, zombie.getHurtSound());
            assertEquals(org.bukkit.Sound.ENTITY_ZOMBIE_DEATH, zombie.getDeathSound());
            assertEquals(org.bukkit.Sound.ENTITY_HOSTILE_SMALL_FALL, zombie.getFallDamageSound(4));      // 4 칸까지 작은 소리
            assertEquals(org.bukkit.Sound.ENTITY_HOSTILE_BIG_FALL, zombie.getFallDamageSound(5));
            assertEquals(org.bukkit.Sound.ENTITY_HOSTILE_SMALL_FALL, zombie.getFallDamageSoundSmall());
            assertEquals(org.bukkit.Sound.ENTITY_HOSTILE_BIG_FALL, zombie.getFallDamageSoundBig());
            return null;
        });
        var p = Compat.player(tp.player());
        assertEquals(org.bukkit.Sound.ENTITY_PLAYER_HURT, p.getHurtSound());
        assertEquals(org.bukkit.Sound.ENTITY_PLAYER_DEATH, p.getDeathSound());
        assertEquals(org.bukkit.Sound.ENTITY_PLAYER_BIG_FALL, p.getFallDamageSound(10));
    }
}
