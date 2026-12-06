package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Mob;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** Paper 1.21.1 Mob(인식·공격 자세·손·바라보기·경험치)·Ageable(나이·고정·번식). 몸통은 Paper CraftMob·CraftAgeable·CraftZombie 와 같다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitMobAgeableTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("Mobs");
        server.tick(3);
        var loc = tp.player().location();
        origin = new BlockPos((int) Math.floor(loc.x()) + 3, -50, (int) Math.floor(loc.z()));
        server.loadChunk(origin.chunkX(), origin.chunkZ());
        world = Compat.world(server.overworld());
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T owner(Supplier<T> task) { return server.onRegion(origin, task); }

    <T extends org.bukkit.entity.Entity> T spawn(EntityType type, Class<T> as) {
        return owner(() -> as.cast(world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), type)));
    }

    void remove(org.bukkit.entity.Entity e) { owner(() -> { e.remove(); return null; }); }

    @Test
    void mobFlagsAndLook() {
        Mob m = spawn(EntityType.SKELETON, Mob.class);
        try {
            owner(() -> {
                assertTrue(m.isAware());
                m.setAware(false);
                assertFalse(m.isAware());
                m.setAggressive(true);
                assertTrue(m.isAggressive());
                boolean left = m.isLeftHanded();
                m.setLeftHanded(!left);
                assertEquals(!left, m.isLeftHanded());
                assertEquals(10, m.getHeadRotationSpeed(), "바닐라 Mob 기본 고개 속도");
                assertEquals(40, m.getMaxHeadPitch());
                int xp = m.getPossibleExperienceReward();
                assertTrue(xp >= 5 && xp <= 8, "스켈레톤 5 + 활 덤 1~3: " + xp);
                m.isInDaylight();
                var far = new Location(world, origin.x() + 10.5, origin.y() + 1, origin.z() + 0.5);
                m.lookAt(far);
                m.lookAt(far.getX(), far.getY(), far.getZ(), 30, 30);
                m.lookAt(Compat.player(tp.player()));
                var npe = assertThrows(NullPointerException.class, () -> m.lookAt((Location) null));
                assertEquals("location cannot be null", npe.getMessage());
                var iae = assertThrows(IllegalArgumentException.class, () -> m.lookAt(new Location(null, 0, 0, 0)));
                assertEquals("location in a different world", iae.getMessage());
                m.setAware(true);
                return null;
            });
        } finally {
            remove(m);
        }
    }

    @Test
    void unawareMobStillFalls() {
        Mob m = owner(() -> (Mob) world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y() + 6, origin.z() + 0.5), EntityType.SKELETON));
        try {
            owner(() -> { m.setAware(false); return null; });
            double y = owner(() -> m.getLocation().getY());
            for (int i = 0; i < 40 && owner(() -> m.getLocation().getY()) == y; i++) server.tick();
            assertTrue(owner(() -> m.getLocation().getY()) < y, "Paper: aware 거짓이어도 중력·움직임은 돈다(AI 만 건너뜀)");
            assertFalse(owner(m::isAware));
        } finally {
            remove(m);
        }
    }

    @Test
    void ageBreedAndLock() {
        Ageable cow = spawn(EntityType.COW, Ageable.class);
        try {
            owner(() -> {
                assertEquals(0, cow.getAge());
                assertTrue(cow.isAdult());
                assertTrue(cow.canBreed());
                cow.setBreed(false);
                assertEquals(6000, cow.getAge());
                cow.setBreed(true);
                assertEquals(0, cow.getAge());
                cow.setBaby();
                assertEquals(-24000, cow.getAge());
                assertFalse(cow.isAdult());
                cow.setBaby();
                assertEquals(-24000, cow.getAge(), "이미 아기면 그대로");
                cow.setAgeLock(true);
                assertTrue(cow.getAgeLock());
                return null;
            });
            for (int i = 0; i < 5; i++) server.tick();
            assertEquals(-24000, owner(cow::getAge), "고정되면 자라지 않는다");
            owner(() -> { cow.setAgeLock(false); return null; });
            for (int i = 0; i < 20 && owner(cow::getAge) == -24000; i++) server.tick();
            assertTrue(owner(cow::getAge) > -24000, "풀면 다시 자란다");
            owner(() -> {
                cow.setAdult();
                assertEquals(0, cow.getAge());
                return null;
            });
        } finally {
            remove(cow);
        }
    }

    @Test
    void zombieAgeIsTheBabyFlag() {
        Ageable z = spawn(EntityType.ZOMBIE, Ageable.class);
        try {
            owner(() -> {
                z.setAdult();
                assertEquals(0, z.getAge());
                z.setBaby();
                assertEquals(-1, z.getAge());
                assertFalse(z.isAdult());
                assertFalse(z.canBreed());
                z.setAgeLock(true);
                assertFalse(z.getAgeLock(), "Paper CraftZombie 는 나이 고정이 없다");
                z.setAge(5);
                assertTrue(z.isAdult());
                return null;
            });
        } finally {
            remove(z);
        }
    }

    @Test
    void animalsLoveAndBreedItems() {
        org.bukkit.entity.Animals cow = spawn(EntityType.COW, org.bukkit.entity.Animals.class);
        try {
            owner(() -> {
                assertFalse(cow.isLoveMode());
                assertTrue(cow.isBreedItem(org.bukkit.Material.WHEAT));
                assertFalse(cow.isBreedItem(org.bukkit.Material.CARROT));
                cow.setLoveModeTicks(100);
                assertTrue(cow.isLoveMode());
                assertEquals(100, cow.getLoveModeTicks());
                var id = java.util.UUID.randomUUID();
                cow.setBreedCause(id);
                assertEquals(id, cow.getBreedCause());
                var e = assertThrows(IllegalArgumentException.class, () -> cow.setLoveModeTicks(-1));
                assertEquals("Love mode ticks must be positive or 0", e.getMessage());
                return null;
            });
        } finally {
            remove(cow);
        }
    }

    @Test
    void tameableOwner() {
        org.bukkit.entity.Tameable wolf = spawn(EntityType.WOLF, org.bukkit.entity.Tameable.class);
        org.bukkit.entity.Tameable horse = spawn(EntityType.HORSE, org.bukkit.entity.Tameable.class);
        try {
            var p = Compat.player(tp.player());
            owner(() -> {
                assertFalse(wolf.isTamed());
                assertNull(wolf.getOwner());
                wolf.setOwner(p);
                assertTrue(wolf.isTamed());
                assertEquals(p.getUniqueId(), wolf.getOwnerUniqueId());
                assertSame(p, wolf.getOwner(), "접속한 주인은 그 플레이어");
                wolf.setTamed(false);
                assertNull(wolf.getOwnerUniqueId(), "길들이는 동물은 길들임을 풀면 주인도 지운다");
                horse.setOwner(p);
                assertTrue(horse.isTamed());
                assertEquals(p.getUniqueId(), horse.getOwnerUniqueId());
                assertEquals(p.getUniqueId(), ((org.bukkit.OfflinePlayer) horse.getOwner()).getUniqueId());
                horse.setTamed(false);
                assertEquals(p.getUniqueId(), horse.getOwnerUniqueId(), "말은 주인을 남긴다");
                return null;
            });
        } finally {
            remove(wolf);
            remove(horse);
        }
    }
}
