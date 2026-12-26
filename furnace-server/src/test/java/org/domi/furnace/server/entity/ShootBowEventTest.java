// 활 쏘기 EntityShootBowEvent(Paper, 플레이어 활·해골): 쏜 뒤 월드에 넣기 전에 불리고, 취소하면 발사체를 버리며 쏜 화살은 이미 소비된 채다(Paper 와 같다).
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.PlayerActor;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.plugin.GameEvents;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ShootBowEventTest {

    @BeforeEach
    void install() throws Exception {
        assumeTrue(org.domi.furnace.server.recipe.TestRecipes.manager() != null);
    }

    private static ItemStack stack(String name, int n) { return new ItemStack(ItemContext.id("minecraft:item", name), n); }

    static final class Lvl extends BlockPlacementTest.TestLevel {
        boolean cancel, keep;
        final List<String> log = new ArrayList<>();
        @Override public GameEvents gameEvents() {
            return new GameEvents() {
                @Override public Launch entityShootBow(Player p, ItemStack bow, ItemStack ammo, Entity projectile, int hand, float force, boolean consume) {
                    log.add(projectile.getClass().getSimpleName() + ":" + force + ":" + hand);
                    return new Launch(cancel, consume && !keep);
                }
                @Override public boolean mobShootBow(LivingEntity shooter, ItemStack bow, ItemStack ammo, Entity projectile, int hand, float force) {
                    log.add("mob:" + shooter.getClass().getSimpleName() + ":" + force);
                    return !cancel;
                }
            };
        }
    }

    private static int arrows(Player p) {
        int n = 0;
        for (int i = 0; i < 46; i++) { var s = p.inventory().get(i); if (!s.isEmpty() && s.itemId() == ItemContext.id("minecraft:item", "minecraft:arrow")) n += s.count(); }
        return n;
    }

    private static Player shooter(Lvl level, List<Entity> out) {
        var p = new Player(9, java.util.UUID.randomUUID(), "Alex", new org.domi.furnace.server.ConcurrentEmbeddedChannel());
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.vitals().loadGameTypes(null, GameMode.SURVIVAL, false);
        p.applyMove(0.5, -60, 0.5, 0, 0, true);
        p.applyMove(0.5, -60, 0.5, 0, 0, true);
        p.inventory().setSelected(0);
        p.inventory().set(p.inventory().heldWindowSlot(), stack("bow", 1));
        p.inventory().set(p.inventory().heldWindowSlot() + 1, stack("arrow", 5));
        return p;
    }

    @Test
    void cancelledShootBowEventKeepsTheAmmo() {
        var level = new Lvl();
        var p = shooter(level, null);
        var actor = new PlayerActor(p, p.inventory().get(p.inventory().heldWindowSlot()), ItemStack.EMPTY, 0);
        int before = arrows(p);
        assertEquals(5, before);
        RangedWeapons.bowRelease(level, actor, p, 0, RangedWeapons.BOW_USE_TICKS - 20);
        assertEquals(1, level.log.size());
        assertTrue(level.log.get(0).startsWith("Arrow:1.0:0"), "Paper 는 당긴 힘을 넘긴다: " + level.log.get(0));
        assertEquals(4, arrows(p));

        level.cancel = true;
        RangedWeapons.bowRelease(level, actor, p, 0, RangedWeapons.BOW_USE_TICKS - 20);
        assertEquals(2, level.log.size());
        assertEquals(4, arrows(p), "취소하면 화살을 쓰지 않는다(Paper: 이벤트가 소비보다 먼저)");
        assertEquals(1, level.entities().tickSnapshot().stream().filter(e -> e instanceof Arrow).count(), "취소한 발사체는 월드에 없다");

        level.cancel = false;
        level.keep = true;   // setConsumeItem(false)
        RangedWeapons.bowRelease(level, actor, p, 0, RangedWeapons.BOW_USE_TICKS - 20);
        assertEquals(4, arrows(p), "플러그인이 소비를 끄면 화살이 남는다");
        assertEquals(2, level.entities().tickSnapshot().stream().filter(e -> e instanceof Arrow).count());
    }

    @Test
    void skeletonShotFiresTheEventAndCancelDropsTheArrow() {
        var level = new Lvl();
        var sk = new Skeleton(level, level.nextEntityId());
        sk.moveTo(0.5, -60, 0.5, 0, 0);
        sk.setItemSlot(EquipmentSlot.MAINHAND, Mob.stackOf("minecraft:bow"));
        level.addFreshEntity(sk);
        var target = new Zombie(level, level.nextEntityId());
        target.moveTo(8.5, -60, 0.5, 0, 0);
        level.addFreshEntity(target);
        sk.performRangedAttack(target, 1.0F);
        assertEquals(List.of("mob:Skeleton:0.8"), level.log);
        long shot = level.entities().tickSnapshot().stream().filter(e -> e instanceof Arrow).count();
        assertEquals(1, shot);
        level.cancel = true;
        sk.performRangedAttack(target, 1.0F);
        assertEquals(2, level.log.size());
        assertEquals(shot, level.entities().tickSnapshot().stream().filter(e -> e instanceof Arrow).count(), "취소하면 화살이 늘지 않는다");
    }
}
