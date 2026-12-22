package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.data.BlockData;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.entity.Bee;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Pig;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.BoundingBox;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.api.packet.PacketTypes.Clientbound;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Paper Entity·LivingEntity·Player 의 복사·겹침·소리·연출·밀림 예외·회전 공격. 기대값은 Paper 1.21.1 jar(javap)의 동작. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitEntityExtrasTest {

    FurnaceTestServer server;
    TestPlayer tp;
    Player p;
    CraftWorld world;
    BlockPos at;
    Location l;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("Extra");
        server.awaitPlayersTicking();
        p = Compat.player(tp.player());
        var loc = tp.player().location();
        at = new BlockPos((int) Math.floor(loc.x()) + 3, (int) Math.floor(loc.y()), (int) Math.floor(loc.z()) + 3);
        world = (CraftWorld) p.getWorld();
        l = new Location(world, at.x() + 0.5, at.y(), at.z() + 0.5);
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T on(java.util.function.Supplier<T> task) { return server.onRegion(at, task); }

    @Test
    void copyMakesANewEntityWithoutPlaceOrUuid() {
        on(() -> {
            Pig pig = (Pig) world.spawnEntity(l, EntityType.PIG);
            pig.setSaddle(true);
            String s = pig.getAsString();
            assertTrue(s.contains("minecraft:pig"));
            assertFalse(s.contains("UUID"), s);
            assertFalse(s.contains("Pos:"), s);
            Pig same = (Pig) pig.copy(l.clone().add(1, 0, 0));
            assertNotEquals(pig.getUniqueId(), same.getUniqueId());
            assertTrue(same.isValid());
            assertTrue(same.hasSaddle());
            assertEquals(l.getX() + 1, same.getLocation().getX());
            Pig loose = (Pig) pig.copy();
            assertFalse(loose.isValid());
            assertThrows(RuntimeException.class, () -> loose.collidesAt(l), "월드 밖에서는 겹침을 알 수 없다");
            Location to = l.clone().add(0, 0, 1);
            to.setYaw(90F);
            assertTrue(loose.spawnAt(to, CreatureSpawnEvent.SpawnReason.CUSTOM));
            assertTrue(loose.isValid());
            assertTrue(loose.hasSaddle());
            assertEquals(l.getZ() + 1, loose.getLocation().getZ());
            assertEquals(90F, ((org.bukkit.craftbukkit.entity.CraftEntity) loose).getHandle().getYRot());   // Bukkit 위치의 방향은 생물이면 머리 방향이다
            assertFalse(loose.spawnAt(l), "이미 월드에 있다");
            assertThrows(IllegalArgumentException.class, () -> p.copy());
            for (var e : List.of(pig, same, loose)) e.remove();
            return null;
        });
    }

    @Test
    void collisionChecksLookAtBlocks() {
        on(() -> {
            LivingEntity pig = (LivingEntity) world.spawnEntity(l, EntityType.PIG);
            BlockData air = Material.AIR.createBlockData();
            var block = world.getBlockAt(at.x(), at.y() + 4, at.z());
            Location up = l.clone().add(0, 4, 0);
            assertFalse(pig.collidesAt(up));
            block.setBlockData(Material.STONE.createBlockData(), false);
            assertTrue(pig.collidesAt(up));
            assertTrue(p.collidesAt(up));
            BoundingBox box = new BoundingBox(at.x() + 0.2, at.y() + 4.2, at.z() + 0.2, at.x() + 0.4, at.y() + 4.4, at.z() + 0.4);
            assertTrue(pig.wouldCollideUsing(box));
            block.setBlockData(air, false);
            assertFalse(pig.wouldCollideUsing(box));
            assertFalse(p.collidesAt(up));
            pig.remove();
            return null;
        });
    }

    @Test
    void swimSoundsFollowTheKind() {
        on(() -> {
            var pig = world.spawnEntity(l, EntityType.PIG);
            var zombie = world.spawnEntity(l, EntityType.ZOMBIE);
            assertEquals(Sound.ENTITY_GENERIC_SWIM, pig.getSwimSound());
            assertEquals(Sound.ENTITY_GENERIC_SPLASH, pig.getSwimSplashSound());
            assertEquals(Sound.ENTITY_GENERIC_SPLASH, pig.getSwimHighSpeedSplashSound());
            assertEquals(Sound.ENTITY_HOSTILE_SWIM, zombie.getSwimSound());
            assertEquals(Sound.ENTITY_HOSTILE_SPLASH, zombie.getSwimSplashSound());
            assertEquals(Sound.ENTITY_PLAYER_SWIM, p.getSwimSound());
            assertEquals(Sound.ENTITY_PLAYER_SPLASH, p.getSwimSplashSound());
            assertEquals(Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, p.getSwimHighSpeedSplashSound());
            pig.remove();
            zombie.remove();
            return null;
        });
    }

    @Test
    void exemptionsAreALiveList() {
        on(() -> {
            LivingEntity pig = (LivingEntity) world.spawnEntity(l, EntityType.PIG);
            var set = pig.getCollidableExemptions();
            UUID id = p.getUniqueId();
            assertTrue(set.isEmpty());
            assertTrue(set.add(id));
            assertFalse(set.add(id));
            assertTrue(pig.getCollidableExemptions().contains(id), "다시 물어도 같은 목록");
            assertEquals(1, set.size());
            var it = set.iterator();
            it.next();
            it.remove();
            assertTrue(pig.getCollidableExemptions().isEmpty());
            LivingEntity loose = (LivingEntity) pig.copy();
            loose.getCollidableExemptions().add(id);
            assertTrue(loose.spawnAt(l));
            assertTrue(loose.getCollidableExemptions().contains(id), "월드에 넣기 전에 넣은 것도 남는다");
            assertTrue(p.getCollidableExemptions().add(pig.getUniqueId()));
            assertTrue(p.getCollidableExemptions().remove(pig.getUniqueId()));
            pig.remove();
            loose.remove();
            return null;
        });
    }

    @Test
    void displayAnimationsReachTheViewer() throws Exception {
        LivingEntity[] pig = new LivingEntity[1];
        Item[] item = new Item[1];
        on(() -> {
            pig[0] = (LivingEntity) world.spawnEntity(l, EntityType.PIG);
            item[0] = world.dropItem(l, new ItemStack(Material.DIAMOND, 3));
            return null;
        });
        server.tick(3);
        int id = pig[0].getEntityId(), itemId = item[0].getEntityId();
        on(() -> {
            pig[0].broadcastSlotBreak(EquipmentSlot.CHEST);
            pig[0].broadcastSlotBreak(EquipmentSlot.OFF_HAND, List.of(p));
            pig[0].playPickupItemAnimation(item[0]);
            pig[0].broadcastHurtAnimation(List.of(p));
            assertThrows(IllegalArgumentException.class, () -> p.broadcastHurtAnimation(List.of(p)));
            assertThrows(UnsupportedOperationException.class, () -> pig[0].setHurtDirection(3F));
            assertEquals(0F, pig[0].getHurtDirection());
            return null;
        });
        server.tick(1);
        tp.awaitPacket(Clientbound.ENTITY_EVENT, x -> x.entityId() == id && x.eventId() == 50);
        tp.awaitPacket(Clientbound.ENTITY_EVENT, x -> x.entityId() == id && x.eventId() == 48);
        var take = tp.awaitPacket(Clientbound.TAKE_ITEM_ENTITY, x -> x.itemId() == itemId);
        assertEquals(id, take.playerId());
        assertEquals(3, take.amount());
        assertEquals(90F, tp.awaitPacket(Clientbound.HURT_ANIMATION, x -> x.entityId() == id).yaw());
        on(() -> {
            assertTrue(item[0].isValid(), "모습뿐이라 아이템은 남는다");
            item[0].remove();
            pig[0].remove();
            return null;
        });
    }

    @Test
    void playerOnlyCalls() {
        on(() -> {
            p.setHurtDirection(12.5F);
            assertEquals(12.5F, p.getHurtDirection());
            p.startRiptideAttack(20, 5F, new ItemStack(Material.TRIDENT));
            assertTrue(p.isRiptiding());
            assertThrows(IllegalArgumentException.class, () -> p.startRiptideAttack(0, 5F, null));
            assertThrows(IllegalArgumentException.class, () -> p.fireworkBoost(new ItemStack(Material.STICK)));
            var rocket = p.fireworkBoost(new ItemStack(Material.FIREWORK_ROCKET));
            assertNotNull(rocket);
            assertEquals(p.getUniqueId(), rocket.getAttachedTo().getUniqueId());
            assertThrows(IllegalStateException.class, () -> p.boostElytra(new ItemStack(Material.FIREWORK_ROCKET)));
            rocket.remove();
            p.setRotation(90F, 0F);
            return null;
        });
        server.tick(1);
    }

    @Test
    void teamNameHasPrefixAndColour() {
        on(() -> {
            LivingEntity pig = (LivingEntity) world.spawnEntity(l, EntityType.PIG);
            var plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText();
            var team = Bukkit.getScoreboardManager().getMainScoreboard().registerNewTeam("extras");
            team.setPrefix("[A] ");
            team.addEntry(pig.getUniqueId().toString());
            team.addEntry(p.getName());
            assertEquals("[A] entity.minecraft.pig", plain.serialize(pig.teamDisplayName()));
            assertEquals("[A] " + p.getName(), plain.serialize(p.teamDisplayName()));
            assertNotNull(pig.teamDisplayName().hoverEvent());
            team.unregister();
            pig.remove();
            return null;
        });
    }

    @Test
    void beeCopyForgetsItsHive() {
        on(() -> {
            Bee bee = (Bee) world.spawnEntity(l, EntityType.BEE);
            bee.setHive(l);
            assertNotNull(bee.getHive());
            assertEquals(null, ((Bee) bee.copy(l)).getHive());
            bee.remove();
            return null;
        });
    }
}
