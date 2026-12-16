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

/** 엔티티 종류별 Paper 멤버 A묶음(슬라임·올챙이·액솔로틀·박쥐·스켈레톤·셜커) 읽고 쓰기. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitEntityProjectileMembersTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("ProjA");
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
    void arrowsRoundTrip() {
        Arrow arrow = spawn(EntityType.ARROW);
        Trident trident = spawn(EntityType.TRIDENT);
        try {
            owner(() -> {
                assertEquals(2.0, arrow.getDamage());
                arrow.setDamage(5.5);
                assertEquals(5.5, arrow.getDamage());
                assertThrows(IllegalArgumentException.class, () -> arrow.setDamage(-1));
                assertFalse(arrow.isCritical());
                arrow.setCritical(true);
                assertTrue(arrow.isCritical());
                arrow.setPierceLevel(3);
                assertEquals(3, arrow.getPierceLevel());
                assertThrows(IllegalArgumentException.class, () -> arrow.setPierceLevel(128));
                assertEquals(AbstractArrow.PickupStatus.DISALLOWED, arrow.getPickupStatus());
                arrow.setPickupStatus(AbstractArrow.PickupStatus.CREATIVE_ONLY);
                assertEquals(AbstractArrow.PickupStatus.CREATIVE_ONLY, arrow.getPickupStatus());
                assertFalse(arrow.isInBlock());
                assertNull(arrow.getAttachedBlock());
                arrow.setLifetimeTicks(77);
                assertEquals(77, arrow.getLifetimeTicks());
                assertEquals(0, arrow.getKnockbackStrength());
                assertEquals(org.bukkit.Sound.ENTITY_ARROW_HIT, arrow.getHitSound());
                arrow.setHitSound(org.bukkit.Sound.BLOCK_ANVIL_LAND);
                assertEquals(org.bukkit.Sound.BLOCK_ANVIL_LAND, arrow.getHitSound());
                assertEquals(org.bukkit.Material.ARROW, arrow.getItem().getType());
                arrow.setItemStack(new org.bukkit.inventory.ItemStack(org.bukkit.Material.SPECTRAL_ARROW));
                assertEquals(org.bukkit.Material.SPECTRAL_ARROW, arrow.getItemStack().getType());
                assertNull(arrow.getWeapon());
                arrow.setWeapon(new org.bukkit.inventory.ItemStack(org.bukkit.Material.BOW));
                assertEquals(org.bukkit.Material.BOW, arrow.getWeapon().getType());
                assertFalse(arrow.isShotFromCrossbow());

                assertNull(arrow.getColor());
                assertFalse(arrow.hasCustomEffects());
                var eff = new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SPEED, 100, 1);
                assertTrue(arrow.addCustomEffect(eff, false));
                assertFalse(arrow.addCustomEffect(eff, false));
                assertTrue(arrow.addCustomEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SPEED, 50, 2), true));
                assertEquals(1, arrow.getCustomEffects().size());
                assertEquals(50, arrow.getCustomEffects().get(0).getDuration());
                assertTrue(arrow.hasCustomEffect(org.bukkit.potion.PotionEffectType.SPEED));
                assertNotNull(arrow.getColor());
                arrow.setBasePotionType(org.bukkit.potion.PotionType.SWIFTNESS);
                assertEquals(org.bukkit.potion.PotionType.SWIFTNESS, arrow.getBasePotionType());
                arrow.setBasePotionData(new org.bukkit.potion.PotionData(org.bukkit.potion.PotionType.SWIFTNESS, true, false));
                assertEquals(org.bukkit.potion.PotionType.LONG_SWIFTNESS, arrow.getBasePotionType());
                assertTrue(arrow.removeCustomEffect(org.bukkit.potion.PotionEffectType.SPEED));
                assertFalse(arrow.removeCustomEffect(org.bukkit.potion.PotionEffectType.SPEED));
                arrow.setColor(org.bukkit.Color.fromRGB(0x112233));
                assertEquals(0x112233, arrow.getColor().asRGB());
                arrow.addCustomEffect(eff, true);
                arrow.clearCustomEffects();
                assertFalse(arrow.hasCustomEffects());
                assertEquals(org.bukkit.potion.PotionType.LONG_SWIFTNESS, arrow.getBasePotionType());
                arrow.setBasePotionType(null);
                assertNull(arrow.getBasePotionType());

                trident.setLoyaltyLevel(3);
                assertEquals(3, trident.getLoyaltyLevel());
                assertThrows(IllegalArgumentException.class, () -> trident.setLoyaltyLevel(128));
                assertFalse(trident.hasGlint());
                trident.setGlint(true);
                assertTrue(trident.hasGlint());
                assertFalse(trident.hasDealtDamage());
                trident.setHasDealtDamage(true);
                assertTrue(trident.hasDealtDamage());
                return null;
            });
        } finally {
            owner(() -> { arrow.remove(); trident.remove(); return null; });
        }
    }
}

