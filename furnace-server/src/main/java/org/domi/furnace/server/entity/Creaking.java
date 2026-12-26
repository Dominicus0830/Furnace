// 바닐라 Creaking: 보고 있는 동안은 얼어붙고, 12칸 안에서 눈이 마주치면 깨어나 쫓아온다.
// 심장이 불러낸 것(home_pos 가 있음)은 다치지 않고, 심장이 없어지면 45틱 동안 비틀거리다 무너진다.
package org.domi.furnace.server.entity;

import java.util.List;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.attribute.AttributeMap;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.CreakingHeartBlockEntity;
import org.domi.furnace.server.block.types.CreakingHeartBlock;
import org.domi.furnace.server.entity.ai.brain.Brain;
import org.domi.furnace.server.entity.ai.brain.MemoryModuleType;
import org.domi.furnace.server.entity.ai.control.BodyRotationControl;
import org.domi.furnace.server.entity.ai.control.JumpControl;
import org.domi.furnace.server.entity.ai.control.LookControl;
import org.domi.furnace.server.entity.ai.control.MoveControl;
import org.domi.furnace.server.entity.ai.navigation.GroundPathNavigation;
import org.domi.furnace.server.entity.ai.navigation.PathFinder;
import org.domi.furnace.server.entity.ai.navigation.PathNavigation;
import org.domi.furnace.server.entity.ai.navigation.PathType;
import org.domi.furnace.server.entity.ai.navigation.PathfindingContext;
import org.domi.furnace.server.entity.ai.navigation.WalkNodeEvaluator;
import org.domi.furnace.server.entity.damage.DamageSource;
import org.domi.furnace.server.entity.damage.DamageType;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.ParticleOptions;
import org.domi.furnace.server.net.protocol.play.SetEntityData;
import org.domi.furnace.server.world.gameevent.GameEvent;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.monster.creaking.Creaking")
public class Creaking extends Monster {

    public static final int DATA_CAN_MOVE = EntityDataIds.Creaking_CAN_MOVE;
    public static final int DATA_IS_ACTIVE = EntityDataIds.Creaking_IS_ACTIVE;
    public static final int DATA_IS_TEARING_DOWN = EntityDataIds.Creaking_IS_TEARING_DOWN;
    public static final int DATA_HOME_POS = EntityDataIds.Creaking_HOME_POS;

    private int attackAnimationRemainingTicks;
    private int invulnerabilityAnimationRemainingTicks;
    private int playerStuckCounter;

    public Creaking(ChunkLevel level, int id) {
        super(EntityType.CREAKING, level, id);
        lookControl = new LookControl(this) {
            @Override public void tick() { if (canMove()) super.tick(); }
        };
        moveControl = new MoveControl(this) {
            @Override public void tick() { if (canMove()) super.tick(); }
        };
        jumpControl = new JumpControl(this) {
            @Override public void tick() {
                if (canMove()) super.tick();
                else setJumping(false);
            }
        };
        bodyRotationControl = new BodyRotationControl(this) {
            @Override public void clientTick() { if (canMove()) super.clientTick(); }
        };
        navigation.setCanFloat(true);
        xpReward = 0;
        brain = CreakingAi.makeBrain(this);
    }

    /** setTransient: 심장에 묶는다. 불은 피하지 않고 다른 위험한 칸은 조금만 피한다. */
    public void setTransient(Pos home) {
        setHomePos(home);
        setPathfindingMalus(PathType.DAMAGE_OTHER, 8.0F);
        setPathfindingMalus(PathType.POWDER_SNOW, 8.0F);
        setPathfindingMalus(PathType.LAVA, 8.0F);
        setPathfindingMalus(PathType.DAMAGE_FIRE, 0.0F);
        setPathfindingMalus(PathType.DANGER_FIRE, 0.0F);
    }

    public boolean isHeartBound() { return getHomePos() != null; }

    @SuppressWarnings("unchecked")
    public Brain<Creaking> creakingBrain() { return (Brain<Creaking>) brain; }

