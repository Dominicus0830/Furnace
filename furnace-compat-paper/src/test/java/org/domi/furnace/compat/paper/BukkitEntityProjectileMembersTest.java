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
                var mirror = arrow.getItemStack();
                mirror.setAmount(1);
                mirror.setType(org.bukkit.Material.ARROW);   // 거울을 고치면 화살의 줍는 아이템이 바뀐다(Paper 거울)
                assertEquals(org.bukkit.Material.ARROW, arrow.getItem().getType());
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

    @Test
    void fireballsBulletsPotionsLightning() {
        Fireball fireball = spawn(EntityType.FIREBALL);
        ShulkerBullet bullet = spawn(EntityType.SHULKER_BULLET);
        ThrownPotion potion = spawn(EntityType.SPLASH_POTION);
        Snowball snowball = spawn(EntityType.SNOWBALL);
        LightningStrike bolt = spawn(EntityType.LIGHTNING_BOLT);
        try {
            owner(() -> {
                fireball.setAcceleration(new org.bukkit.util.Vector(0, 0, 2));
                assertEquals(2.0, fireball.getAcceleration().getZ(), 1e-9);
                assertEquals(2.0, fireball.getPower().length(), 1e-9);
                fireball.setDirection(new org.bukkit.util.Vector(3, 0, 0));
                assertEquals(1.0, fireball.getDirection().normalize().getX(), 1e-9);
                assertThrows(IllegalArgumentException.class, () -> fireball.setAcceleration(null));
                potion.setItem(new org.bukkit.inventory.ItemStack(org.bukkit.Material.SPLASH_POTION));
                org.bukkit.inventory.meta.PotionMeta pm = potion.getPotionMeta();
                pm.setColor(org.bukkit.Color.RED);
                potion.setPotionMeta(pm);
                assertEquals(org.bukkit.Color.RED, potion.getPotionMeta().getColor());
                assertEquals(org.bukkit.Material.SPLASH_POTION, potion.getItem().getType());
                assertEquals(org.bukkit.Material.FIRE_CHARGE, ((SizedFireball) fireball).getDisplayItem().getType());
                ((SizedFireball) fireball).setDisplayItem(new org.bukkit.inventory.ItemStack(org.bukkit.Material.DIAMOND));
                assertEquals(org.bukkit.Material.DIAMOND, ((SizedFireball) fireball).getDisplayItem().getType());

                bullet.setFlightSteps(40);
                assertEquals(40, bullet.getFlightSteps());
                bullet.setCurrentMovementDirection(org.bukkit.block.BlockFace.EAST);
                assertEquals(org.bukkit.block.BlockFace.EAST, bullet.getCurrentMovementDirection());
                bullet.setCurrentMovementDirection(null);
                assertNull(bullet.getCurrentMovementDirection());
                bullet.setTargetDelta(new org.bukkit.util.Vector(0.1, 0.2, 0.3));
                assertEquals(0.2, bullet.getTargetDelta().getY(), 1e-9);
                assertNull(bullet.getTarget());
                bullet.setTarget(Bukkit.getPlayer("ProjA"));
                assertEquals(Bukkit.getPlayer("ProjA").getUniqueId(), bullet.getTarget().getUniqueId());
                bullet.setTarget(null);
                assertNull(bullet.getTarget());

                assertEquals(org.bukkit.Material.SPLASH_POTION, potion.getItem().getType());
                potion.setItem(new org.bukkit.inventory.ItemStack(org.bukkit.Material.LINGERING_POTION));
                assertEquals(org.bukkit.Material.LINGERING_POTION, potion.getItem().getType());
                assertTrue(potion.getEffects().isEmpty());
                assertThrows(IllegalArgumentException.class, () -> potion.setItem(null));
                assertEquals(org.bukkit.Material.SNOWBALL, snowball.getItem().getType());

                bolt.setLifeTicks(1);
                assertEquals(1, bolt.getLifeTicks());
                bolt.setFlashes(2);
                assertEquals(2, bolt.getFlashCount());
                assertThrows(IllegalArgumentException.class, () -> bolt.setFlashCount(-1));
                assertNull(bolt.getCausingPlayer());
                bolt.setCausingPlayer(Bukkit.getPlayer("ProjA"));
                assertEquals(Bukkit.getPlayer("ProjA").getUniqueId(), bolt.getCausingPlayer().getUniqueId());
                bolt.setCausingPlayer(null);
                assertNull(bolt.getCausingEntity());
                assertNotNull(bolt.spigot());
                return null;
            });
        } finally {
            owner(() -> { for (Entity e : new Entity[] {fireball, bullet, potion, snowball, bolt}) e.remove(); return null; });
        }
    }

    @Test
    void horsesAndLlamas() {
        Horse horse = spawn(EntityType.HORSE);
        SkeletonHorse skeleton = spawn(EntityType.SKELETON_HORSE);
        Donkey donkey = spawn(EntityType.DONKEY);
        Llama llama = spawn(EntityType.LLAMA);
        Llama llama2 = spawn(EntityType.LLAMA);
        try {
            owner(() -> {
                assertEquals(Horse.Variant.HORSE, horse.getVariant());
                assertEquals(Horse.Variant.DONKEY, donkey.getVariant());
                assertEquals(Horse.Variant.SKELETON_HORSE, skeleton.getVariant());
                assertEquals(Horse.Variant.LLAMA, llama.getVariant());
                assertThrows(UnsupportedOperationException.class, () -> horse.setVariant(Horse.Variant.MULE));
                assertEquals(100, horse.getMaxDomestication());
                horse.setDomestication(40);
                assertEquals(40, horse.getDomestication());
                assertThrows(IllegalArgumentException.class, () -> horse.setDomestication(101));
                horse.setMaxDomestication(120);
                assertEquals(120, horse.getMaxDomestication());
                assertThrows(IllegalArgumentException.class, () -> horse.setMaxDomestication(0));
                horse.setJumpStrength(0.9);
                assertEquals(0.9, horse.getJumpStrength(), 1e-9);
                assertThrows(IllegalArgumentException.class, () -> horse.setJumpStrength(-1));
                horse.setEatingGrass(true);
                assertTrue(horse.isEatingGrass());
                assertTrue(horse.isEatingHaystack());
                horse.setEatingGrass(false);
                horse.setEating(true);
                assertTrue(horse.isEating());
                horse.setRearing(true);
                assertTrue(horse.isRearing());
                horse.setColor(Horse.Color.BLACK);
                horse.setStyle(Horse.Style.BLACK_DOTS);
                assertEquals(Horse.Color.BLACK, horse.getColor());
                assertEquals(Horse.Style.BLACK_DOTS, horse.getStyle());
                assertFalse(horse.isCarryingChest());
                assertThrows(IllegalArgumentException.class, () -> horse.setColor(null));

                skeleton.setTrap(true);
                assertTrue(skeleton.isTrapped());
                skeleton.setTrapTime(5);
                assertEquals(5, skeleton.getTrapTime());
                skeleton.setTrapped(false);
                assertFalse(skeleton.isTrap());

                assertFalse(donkey.isCarryingChest());
                donkey.setCarryingChest(true);
                assertTrue(donkey.isCarryingChest());

                assertEquals(30, llama.getMaxDomestication());   // Paper: 라마 생성자가 30 을 넣는다
                horse.setRearing(false);
                llama.setColor(Llama.Color.GRAY);
                assertEquals(Llama.Color.GRAY, llama.getColor());
                llama.setStrength(4);
                assertEquals(4, llama.getStrength());
                assertThrows(IllegalArgumentException.class, () -> llama.setStrength(6));
                assertFalse(llama.inCaravan());
                llama2.joinCaravan(llama);
                assertTrue(llama2.inCaravan());
                assertTrue(llama.hasCaravanTail());
                assertEquals(llama.getUniqueId(), llama2.getCaravanHead().getUniqueId());
                assertEquals(llama2.getUniqueId(), llama.getCaravanTail().getUniqueId());
                llama2.leaveCaravan();
                assertFalse(llama2.inCaravan());
                assertFalse(llama.hasCaravanTail());
                horse.getInventory().setSaddle(new org.bukkit.inventory.ItemStack(org.bukkit.Material.SADDLE));
                assertEquals(org.bukkit.Material.SADDLE, horse.getInventory().getSaddle().getType());
                assertSame(horse, horse.getInventory().getHolder());
                assertNotNull(llama.getInventory());
                assertNotNull(skeleton.getInventory());
                return null;
            });
        } finally {
            owner(() -> { for (Entity e : new Entity[] {horse, skeleton, donkey, llama, llama2}) e.remove(); return null; });
        }
    }

    @Test
    void projectileOwnerWrites() {
        Arrow arrow = spawn(EntityType.ARROW);
        Fireball fireball = spawn(EntityType.FIREBALL);
        try {
            owner(() -> {
                Player p = Bukkit.getPlayer("ProjA");
                assertNull(arrow.getShooter());
                arrow.setShooter(p, true);
                assertEquals(p.getUniqueId(), arrow.getOwnerUniqueId());
                assertEquals(p.getUniqueId(), ((Entity) arrow.getShooter()).getUniqueId());
                assertEquals(AbstractArrow.PickupStatus.ALLOWED, arrow.getPickupStatus());
                arrow.setPickupStatus(AbstractArrow.PickupStatus.CREATIVE_ONLY);
                arrow.setShooter(p, true);
                assertEquals(AbstractArrow.PickupStatus.CREATIVE_ONLY, arrow.getPickupStatus());   // Paper: DISALLOWED 일 때만 ALLOWED
                arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
                arrow.setShooter(p, false);
                assertEquals(AbstractArrow.PickupStatus.DISALLOWED, arrow.getPickupStatus());

                assertFalse(fireball.hasLeftShooter());
                fireball.setHasLeftShooter(true);
                assertTrue(fireball.hasLeftShooter());
                assertFalse(fireball.hasBeenShot());
                fireball.setHasBeenShot(true);
                assertTrue(fireball.hasBeenShot());
                fireball.setShooter(p);
                assertEquals(p.getUniqueId(), fireball.getOwnerUniqueId());
                return null;
            });
        } finally {
            owner(() -> { arrow.remove(); fireball.remove(); return null; });
        }
    }
}
