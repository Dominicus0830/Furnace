package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** Paper 1.21.1 Attributable·AttributeInstance: 몹·플레이어 속성 읽기·기본값·수정자(같은 id 두 번이면 IAE), 없는 속성은 null, 옛 UUID 표. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitAttributeInstanceTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("Attr");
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
    void mobAttributes() {
        LivingEntity z = (LivingEntity) owner(() -> world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), EntityType.ZOMBIE));
        try {
            owner(() -> {
                AttributeInstance hp = z.getAttribute(Attribute.GENERIC_MAX_HEALTH);
                assertNotNull(hp);
                assertEquals(Attribute.GENERIC_MAX_HEALTH, hp.getAttribute());
                assertEquals(20.0, hp.getBaseValue());
                assertEquals(20.0, hp.getDefaultValue());
                assertNull(z.getAttribute(Attribute.GENERIC_FLYING_SPEED), "좀비는 비행 속도가 없다");

                AttributeModifier m = new AttributeModifier(NamespacedKey.fromString("test:boost"), 10, AttributeModifier.Operation.ADD_NUMBER);
                hp.addModifier(m);
                assertEquals(30.0, hp.getValue());
                assertThrows(IllegalArgumentException.class, () -> hp.addModifier(m), "같은 id 두 번");
                assertEquals(m.getKey(), hp.getModifier(NamespacedKey.fromString("test:boost")).getKey());
                assertTrue(hp.getModifiers().stream().anyMatch(x -> x.getKey().equals(m.getKey())));
                hp.removeModifier(m);
                assertNull(hp.getModifier(NamespacedKey.fromString("test:boost")));
                hp.setBaseValue(12);
                assertEquals(12.0, hp.getValue());

                z.registerAttribute(Attribute.GENERIC_FLYING_SPEED);
                assertNotNull(z.getAttribute(Attribute.GENERIC_FLYING_SPEED));
                return null;
            });
        } finally {
            owner(() -> { z.remove(); return null; });
        }
    }

    @Test
    void playerAttributes() {
        Player p = Compat.player(tp.player());
        AttributeInstance speed = p.getAttribute(Attribute.GENERIC_MOVEMENT_SPEED);
        assertNotNull(speed);
        assertEquals((double) 0.1F, speed.getBaseValue(), "바닐라 플레이어 이동 속도 기본값은 float 0.1F");
    }

    @Test
    void legacyUuidsMapLikePaper() {
        assertEquals(NamespacedKey.minecraft("effect.speed"),
                BukkitAttributes.uuidToKey(UUID.fromString("91aeaa56-376b-4498-935b-2f7f68070635")));
        UUID other = UUID.randomUUID();
        assertEquals(NamespacedKey.minecraft(other.toString()), BukkitAttributes.uuidToKey(other));
    }
}
