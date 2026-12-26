// 바닐라 FollowOwnerGoal: 주인이 멀어지면(startDistance 밖) 따라가고, 너무 멀면 곁으로 순간이동한다.
package org.domi.furnace.server.entity.ai.goal;

import java.util.EnumSet;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.TamableAnimal;
import org.domi.furnace.server.entity.ai.Goal;
import org.domi.furnace.server.entity.ai.navigation.PathNavigation;
import org.domi.furnace.server.entity.ai.navigation.PathType;
import org.domi.furnace.server.entity.ai.navigation.PathfindingContext;
import org.domi.furnace.server.entity.ai.navigation.WalkNodeEvaluator;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.ai.goal.FollowOwnerGoal")
public class FollowOwnerGoal extends Goal {
    public static final int TELEPORT_WHEN_DISTANCE_IS = 12;
    private final TamableAnimal tamable;
    private Player owner;
    private final double speedModifier;
    private final PathNavigation navigation;
    private int timeToRecalcPath;
    private final float stopDistance, startDistance;
    private float oldWaterCost;
    private final boolean canFly;

    public FollowOwnerGoal(TamableAnimal tamable, double speed, float startDistance, float stopDistance, boolean canFly) {
        this.tamable = tamable;
        this.speedModifier = speed;
        this.navigation = tamable.getNavigation();
        this.startDistance = startDistance;
        this.stopDistance = stopDistance;
        this.canFly = canFly;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        if (!(navigation instanceof org.domi.furnace.server.entity.ai.navigation.GroundPathNavigation) && !(navigation instanceof org.domi.furnace.server.entity.ai.navigation.FlyingPathNavigation)) {
            throw new IllegalArgumentException("Unsupported mob type for FollowOwnerGoal");
        }
    }

    private double distSqr(Player p) {
        double dx = tamable.x() - p.x(), dy = tamable.y() - p.y(), dz = tamable.z() - p.z();
        return dx * dx + dy * dy + dz * dz;
    }

    @Override
    public boolean canUse() {
        Player o = tamable.getOwner();
        if (o == null) return false;
        if (o.isSpectator()) return false;
        if (unableToMove()) return false;
        if (distSqr(o) < startDistance * startDistance) return false;
        owner = o;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        if (navigation.isDone()) return false;
        return unableToMove() ? false : !(distSqr(owner) <= stopDistance * stopDistance);
    }

    private boolean unableToMove() { return tamable.isOrderedToSit() || tamable.isPassenger() || tamable.isLeashed(); }

    @Override
    public void start() {
        timeToRecalcPath = 0;
        oldWaterCost = tamable.getPathfindingMalus(PathType.WATER);
        tamable.setPathfindingMalus(PathType.WATER, 0.0F);
    }

    @Override
    public void stop() {
        owner = null;
        navigation.stop();
        tamable.setPathfindingMalus(PathType.WATER, oldWaterCost);
    }

    @Override
    public void tick() {
        tamable.getLookControl().setLookAtPlayer(owner, 10.0F, tamable.getMaxHeadXRot());
        if (--timeToRecalcPath <= 0) {
            timeToRecalcPath = adjustedTickDelay(10);
            if (distSqr(owner) >= TELEPORT_WHEN_DISTANCE_IS * TELEPORT_WHEN_DISTANCE_IS) teleportToOwner();
            else navigation.moveTo(owner, speedModifier);
        }
    }

    private void teleportToOwner() {
        Pos o = owner.blockPosition();
        for (int i = 0; i < 10; i++) {
            int dx = randomIntInclusive(-3, 3), dy = randomIntInclusive(-1, 1), dz = randomIntInclusive(-3, 3);
            if (maybeTeleportTo(o.x() + dx, o.y() + dy, o.z() + dz)) return;
        }
    }

    private boolean maybeTeleportTo(int x, int y, int z) {
        if (Math.abs(x - owner.x()) < 2.0 && Math.abs(z - owner.z()) < 2.0) return false;
        if (!canTeleportTo(new Pos(x, y, z))) return false;
        if (!tamable.teleportNearOwner(x + 0.5, y, z + 0.5)) return false;
        navigation.stop();
        return true;
    }

    private boolean canTeleportTo(Pos pos) {
        var level = tamable.level();
        if (WalkNodeEvaluator.getPathTypeStatic(new PathfindingContext(level, tamable), pos) != PathType.WALKABLE) return false;
        if (!canFly && B.isTag(level.getBlockState(pos.below()), "minecraft:leaves")) return false;
        Pos here = tamable.blockPosition();
        return level.noCollision(tamable, tamable.boundingBox().move(pos.x() - here.x(), pos.y() - here.y(), pos.z() - here.z()));
    }

    private int randomIntInclusive(int min, int max) { return tamable.random().nextInt(max - min + 1) + min; }
}
