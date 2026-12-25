package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.entity.EntityType;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Paper CraftWorld#spawn(위치, 클래스): 모든 소환 가능한 종류, 묶음 형, 넣기 전 function, randomizeData. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitWorldSpawnClassTest {

    FurnaceTestServer server;
    CraftWorld world;
    BlockPos at;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        TestPlayer tp = server.join("Spawns");
        server.tick(3);
        var loc = tp.player().location();
        at = new BlockPos((int) Math.floor(loc.x()) + 3, (int) Math.floor(loc.y()) + 1, (int) Math.floor(loc.z()) + 3);
        world = (CraftWorld) Compat.player(tp.player()).getWorld();
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T on(java.util.function.Supplier<T> task) { return server.onRegion(at, task); }

    Location loc() { return new Location(world, at.x() + 0.5, at.y(), at.z() + 0.5, 90f, 0f); }

    @Test
    void everySpawnableClassSpawnsItsType() {
        List<String> wrong = new ArrayList<>();
        for (EntityType type : EntityType.values()) {
            if (type == EntityType.UNKNOWN || type == EntityType.PLAYER || type == EntityType.FISHING_BOBBER || WINTER_DROP.contains(type)) continue;
            on(() -> {
                try {
                    var e = world.spawn(loc(), type.getEntityClass());
                    if (!type.getEntityClass().isInstance(e) || e.getType() != type) wrong.add(type + " -> " + e.getType() + " " + e.getClass().getSimpleName());
                    e.remove();
                } catch (Throwable t) {
                    wrong.add(type + ": " + t);
                }
                return null;
            });
        }
        assertEquals(List.of(), wrong);
    }

    /** winter_drop 기능을 켜지 않은 월드에서는 Paper 도 만들지 않고 IllegalArgumentException. */
    static final Set<EntityType> WINTER_DROP = Set.of(EntityType.CREAKING, EntityType.CREAKING_TRANSIENT, EntityType.PALE_OAK_BOAT, EntityType.PALE_OAK_CHEST_BOAT);

    @Test
    void kindsOfADisabledFeatureAreRefused() {
        on(() -> {
            for (EntityType type : WINTER_DROP) {
                assertThrows(IllegalArgumentException.class, () -> world.spawn(loc(), type.getEntityClass()), type.name());
                assertThrows(IllegalArgumentException.class, () -> world.createEntity(loc(), type.getEntityClass()), type.name());
            }
            return null;
        });
    }

    @Test
    void groupClassesPickTheSameKindAsPaper() {
        on(() -> {
            assertEquals(EntityType.ARROW, world.spawn(loc(), org.bukkit.entity.AbstractArrow.class).getType());
            assertEquals(EntityType.HORSE, world.spawn(loc(), org.bukkit.entity.AbstractHorse.class).getType());
            assertEquals(EntityType.FIREBALL, world.spawn(loc(), org.bukkit.entity.Fireball.class).getType());
            assertEquals(EntityType.MINECART, world.spawn(loc(), org.bukkit.entity.Minecart.class).getType());
            assertEquals(Material.SPLASH_POTION, world.spawn(loc(), org.bukkit.entity.SplashPotion.class).getItem().getType());
            assertEquals(Material.LINGERING_POTION, world.spawn(loc(), org.bukkit.entity.LingeringPotion.class).getItem().getType());
            assertThrows(ClassCastException.class, () -> world.spawn(loc(), org.bukkit.entity.TippedArrow.class));   // Paper 의 CraftArrow 도 TippedArrow 가 아니다
            assertThrows(IllegalArgumentException.class, () -> world.spawn(loc(), org.bukkit.entity.Monster.class));
            assertThrows(IllegalArgumentException.class, () -> world.spawn(loc(), org.bukkit.entity.Player.class));
            return null;
        });
    }

    /** createEntity 는 만들기만 하고, addEntity 가 넣는다(12-23). 종류마다 spawn 과 같은 형이 나온다. */
    @Test
    void createEntityMakesEveryKindWithoutAddingIt() {
        List<String> wrong = new ArrayList<>();
        for (EntityType type : EntityType.values()) {
            if (type == EntityType.UNKNOWN || type == EntityType.PLAYER || type == EntityType.FISHING_BOBBER || WINTER_DROP.contains(type)) continue;
            on(() -> {
                try {
                    var e = world.createEntity(loc(), type.getEntityClass());
                    if (!type.getEntityClass().isInstance(e) || e.getType() != type) wrong.add(type + " -> " + e.getType() + " " + e.getClass().getSimpleName());
                    if (e.isInWorld()) wrong.add(type + " is already in the world");
                } catch (Throwable t) {
                    wrong.add(type + ": " + t);
                }
                return null;
            });
        }
        assertEquals(List.of(), wrong);
    }

    @Test
    void addEntityPutsTheCreatedEntityIn() {
        on(() -> {
            var cow = world.createEntity(loc(), org.bukkit.entity.Cow.class);
            cow.setCustomName("나중에");
            assertEquals(at.x() + 0.5, cow.getLocation().getX());
            assertEquals(90f, cow.getLocation().getYaw());
            assertFalse(world.getEntities().stream().anyMatch(x -> x.getUniqueId().equals(cow.getUniqueId())));
            var added = world.addEntity(cow);
            assertEquals(cow.getUniqueId(), added.getUniqueId());
            assertTrue(added.isInWorld());
            assertEquals("나중에", added.getCustomName());
            assertTrue(world.getEntities().stream().anyMatch(x -> x.getUniqueId().equals(cow.getUniqueId())));
            assertThrows(IllegalArgumentException.class, () -> world.addEntity(added));
            added.remove();
            assertEquals(Material.LINGERING_POTION, world.createEntity(loc(), org.bukkit.entity.LingeringPotion.class).getItem().getType());
            assertThrows(IllegalArgumentException.class, () -> world.createEntity(loc(), org.bukkit.entity.Monster.class));
            return null;
        });
    }

    /** 생물이 아닌 종류도 넣기 전에 정한 값이 들어간다. */
    @Test
    void valuesSetBeforeAddingStay() {
        on(() -> {
            var arrow = world.createEntity(loc(), org.bukkit.entity.Arrow.class);
            arrow.setDamage(7.0);
            arrow.setCritical(true);
            assertEquals(7.0, arrow.getDamage());
            assertEquals(7.0, world.addEntity(arrow).getDamage());
            assertTrue(arrow.isCritical());
            arrow.remove();

            var text = world.createEntity(loc(), org.bukkit.entity.TextDisplay.class);
            text.text(net.kyori.adventure.text.Component.text("hi"));
            text.setLineWidth(50);
            assertEquals(50, world.addEntity(text).getLineWidth());
            assertEquals(net.kyori.adventure.text.Component.text("hi"), text.text());
            text.remove();

            var item = world.createEntity(loc(), org.bukkit.entity.Item.class);
            item.setItemStack(new org.bukkit.inventory.ItemStack(Material.DIAMOND, 3));
            item.setPickupDelay(77);
            var dropped = world.addEntity(item);
            assertEquals(3, dropped.getItemStack().getAmount());
            assertEquals(77, dropped.getPickupDelay());
            dropped.remove();

            var potion = world.createEntity(loc(), org.bukkit.entity.ThrownPotion.class);
            potion.setItem(new org.bukkit.inventory.ItemStack(Material.LINGERING_POTION));
            var cart = world.createEntity(loc(), org.bukkit.entity.Minecart.class);
            cart.setMaxSpeed(1.25);
            assertEquals(1.25, world.addEntity(cart).getMaxSpeed());
            cart.remove();

            var charge = world.createEntity(loc(), org.bukkit.entity.WindCharge.class);
            assertThrows(org.domi.furnace.compat.paper.UnsupportedFeature.class, charge::explode);
            return null;
        });
    }

    @Test
    void functionRunsBeforeTheEntityIsAdded() {
        on(() -> {
            boolean[] added = {true};
            var zombie = world.spawn(loc(), org.bukkit.entity.Zombie.class, z -> {
                added[0] = world.getEntities().stream().anyMatch(x -> x.getUniqueId().equals(z.getUniqueId()));
                z.setCustomName("미리");
            });
            assertFalse(added[0]);
            assertEquals("미리", zombie.getCustomName());
            assertTrue(world.getEntities().stream().anyMatch(x -> x.getUniqueId().equals(zombie.getUniqueId())));
            zombie.remove();
            return null;
        });
    }

    @Test
    void randomizeDataOffAndSpawnReasonOverloads() {
        on(() -> {
            var item = world.spawn(loc(), org.bukkit.entity.Item.class, false, null);
            assertEquals(Material.STONE, item.getItemStack().getType());
            assertEquals(0.0, item.getVelocity().length(), 1e-9);
            item.remove();
            var pig = (org.bukkit.entity.Entity) world.spawnEntity(loc(), EntityType.PIG,
                    org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.COMMAND);
            pig.remove();
            world.spawnEntity(loc(), EntityType.COW, false).remove();
            return null;
        });
    }
}