    @Override
    protected void createAttributes(AttributeMap map) {
        super.createAttributes(map);
        map.add(Attribute.MAX_HEALTH, 1.0).add(Attribute.MOVEMENT_SPEED, 0.4F).add(Attribute.ATTACK_DAMAGE, 3.0)
                .add(Attribute.FOLLOW_RANGE, 32.0).add(Attribute.STEP_HEIGHT, 1.0625);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_CAN_MOVE, SetEntityData.SERIALIZER_BOOLEAN, true);
        entityData.define(DATA_IS_ACTIVE, SetEntityData.SERIALIZER_BOOLEAN, false);
        entityData.define(DATA_IS_TEARING_DOWN, SetEntityData.SERIALIZER_BOOLEAN, false);
        entityData.define(DATA_HOME_POS, SetEntityData.SERIALIZER_OPTIONAL_BLOCK_POS, null);
    }

    public boolean canMove() { return (Boolean) entityData.get(DATA_CAN_MOVE); }

    public boolean isActive() { return (Boolean) entityData.get(DATA_IS_ACTIVE); }

    public void setIsActive(boolean active) { entityData.set(DATA_IS_ACTIVE, active); }

    /** 심장의 자리(심장에 묶이지 않았으면 null). */
    public Pos getHomePos() { return (Pos) entityData.get(DATA_HOME_POS); }

    public void setHomePos(Pos home) { entityData.set(DATA_HOME_POS, home); }

    public boolean isTearingDown() { return (Boolean) entityData.get(DATA_IS_TEARING_DOWN); }

    public void setTearingDown() { entityData.set(DATA_IS_TEARING_DOWN, true); }

    private CreakingHeartBlockEntity heart() {
        Pos home = getHomePos();
        return home != null && level.getBlockEntity(home) instanceof CreakingHeartBlockEntity be && be.isProtector(this) ? be : null;
    }

    @Override
    public void tick() {
        if (isHeartBound() && heart() == null) setHealth(0.0F);
        super.tick();
    }

    @Override
    protected void tickDeath() {
        if (isHeartBound() && isTearingDown()) {
            deathTime++;
            if (deathTime > 45 && !isRemoved()) tearDown();
        } else {
            super.tickDeath();
        }
    }

    /** hurtServer: 심장에 묶인 크리킹은 다치지 않고, 살아 있는 것·투사체·플레이어가 때렸을 때만 심장에 알린다. */
    @Override
    protected boolean hurtByBody(Damage source, float amount, Targetable attacker) {
        if (!isHeartBound() || DamageType.keyHasTag(source.type(), "bypasses_invulnerability")) return super.hurtByBody(source, amount, attacker);
        if (isInvulnerableTo(source) || invulnerabilityAnimationRemainingTicks > 0 || isDeadOrDying()) return false;
        Player player = blameForDamage(attacker);
        if (!hurtDirectlyByLivingOrProjectile(attacker) && player == null) return false;
        invulnerabilityAnimationRemainingTicks = 8;
        broadcastEntityEvent((byte) 66);
        CreakingHeartBlockEntity heart = heart();
        if (heart != null) {
            if (player != null) heart.creakingHurt(level);
            playHurtSound(source);
        }
        return true;
    }

    /** tearDown: 조각 입자를 뿌리고 사라진다. */
    public void tearDown() {
        AABB box = boundingBox();
        double cx = box.minX() + 0.5 * box.getXsize(), cy = box.minY() + 0.5 * box.getYsize(), cz = box.minZ() + 0.5 * box.getZsize();
        double dx = box.getXsize() * 0.3, dy = box.getYsize() * 0.3, dz = box.getZsize() * 0.3;
        level.sendParticles(new ParticleOptions.Block("minecraft:block_crumble", B.defaultState("minecraft:pale_oak_wood")),
                cx, cy, cz, 100, dx, dy, dz, 0.0);
        int heartState = CreakingHeartBlock.ACTIVE.with(B.defaultState("minecraft:creaking_heart"), true);
        level.sendParticles(new ParticleOptions.Block("minecraft:block_crumble", heartState), cx, cy, cz, 10, dx, dy, dz, 0.0);
        makeSound(getDeathSound());
        discard();
    }

    /** creakingDeathEffects: 심장이 부서졌다 — 부순 쪽에 처치를 매기고 비틀거리는 소리를 낸다. */
    public void creakingDeathEffects(DamageSource source) {
        blameForDamage(source.attacker());
        dieFrom(source);
        makeSound("minecraft:entity.creaking.twitch");
    }

    @Override public boolean fireImmune() { return isHeartBound() || super.fireImmune(); }

    @Override public boolean canBeNameTagged() { return !isHeartBound() && super.canBeNameTagged(); }

    @Override public boolean canUsePortal(boolean allowPassengers) { return !isHeartBound() && super.canUsePortal(allowPassengers); }

    @Override protected boolean canAddPassenger(Rider r) { return !isHeartBound() && super.canAddPassenger(r); }

    @Override protected boolean couldAcceptPassenger() { return !isHeartBound() && super.couldAcceptPassenger(); }

    /** playerIsStuckInYou: 플레이어 눈이 몸 상자 안에 다섯 번 이어서 들어 있었는가(심장이 볼 때마다 한 번). */
    public boolean playerIsStuckInYou() {
        AABB box = boundingBox();
        for (Player player : creakingBrain().getMemory(MemoryModuleType.NEAREST_PLAYERS).orElse(List.of())) {
            if (box.contains(player.x(), player.eyeY(), player.z())) return ++playerStuckCounter > 4;
        }
        playerStuckCounter = 0;
        return false;
    }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        Pos home = getHomePos();
        if (home != null) tag.putIntArray("home_pos", new int[] {home.x(), home.y(), home.z()});
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        if (tag.tags().get("home_pos") instanceof int[] a && a.length == 3) setTransient(new Pos(a[0], a[1], a[2]));
    }

    @Override
    protected PathNavigation createNavigation(ChunkLevel level) {
        return new GroundPathNavigation(this, level) {
            @Override
            protected PathFinder createPathFinder(int maxVisitedNodes) {
                nodeEvaluator = new HomeNodeEvaluator();
                nodeEvaluator.setCanPassDoors(true);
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
            Pos home = getHomePos();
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

    @Override
    protected void aiStep() {
        if (invulnerabilityAnimationRemainingTicks > 0) invulnerabilityAnimationRemainingTicks--;
        if (attackAnimationRemainingTicks > 0) attackAnimationRemainingTicks--;
        boolean before = canMove();
        boolean now = checkCanMove();
        if (now != before) {
            gameEvent(GameEvent.ENTITY_ACTION);
            if (now) {
                makeSound("minecraft:entity.creaking.unfreeze");
            } else {
                stopInPlace();
                makeSound("minecraft:entity.creaking.freeze");
            }
        }
        entityData.set(DATA_CAN_MOVE, now);
        super.aiStep();
    }

    /** checkCanMove: 가까운 플레이어 가운데 누가 보고 있으면 멈춘다. 깨기 전에는 12칸 안에서 마주 봐야 깨어난다. */
    private boolean checkCanMove() {
        boolean active = isActive();
        boolean anyone = false;
        for (Player player : creakingBrain().getMemory(MemoryModuleType.NEAREST_PLAYERS).orElse(List.of())) {
            if (level.difficulty() == 0 || !player.canBeSeenAsEnemy() || isAlliedTo(player)) continue;   // canAttack(player)
            anyone = true;
            if (active && !LivingEntity.notWearingDisguise(player)) continue;
            if (!isLookingAtMe(player, 0.5, false, true, p -> true, eyeY(), y() + 0.5 * (float) attributeValue(Attribute.SCALE), (eyeY() + y()) / 2.0)) continue;
            if (active) return false;
            double dx = player.x() - x(), dy = player.y() - y(), dz = player.z() - z();
            if (dx * dx + dy * dy + dz * dz < 144.0) {
                activate(player);
                return false;
            }
        }
        if (!anyone && active) deactivate();
        return true;
    }

    public void activate(Player player) {
        creakingBrain().setMemory(MemoryModuleType.ATTACK_TARGET, player);
        gameEvent(GameEvent.ENTITY_ACTION);
        makeSound("minecraft:entity.creaking.activate");
        setIsActive(true);
    }

    public void deactivate() {
        creakingBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
        gameEvent(GameEvent.ENTITY_ACTION);
        makeSound("minecraft:entity.creaking.deactivate");
        setIsActive(false);
    }

    @Override
    protected void customServerAiStep() {
        creakingBrain().tick(level, this);
        CreakingAi.updateActivity(this);
    }

    @Override
    public boolean doHurtTarget(Targetable target) {
        attackAnimationRemainingTicks = 15;
        broadcastEntityEvent((byte) 4);
        return super.doHurtTarget(target);
    }

    @Override
    protected void playAttackSound() { makeSound("minecraft:entity.creaking.attack"); }

    @Override
    public boolean isPushable() { return super.isPushable() && canMove(); }

    @Override
    public void knockback(double strength, double dx, double dz, Rider attacker, String cause) {
        if (canMove()) super.knockback(strength, dx, dz, attacker, cause);
    }

    @Override public Targetable getTarget() { return getTargetFromBrain(); }

    @Override
    public float getWalkTargetValue(Pos pos, ChunkLevel level) { return 0.0F; }

    @Override
    public String getAmbientSound() { return isActive() ? null : "minecraft:entity.creaking.ambient"; }

    @Override protected String getHurtSound(Damage source) { return isHeartBound() ? "minecraft:entity.creaking.sway" : super.getHurtSound(source); }

    @Override protected String getDeathSound() { return "minecraft:entity.creaking.death"; }

    @Override
    protected void playStepSound(Pos pos, int state) { playSound("minecraft:entity.creaking.step", 0.15F, 1.0F); }
}
