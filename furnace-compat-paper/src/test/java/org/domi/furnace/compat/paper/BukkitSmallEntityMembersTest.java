package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.*;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** 작은 엔티티 Paper 멤버(철골렘·발광오징어·낙타·북극곰·복어·눈사람·스트라이더·집행자·조글린) 읽고 쓰기. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitSmallEntityMembersTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("Small");
        server.tick(3);
        var loc = tp.player().location();
        origin = new BlockPos((int) Math.floor(loc.x()), -20, (int) Math.floor(loc.z()));
        server.loadChunk(origin.chunkX(), origin.chunkZ());
        world = Compat.world(server.overworld());
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T owner(Supplier<T> task) { return server.onRegion(origin, task); }

    @SuppressWarnings("unchecked")
    <T extends Entity> T spawn(EntityType type) {
        return (T) owner(() -> world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), type));
    }

    @Test
    void booleansAndNumbersRoundTrip() {
        IronGolem golem = spawn(EntityType.IRON_GOLEM);
        GlowSquid squid = spawn(EntityType.GLOW_SQUID);
        Camel camel = spawn(EntityType.CAMEL);
        PolarBear bear = spawn(EntityType.POLAR_BEAR);
        PufferFish puffer = spawn(EntityType.PUFFERFISH);
        Snowman snowman = spawn(EntityType.SNOW_GOLEM);
        Strider strider = spawn(EntityType.STRIDER);
        Vindicator vindicator = spawn(EntityType.VINDICATOR);
        Zoglin zoglin = spawn(EntityType.ZOGLIN);
        try {
            owner(() -> {
                assertFalse(golem.isPlayerCreated());
                golem.setPlayerCreated(true);
                assertTrue(golem.isPlayerCreated());
                assertEquals(0, squid.getDarkTicksRemaining());
                squid.setDarkTicksRemaining(40);
                assertEquals(40, squid.getDarkTicksRemaining());
                assertThrows(IllegalArgumentException.class, () -> squid.setDarkTicksRemaining(-1));
                assertFalse(camel.isDashing());
                camel.setDashing(true);
                assertTrue(camel.isDashing());
                assertFalse(bear.isStanding());
                bear.setStanding(true);
                assertTrue(bear.isStanding());
                assertEquals(0, puffer.getPuffState());
                puffer.setPuffState(2);
                assertEquals(2, puffer.getPuffState());
                assertFalse(snowman.isDerp());
                snowman.setDerp(true);
                assertTrue(snowman.isDerp());
                snowman.setDerp(false);
                assertFalse(snowman.isDerp());
                strider.setShivering(true);
                assertTrue(strider.isShivering());
                assertFalse(vindicator.isJohnny());
                vindicator.setJohnny(true);
                assertTrue(vindicator.isJohnny());
                zoglin.setBaby(false);   // 소환될 때 20% 는 새끼다
                assertFalse(zoglin.isBaby());
                zoglin.setBaby(true);
                assertTrue(zoglin.isBaby());
                return null;
            });
        } finally {
            owner(() -> { for (Entity e : new Entity[] {golem, squid, camel, bear, puffer, snowman, strider, vindicator, zoglin}) e.remove(); return null; });
        }
    }

    @Test
    void secondBatchRoundTrip() {
        Chicken chicken = spawn(EntityType.CHICKEN);
        Endermite mite = spawn(EntityType.ENDERMITE);
        Ghast ghast = spawn(EntityType.GHAST);
        Ocelot ocelot = spawn(EntityType.OCELOT);
        Rabbit rabbit = spawn(EntityType.RABBIT);
        Parrot parrot = spawn(EntityType.PARROT);
        try {
            owner(() -> {
                chicken.setEggLayTime(77);
                assertEquals(77, chicken.getEggLayTime());
                chicken.setIsChickenJockey(true);
                assertTrue(chicken.isChickenJockey());
                mite.setLifetimeTicks(12);
                assertEquals(12, mite.getLifetimeTicks());
                assertFalse(mite.isPlayerSpawned());
                mite.setPlayerSpawned(true);
                assertFalse(mite.isPlayerSpawned());
                assertEquals(1, ghast.getExplosionPower());
                ghast.setExplosionPower(5);
                assertEquals(5, ghast.getExplosionPower());
                assertThrows(IllegalArgumentException.class, () -> ghast.setExplosionPower(128));
                ghast.setCharging(true);
                assertTrue(ghast.isCharging());
                assertFalse(ocelot.isTrusting());
                ocelot.setTrusting(true);
                assertTrue(ocelot.isTrusting());
                assertEquals(Ocelot.Type.WILD_OCELOT, ocelot.getCatType());
                assertThrows(UnsupportedOperationException.class, () -> ocelot.setCatType(Ocelot.Type.BLACK_CAT));
                rabbit.setMoreCarrotTicks(9);
                assertEquals(9, rabbit.getMoreCarrotTicks());
                for (Rabbit.Type t : new Rabbit.Type[] {Rabbit.Type.GOLD, Rabbit.Type.THE_KILLER_BUNNY, Rabbit.Type.BLACK_AND_WHITE}) {
                    rabbit.setRabbitType(t);
                    assertEquals(t, rabbit.getRabbitType());
                }
                parrot.setVariant(Parrot.Variant.GRAY);
                assertEquals(Parrot.Variant.GRAY, parrot.getVariant());
                assertThrows(IllegalArgumentException.class, () -> parrot.setVariant(null));
                return null;
            });
        } finally {
            owner(() -> { for (Entity e : new Entity[] {chicken, mite, ghast, ocelot, rabbit, parrot}) e.remove(); return null; });
        }
    }

    @Test
    void illagerMembersRoundTrip() {
        Evoker evoker = spawn(EntityType.EVOKER);
        EvokerFangs fangs = spawn(EntityType.EVOKER_FANGS);
        Sheep sheep = spawn(EntityType.SHEEP);
        try {
            owner(() -> {
                assertEquals(Spellcaster.Spell.NONE, evoker.getSpell());
                evoker.setSpell(Spellcaster.Spell.FANGS);
                assertEquals(Spellcaster.Spell.FANGS, evoker.getSpell());
                assertEquals(Evoker.Spell.FANGS, evoker.getCurrentSpell());
                evoker.setCurrentSpell(Evoker.Spell.WOLOLO);
                assertEquals(Spellcaster.Spell.WOLOLO, evoker.getSpell());
                assertThrows(IllegalArgumentException.class, () -> evoker.setSpell(null));
                assertNull(evoker.getWololoTarget());
                evoker.setWololoTarget(sheep);
                assertEquals(sheep.getUniqueId(), evoker.getWololoTarget().getUniqueId());
                fangs.setAttackDelay(9);
                assertEquals(9, fangs.getAttackDelay());
                assertThrows(IllegalArgumentException.class, () -> fangs.setAttackDelay(-1));
                assertNull(fangs.getOwner());
                fangs.setOwner(evoker);
                assertEquals(evoker.getUniqueId(), fangs.getOwner().getUniqueId());
                fangs.setOwner(null);
                assertNull(fangs.getOwner());
                return null;
            });
        } finally {
            owner(() -> { evoker.remove(); fangs.remove(); sheep.remove(); return null; });
        }
    }

    @Test
    void projectileMembersRoundTrip() {
        WitherSkull skull = spawn(EntityType.WITHER_SKULL);
        SpectralArrow arrow = spawn(EntityType.SPECTRAL_ARROW);
        try {
            owner(() -> {
                assertFalse(skull.isCharged());
                skull.setCharged(true);
                assertTrue(skull.isCharged());
                assertEquals(200, arrow.getGlowingTicks());
                arrow.setGlowingTicks(60);
                assertEquals(60, arrow.getGlowingTicks());
                return null;
            });
        } finally {
            owner(() -> { skull.remove(); arrow.remove(); return null; });
        }
    }
}
