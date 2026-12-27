// 바닐라 LongJumpToRandomPos: 쿨다운이 끝나면 주변 후보 칸 중 무작위(거리 제곱 가중)로 골라 40틱 준비 뒤 포물선으로 뛴다.
package org.domi.furnace.server.entity.ai.behavior;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiPredicate;
import java.util.function.Function;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.AABB;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.PathfinderMob;
import org.domi.furnace.server.entity.ai.brain.BlockPosTracker;
import org.domi.furnace.server.entity.ai.brain.MemoryModuleType;
import org.domi.furnace.server.entity.ai.brain.MemoryStatus;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.ai.behavior.LongJumpToRandomPos")
public class LongJumpToRandomPos<E extends PathfinderMob> extends Behavior<E> {
    protected static final int FIND_JUMP_TRIES = 20;
    private static final int PREPARE_JUMP_DURATION = 40;
    protected static final int MIN_PATHFIND_DISTANCE_TO_VALID_JUMP = 8;
    private static final int TIME_OUT_DURATION = 200;
    private static final List<Integer> ALLOWED_ANGLES = List.of(65, 70, 75, 80);
    private final UniformInt timeBetweenLongJumps;
    protected final int maxLongJumpHeight;
    protected final int maxLongJumpWidth;
    protected final float maxJumpVelocity;
    protected JumpCandidates jumpCandidates = new JumpCandidates();
    protected Optional<double[]> initialPosition = Optional.empty();
    protected double[] chosenJump;
    protected int findJumpTries;
    protected long prepareJumpStart;
    private final Function<E, String> getJumpSound;
    private final BiPredicate<E, Pos> acceptableLandingSpot;

    public LongJumpToRandomPos(UniformInt time, int height, int width, float vel, Function<E, String> sound) {
        this(time, height, width, vel, sound, LongJumpToRandomPos::defaultAcceptableLandingSpot);
    }

    public static <E extends PathfinderMob> boolean defaultAcceptableLandingSpot(E mob, Pos pos) {
        ChunkLevel level = mob.level();
        Pos below = pos.below();
        return B.isFullOcclusion(level.getBlockState(below))
                && mob.getPathfindingMalus(org.domi.furnace.server.entity.ai.navigation.WalkNodeEvaluator.getPathTypeStatic(new org.domi.furnace.server.entity.ai.navigation.PathfindingContext(level, mob), pos)) == 0.0F;
    }

    public LongJumpToRandomPos(UniformInt time, int height, int width, float vel, Function<E, String> sound, BiPredicate<E, Pos> acceptable) {
        super(Map.of(MemoryModuleType.LOOK_TARGET, MemoryStatus.REGISTERED, MemoryModuleType.LONG_JUMP_COOLDOWN_TICKS, MemoryStatus.VALUE_ABSENT,
                MemoryModuleType.LONG_JUMP_MID_JUMP, MemoryStatus.VALUE_ABSENT), TIME_OUT_DURATION);
        this.timeBetweenLongJumps = time;
        this.maxLongJumpHeight = height;
        this.maxLongJumpWidth = width;
        this.maxJumpVelocity = vel;
        this.getJumpSound = sound;
        this.acceptableLandingSpot = acceptable;
    }

    @Override
    protected boolean checkExtraStartConditions(ChunkLevel level, PathfinderMob mob) {
        boolean ok = mob.onGround() && !mob.isInWater() && !mob.isInLava() && !B.is(level.getBlockState(mob.blockPosition()), "minecraft:honey_block");
        if (!ok) mob.getBrain().setMemory(MemoryModuleType.LONG_JUMP_COOLDOWN_TICKS, timeBetweenLongJumps.sample(level.random()) / 2);
        return ok;
    }

    @Override
    protected boolean canStillUse(ChunkLevel level, E mob, long gameTime) {
        boolean ok = initialPosition.isPresent() && java.util.Arrays.equals(initialPosition.get(), new double[] {mob.x(), mob.y(), mob.z()}) && findJumpTries > 0
                && !mob.isInWaterOrBubble() && (chosenJump != null || !jumpCandidates.isEmpty());
        if (!ok && mob.getBrain().getMemory(MemoryModuleType.LONG_JUMP_MID_JUMP).isEmpty()) {
            mob.getBrain().setMemory(MemoryModuleType.LONG_JUMP_COOLDOWN_TICKS, timeBetweenLongJumps.sample(level.random()) / 2);
            mob.getBrain().eraseMemory(MemoryModuleType.LOOK_TARGET);
        }
        return ok;
    }

    @Override
    protected void start(ChunkLevel level, E mob, long gameTime) {
        chosenJump = null;
        findJumpTries = FIND_JUMP_TRIES;
        initialPosition = Optional.of(new double[] {mob.x(), mob.y(), mob.z()});
        jumpCandidates = new JumpCandidates(mob.blockPosition(), maxLongJumpWidth, maxLongJumpHeight);
    }

    @Override
    protected void tick(ChunkLevel level, E mob, long gameTime) {
        if (chosenJump != null) {
            if (gameTime - prepareJumpStart >= PREPARE_JUMP_DURATION) {
                mob.setYRot(mob.yBodyRot());
                mob.setDiscardFriction(true);
                double len = Math.sqrt(chosenJump[0] * chosenJump[0] + chosenJump[1] * chosenJump[1] + chosenJump[2] * chosenJump[2]);
                double d = len + mob.getJumpBoostPower();
                mob.setDeltaMovement(chosenJump[0] * (d / len), chosenJump[1] * (d / len), chosenJump[2] * (d / len));
                mob.getBrain().setMemory(MemoryModuleType.LONG_JUMP_MID_JUMP, true);
                level.playSound(null, mob, getJumpSound.apply(mob), "neutral", 1.0F, 1.0F);
            }
        } else {
            findJumpTries--;
            // 후보마다 길을 찾는다(평평한 땅이면 한 틱에 수백 번) — 몹도 블록도 그대로라 칸 판정을 이어 쓴다
            mob.getNavigation().batch(() -> pickCandidate(level, mob, gameTime));
        }
    }

