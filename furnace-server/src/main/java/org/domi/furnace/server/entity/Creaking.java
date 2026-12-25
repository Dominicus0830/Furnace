// 바닐라 Creaking(1.21.3): 보고 있는 동안은 얼어붙고, 12칸 안에서 눈이 마주치면 깨어나 쫓아온다.
package org.domi.furnace.server.entity;

import java.util.List;
import java.util.function.Predicate;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.attribute.AttributeMap;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.ai.brain.Brain;
import org.domi.furnace.server.entity.ai.brain.MemoryModuleType;
import org.domi.furnace.server.entity.ai.control.BodyRotationControl;
import org.domi.furnace.server.entity.ai.control.JumpControl;
import org.domi.furnace.server.entity.ai.control.LookControl;
import org.domi.furnace.server.entity.ai.control.MoveControl;
import org.domi.furnace.server.net.protocol.play.SetEntityData;
import org.domi.furnace.server.world.gameevent.GameEvent;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.monster.creaking.Creaking")
public class Creaking extends Monster {

    public static final int DATA_CAN_MOVE = EntityDataIds.Creaking_CAN_MOVE;
    public static final int DATA_IS_ACTIVE = EntityDataIds.Creaking_IS_ACTIVE;

    private int attackAnimationRemainingTicks;

    public Creaking(ChunkLevel level, int id) { this(EntityType.CREAKING, level, id); }

    protected Creaking(EntityType type, ChunkLevel level, int id) {
        super(type, level, id);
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

    @SuppressWarnings("unchecked")
    public Brain<Creaking> creakingBrain() { return (Brain<Creaking>) brain; }

    @Override
    protected void createAttributes(AttributeMap map) {
        super.createAttributes(map);
        map.add(Attribute.MAX_HEALTH, 1.0).add(Attribute.MOVEMENT_SPEED, 0.3F).add(Attribute.ATTACK_DAMAGE, 2.0)
                .add(Attribute.FOLLOW_RANGE, 32.0).add(Attribute.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_CAN_MOVE, SetEntityData.SERIALIZER_BOOLEAN, true);
        entityData.define(DATA_IS_ACTIVE, SetEntityData.SERIALIZER_BOOLEAN, false);
    }

    public boolean canMove() { return (Boolean) entityData.get(DATA_CAN_MOVE); }

    public boolean isActive() { return (Boolean) entityData.get(DATA_IS_ACTIVE); }

    public void setIsActive(boolean active) { entityData.set(DATA_IS_ACTIVE, active); }

    @Override
    protected void aiStep() {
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

    /** checkCanMove: 16칸 안 플레이어 가운데 누가 보고 있으면 멈춘다. 깨기 전에는 12칸 안에서 마주 봐야 깨어난다. */
    private boolean checkCanMove() {
        List<Player> players = creakingBrain().getMemory(MemoryModuleType.NEAREST_PLAYERS).orElse(List.of());
        if (players.isEmpty()) {
            if (isActive()) {
                gameEvent(GameEvent.ENTITY_ACTION);
                makeSound("minecraft:entity.creaking.deactivate");
                setIsActive(false);
            }
            return true;
        }
        Predicate<Player> filter = isActive() ? LivingEntity::notWearingDisguise : p -> true;
        for (Player player : players) {
            if (!player.vitals().isCreative()
                    && isLookingAtMe(player, 0.5, false, true, filter, eyeY(), y(), (eyeY() + y()) / 2.0)) {
                if (isActive()) return false;
                double dx = player.x() - x(), dy = player.y() - y(), dz = player.z() - z();
                if (dx * dx + dy * dy + dz * dz < 144.0) {
                    gameEvent(GameEvent.ENTITY_ACTION);
                    makeSound("minecraft:entity.creaking.activate");
                    setIsActive(true);
                    creakingBrain().setMemory(MemoryModuleType.ATTACK_TARGET, player);
                    return false;
                }
            }
        }
        return true;
    }

    @Override
    protected void customServerAiStep() {
        creakingBrain().tick(level, this);
        CreakingAi.updateActivity(this);
    }

    @Override
    public boolean doHurtTarget(Targetable target) {
        attackAnimationRemainingTicks = 20;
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

    @Override protected String getHurtSound(Damage source) { return "minecraft:entity.creaking.sway"; }

    @Override protected String getDeathSound() { return "minecraft:entity.creaking.death"; }

    @Override
    protected void playStepSound(Pos pos, int state) { playSound("minecraft:entity.creaking.step", 0.15F, 1.0F); }
}
