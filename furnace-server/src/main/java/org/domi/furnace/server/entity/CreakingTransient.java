// 바닐라 CreakingTransient(1.21.3): 크리킹 심장이 불러낸 크리킹. 다치지 않고, 심장이 없어지면 사라진다. 저장도 소환도 안 한다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.CreakingHeartBlockEntity;
import org.domi.furnace.server.block.types.CreakingHeartBlock;
import org.domi.furnace.server.entity.ai.navigation.GroundPathNavigation;
import org.domi.furnace.server.entity.ai.navigation.PathFinder;
import org.domi.furnace.server.entity.ai.navigation.PathNavigation;
import org.domi.furnace.server.entity.ai.navigation.PathType;
import org.domi.furnace.server.entity.ai.navigation.PathfindingContext;
import org.domi.furnace.server.entity.ai.navigation.WalkNodeEvaluator;
import org.domi.furnace.server.entity.damage.DamageType;
import org.domi.furnace.server.net.protocol.play.ParticleOptions;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.monster.creaking.CreakingTransient")
public class CreakingTransient extends Creaking {

    private Pos homePos;
    private int invulnerabilityAnimationRemainingTicks;

    public CreakingTransient(ChunkLevel level, int id) { super(EntityType.CREAKING_TRANSIENT, level, id); }

    public void bindToCreakingHeart(Pos pos) { homePos = pos; }

    private CreakingHeartBlockEntity heart() {
        return homePos != null && level.getBlockEntity(homePos) instanceof CreakingHeartBlockEntity be && be.isProtector(this) ? be : null;
    }

    @Override
    public void tick() {
        if (heart() != null) super.tick();
        else discard();
    }

    @Override
    protected void aiStep() {
        if (invulnerabilityAnimationRemainingTicks > 0) invulnerabilityAnimationRemainingTicks--;
        super.aiStep();
    }

    @Override
    protected boolean hurtByBody(Damage source, float amount, Targetable attacker) {
        if (DamageType.keyHasTag(source.type(), "bypasses_invulnerability")) return super.hurtByBody(source, amount, attacker);
        if (isInvulnerableTo(source) || invulnerabilityAnimationRemainingTicks > 0) return false;
        invulnerabilityAnimationRemainingTicks = 8;
        broadcastEntityEvent((byte) 66);
        CreakingHeartBlockEntity heart = heart();
        if (heart != null) {
            if (attacker instanceof Player) heart.creakingHurt(level);
            playHurtSound(source);
        }
        return true;
    }

    /** tearDown: 심장이 지켜 주던 크리킹이 무너진다. killer 는 심장을 부순 플레이어(없으면 null). */
    public void tearDown(Player killer) {
        AABB box = boundingBox();
        double cx = box.minX() + 0.5 * box.getXsize(), cy = box.minY() + 0.5 * box.getYsize(), cz = box.minZ() + 0.5 * box.getZsize();
        double dx = box.getXsize() * 0.3, dy = box.getYsize() * 0.3, dz = box.getZsize() * 0.3;
        level.sendParticles(new ParticleOptions.Block("minecraft:block_crumble", B.defaultState("minecraft:pale_oak_wood")),
                cx, cy, cz, 100, dx, dy, dz, 0.0);
        int heartState = CreakingHeartBlock.CREAKING.with(B.defaultState("minecraft:creaking_heart"), "active");
        level.sendParticles(new ParticleOptions.Block("minecraft:block_crumble", heartState), cx, cy, cz, 10, dx, dy, dz, 0.0);
        makeSound(getDeathSound());
        if (killer != null) KillCredit.award(killer, this, KillCredit.source("player_attack", killer, killer));
        discard();
    }

    @Override
    public boolean shouldSave() { return false; }   // EntityType.noSave

    @Override
    public boolean canUsePortal(boolean allowPassengers) { return false; }

    @Override
    protected boolean canAddPassenger(Rider r) { return false; }

    @Override
    protected boolean couldAcceptPassenger() { return false; }

    @Override
    protected PathNavigation createNavigation(ChunkLevel level) {
        return new GroundPathNavigation(this, level) {
            @Override
            protected PathFinder createPathFinder(int maxVisitedNodes) {
                nodeEvaluator = new HomeNodeEvaluator();
                return new PathFinder(nodeEvaluator, maxVisitedNodes);
            }

            @Override
            public void tick() { if (canMove()) super.tick(); }
        };
    }

    /** 집에서 32칸 넘게 멀어지는 칸은 막힌 것으로 본다(이미 더 먼 곳에 있으면 돌아오는 길은 허용). */
    private final class HomeNodeEvaluator extends WalkNodeEvaluator {
        @Override
        public PathType getPathType(PathfindingContext ctx, int x, int y, int z) {
            Pos home = homePos;
            if (home == null) return super.getPathType(ctx, x, y, z);
            double d = distSqr(home, x, y, z);
            Pos at = ctx.mobPosition();
            return d > 1024.0 && d >= distSqr(home, at.x(), at.y(), at.z()) ? PathType.BLOCKED : super.getPathType(ctx, x, y, z);
        }
    }

    private static double distSqr(Pos a, int x, int y, int z) {
        double dx = a.x() - x, dy = a.y() - y, dz = a.z() - z;
        return dx * dx + dy * dy + dz * dz;
    }
}
