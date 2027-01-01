package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.entity.*;
import org.bukkit.event.entity.EntitySpawnEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.util.Vector;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Paper LivingEntity#launchProjectile 과 투사체의 소환 이벤트. */
class LaunchProjectileTest {

    @TempDir Path tmp;

    private Path recorderJar() throws Exception {
        return Jars.bukkit(tmp.resolve("recorder.jar"), """
                name: Recorder
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.RecorderPlugin
                api-version: '1.21'
                """, java.util.Map.of("config.yml", "a: 1\n"), RecorderPlugin.class);
    }

    @Test
    void playerAndMobLaunchEveryKind() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(recorderJar()).start()) {
            var p = server.join("Dana").player();
            server.tick(3);
            server.awaitPlayersTicking();   // 부하가 크면 3틱 안에 아직 region 에 안 붙어 있다
            var at = p.location();
            var pig = server.await(server.overworld().spawnEntity("minecraft:pig", at));
            BlockPos cell = new BlockPos((int) Math.floor(at.x()), (int) Math.floor(at.y()), (int) Math.floor(at.z()));
            server.onRegion(cell, () -> {
                Player player = org.bukkit.Bukkit.getPlayer("Dana");
                LivingEntity mob = (LivingEntity) Compat.entity(pig);
                List<Class<? extends Projectile>> kinds = List.of(Snowball.class, Egg.class, EnderPearl.class, Arrow.class, TippedArrow.class,
                        SpectralArrow.class, Trident.class, ThrownPotion.class, LingeringPotion.class, ThrownExpBottle.class, SmallFireball.class,
                        WitherSkull.class, DragonFireball.class, WindCharge.class, BreezeWindCharge.class, LargeFireball.class, LlamaSpit.class,
                        ShulkerBullet.class, Firework.class);
                for (LivingEntity shooter : new LivingEntity[] {player, mob}) {
                    for (var kind : kinds) {
                        RecorderPlugin.reset();
                        List<Boolean> validBefore = new ArrayList<>();
                        Projectile made = shooter.launchProjectile(kind, null, x -> validBefore.add(x.isValid()));
                        String what = shooter.getType() + " " + kind.getSimpleName();
                        assertTrue(kind.isInstance(made) || kind == TippedArrow.class || kind == LargeFireball.class, what + " " + made.getType());
                        assertEquals(List.of(false), validBefore, what + " Paper: 월드에 넣기 전 손질 중에는 isValid 가 거짓");
                        assertEquals(shooter.getUniqueId(), ((Projectile) made).getOwnerUniqueId(), what);
                        assertTrue(RecorderPlugin.SEEN.stream().anyMatch(e -> e instanceof ProjectileLaunchEvent l && l.getEntity().getUniqueId().equals(made.getUniqueId())), what + " " + RecorderPlugin.SEEN);
                        made.remove();
                    }
                }

                // 속도를 주면 그 값으로
                Snowball fast = player.launchProjectile(Snowball.class, new Vector(0.0, 1.0, 0.0));
                assertEquals(new Vector(0.0, 1.0, 0.0), fast.getVelocity());
                assertEquals(player.getEyeLocation().getY() - 0.1F, fast.getLocation().getY(), 1.0E-6);
                fast.remove();

                // 낚시찌는 플레이어만, 모르는 형은 거절
                FishHook hook = player.launchProjectile(FishHook.class);
                hook.remove();
                var no = assertThrows(IllegalArgumentException.class, () -> mob.launchProjectile(FishHook.class));
                assertEquals("Projectile (org.bukkit.entity.FishHook) not supported", no.getMessage());
                assertThrows(IllegalArgumentException.class, () -> player.launchProjectile(Projectile.class));

                Trident trident = player.launchProjectile(Trident.class);
                assertEquals(8.0, trident.getDamage());
                trident.remove();

                // 발사기: Paper 가 발사 아이템을 고르지 못하는 형은 거절한다
                var cellBlock = player.getWorld().getBlockAt(cell.x(), cell.y() + 3, cell.z());
                cellBlock.setType(org.bukkit.Material.DISPENSER);
                var dispenser = ((org.bukkit.block.Dispenser) cellBlock.getState()).getBlockProjectileSource();
                for (var kind : List.<Class<? extends Projectile>>of(Trident.class, AbstractArrow.class, Fireball.class, LargeFireball.class, WitherSkull.class, BreezeWindCharge.class)) {
                    assertThrows(IllegalArgumentException.class, () -> dispenser.launchProjectile(kind), kind.getSimpleName());
                }
                dispenser.launchProjectile(SmallFireball.class).remove();
                cellBlock.setType(org.bukkit.Material.AIR);

                // EntitySpawnEvent 리스너도 투사체를 받고 취소할 수 있다. 이벤트 도중에는 아직 월드에 없다
                RecorderPlugin.reset();
                List<String> during = new ArrayList<>();
                RecorderPlugin.ACTIONS.put("ProjectileLaunchEvent", e -> {
                    var spawn = (EntitySpawnEvent) e;
                    during.add(spawn.getEntity().isValid() + " " + spawn.getEntity().isInWorld() + " " + spawn.getEntity().isDead());
                    spawn.setCancelled(true);
                });
                Arrow cancelled = player.launchProjectile(Arrow.class);
                // Paper: 취소돼도 돌려받은 투사체는 지워진 상태로 계속 읽고 쓸 수 있다
                assertTrue(cancelled.isDead());
                assertTrue(cancelled.getVelocity().lengthSquared() > 1.0);
                assertEquals(AbstractArrow.PickupStatus.ALLOWED, cancelled.getPickupStatus());
                cancelled.setVelocity(new Vector(0.0, 1.0, 0.0));
                assertEquals(new Vector(0.0, 1.0, 0.0), cancelled.getVelocity());
                assertEquals(List.of("false false false"), during);
                assertNotNull(cancelled);
                assertFalse(cancelled.isValid(), "취소되면 월드에 들어가지 않는다");
                return null;
            });
        }
    }
}
