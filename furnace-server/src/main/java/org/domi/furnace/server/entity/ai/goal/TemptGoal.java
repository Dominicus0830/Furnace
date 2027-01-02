// 바닐라 TemptGoal: 먹이를 든 플레이어(TEMPT_RANGE 칸 안)를 따라간다. 가까이 가면 멈춘다.
package org.domi.furnace.server.entity.ai.goal;

import java.util.EnumSet;
import java.util.function.Predicate;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.Mob;
import org.domi.furnace.server.entity.PathfinderMob;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.ai.Goal;
import org.domi.furnace.server.entity.ai.targeting.TargetingConditions;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.ai.goal.TemptGoal")
public class TemptGoal extends Goal {
    private static final TargetingConditions TEMPT_TARGETING = TargetingConditions.forNonCombat().ignoreLineOfSight();
    private final TargetingConditions targetingConditions;
    protected final Mob mob;
    private final double speedModifier;
    private double px, py, pz, pRotX, pRotY;
    protected Player player;
    private int calmDown;
    private boolean isRunning;
    private final Predicate<ItemStack> items;
    private final boolean canScare;
    private final double stopDistance;

    public TemptGoal(PathfinderMob mob, double speed, Predicate<ItemStack> items, boolean canScare) { this((Mob) mob, speed, items, canScare, 2.5); }

    public TemptGoal(PathfinderMob mob, double speed, Predicate<ItemStack> items, boolean canScare, double stopDistance) { this((Mob) mob, speed, items, canScare, stopDistance); }

    TemptGoal(Mob mob, double speed, Predicate<ItemStack> items, boolean canScare, double stopDistance) {
        this.stopDistance = stopDistance;
        this.mob = mob;
        this.speedModifier = speed;
        this.items = items;
        this.canScare = canScare;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        this.targetingConditions = TEMPT_TARGETING.copy().selector(t -> t instanceof Player p && shouldFollow(p));
        if (TargetingConditions.isPlugin(items)) targetingConditions.everyCandidate();   // 플러그인 아이템 판정 — 먼 플레이어에게도 부른다
    }

    private boolean shouldFollow(Player p) {
        var inv = p.inventory();
        return items.test(inv.get(inv.heldWindowSlot())) || items.test(inv.get(45));
    }

    @Override
    public boolean canUse() {
        if (calmDown > 0) {
            calmDown--;
            return false;
        }
        player = mob.level().getNearestPlayer(targetingConditions.range(mob.attributeValue(Attribute.TEMPT_RANGE)), mob, mob.x(), mob.y(), mob.z());
        return player != null;
    }

    private double distSqr(Player p) {
        double dx = mob.x() - p.x(), dy = mob.y() - p.y(), dz = mob.z() - p.z();
        return dx * dx + dy * dy + dz * dz;
    }

    @Override
    public boolean canContinueToUse() {
        if (canScare()) {
            if (distSqr(player) < 36.0) {
                double dx = player.x() - px, dy = player.y() - py, dz = player.z() - pz;
                if (dx * dx + dy * dy + dz * dz > 0.010000000000000002) return false;
                if (Math.abs(player.pitch() - pRotX) > 5.0 || Math.abs(player.yaw() - pRotY) > 5.0) return false;
            } else {
                px = player.x();
                py = player.y();
                pz = player.z();
            }
            pRotX = player.pitch();
            pRotY = player.yaw();
        }
        return canUse();
    }

    protected boolean canScare() { return canScare; }

    protected double speedModifier() { return speedModifier; }

    @Override
    public void start() {
        px = player.x();
        py = player.y();
        pz = player.z();
        isRunning = true;
    }

    @Override
    public void stop() {
        player = null;
        stopNavigation();
        calmDown = reducedTickDelay(100);
        isRunning = false;
    }

    @Override
    public void tick() {
        mob.getLookControl().setLookAtPlayer(player, mob.getMaxHeadYRot() + 20, mob.getMaxHeadXRot());
        if (distSqr(player) < stopDistance * stopDistance) stopNavigation();
        else navigateTowards(player);
    }

    protected void navigateTowards(Player p) { mob.getNavigation().moveTo(p, speedModifier); }

    protected void stopNavigation() { mob.getNavigation().stop(); }

    /** 길찾기를 쓰지 않는 몹(행복한 가스트): 눈 쪽으로 조금씩 날아간다. */
    public static class ForNonPathfinders extends TemptGoal {
        public ForNonPathfinders(Mob mob, double speed, Predicate<ItemStack> items, boolean canScare, double stopDistance) { super(mob, speed, items, canScare, stopDistance); }

        @Override
        protected void navigateTowards(Player p) {
            double r = mob.random().nextDouble();
            mob.getMoveControl().setWantedPosition((p.x() - mob.x()) * r + mob.x(), (p.eyeY() - mob.y()) * r + mob.y(), (p.z() - mob.z()) * r + mob.z(), speedModifier());
        }

        @Override protected void stopNavigation() { mob.getMoveControl().setWait(); }
    }

    public boolean isRunning() { return isRunning; }
}