    protected void pickCandidate(ChunkLevel level, E mob, long gameTime) {
        while (!jumpCandidates.isEmpty()) {
            Pos pos = getJumpCandidate(level);
            if (pos == null) continue;
            if (isAcceptableLandingPosition(level, mob, pos)) {
                double[] center = {pos.x() + 0.5, pos.y() + 0.5, pos.z() + 0.5};
                double[] jump = calculateOptimalJumpVector(mob, center);
                if (jump != null) {
                    mob.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new BlockPosTracker(pos));
                    var path = mob.getNavigation().createPath(pos, 0, 8);
                    if (path == null || !path.canReach()) {
                        chosenJump = jump;
                        prepareJumpStart = gameTime;
                        return;
                    }
                }
            }
        }
    }

    /** 다음 후보(고르면 목록에서 빠진다). 없으면 null. */
    protected Pos getJumpCandidate(ChunkLevel level) { return jumpCandidates.take(level.random()); }

    private boolean isAcceptableLandingPosition(ChunkLevel level, E mob, Pos pos) {
        Pos here = mob.blockPosition();
        if (here.x() == pos.x() && here.z() == pos.z()) return false;
        return acceptableLandingSpot.test(mob, pos);
    }

    protected double[] calculateOptimalJumpVector(PathfinderMob mob, double[] target) {
        List<Integer> angles = new ArrayList<>(ALLOWED_ANGLES);
        Collections.shuffle(angles);
        for (int angle : angles) {
            Optional<double[]> v = calculateJumpVectorForAngle(mob, target, angle);
            if (v.isPresent()) return v.get();
        }
        return null;
    }

    /** calculateJumpVectorForAngle: 목표보다 반 칸 앞까지 포물선으로 뛰는 속도. 너무 빠르거나 길이 막히면 없음. */
    private Optional<double[]> calculateJumpVectorForAngle(PathfinderMob mob, double[] target, int angleDeg) {
        double mx = mob.x(), my = mob.y(), mz = mob.z();
        double dirX = target[0] - mx, dirZ = target[2] - mz;
        double dl = Math.sqrt(dirX * dirX + dirZ * dirZ);
        double nx = dl < 1.0E-4 ? 0.0 : dirX / dl * 0.5, nz = dl < 1.0E-4 ? 0.0 : dirZ / dl * 0.5;
        double ax = target[0] - nx, ay = target[1], az = target[2] - nz;
        double dx = ax - mx, dy = ay - my, dz = az - mz;
        float angle = angleDeg * (float) Math.PI / 180.0F;
        double horizAngle = Math.atan2(dz, dx);
        double horizSqr = dx * dx + dz * dz;
        double horiz = Math.sqrt(horizSqr);
        double gravity = 0.08;
        double sin2a = Math.sin(2.0F * angle);
        double cos2a = Math.pow(Math.cos(angle), 2.0);
        double sina = Math.sin(angle);
        double cosa = Math.cos(angle);
        double sinH = Math.sin(horizAngle);
        double cosH = Math.cos(horizAngle);
        double v2 = horizSqr * gravity / (horiz * sin2a - 2.0 * dy * cos2a);
        if (v2 < 0.0) return Optional.empty();
        double v = Math.sqrt(v2);
        if (v > maxJumpVelocity) return Optional.empty();
        double vh = v * cosa, vy = v * sina;
        int steps = (int) Math.ceil(horiz / vh) * 2;
        var dims = mob.getDimensions(org.domi.furnace.server.entity.Entity.POSE_LONG_JUMPING);
        float width = dims.width(), height = dims.height();
        double d = 0.0;
        double[] prev = null;
        for (int i = 0; i < steps - 1; i++) {
            d += horiz / steps;
            double h = sina / cosa * d - Math.pow(d, 2.0) * gravity / (2.0 * v2 * Math.pow(cosa, 2.0));
            double[] p = {mx + d * cosH, my + h, mz + d * sinH};
            if (prev != null && !isClearTransition(mob, width, height, prev, p)) return Optional.empty();
            prev = p;
        }
        return Optional.of(new double[] {vh * cosH * 0.95F, vy * 0.95F, vh * sinH * 0.95F});
    }

    private static boolean isClearTransition(PathfinderMob mob, float width, float height, double[] from, double[] to) {
        double dx = to[0] - from[0], dy = to[1] - from[1], dz = to[2] - from[2];
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double d = Math.min(width, height);
        int steps = (int) Math.ceil(len / d);
        double ux = len < 1.0E-4 ? 0.0 : dx / len, uy = len < 1.0E-4 ? 0.0 : dy / len, uz = len < 1.0E-4 ? 0.0 : dz / len;
        double[] cur = from;
        for (int i = 0; i < steps; i++) {
            cur = i == steps - 1 ? to : new double[] {cur[0] + ux * d * 0.9F, cur[1] + uy * d * 0.9F, cur[2] + uz * d * 0.9F};
            float hw = width / 2.0F;
            AABB box = new AABB(cur[0] - hw, cur[1], cur[2] - hw, cur[0] + hw, cur[1] + height, cur[2] + hw);
            if (!mob.level().noCollision(mob, box)) return false;
        }
        return true;
    }
}
