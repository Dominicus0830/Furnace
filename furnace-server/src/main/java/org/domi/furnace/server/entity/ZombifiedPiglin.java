// 바닐라 ZombifiedPiglin: 불에 면역인 중립 좀비. 맞으면 화나서(속도 +0.05) 같은 종류에게 알리고 함께 쫓는다. 황금 검을 든다.
package org.domi.furnace.server.entity;

import org.domi.furnace.api.event.entity.EntityTargetEvent.TargetReason;
import java.util.UUID;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.attribute.AttributeMap;
import org.domi.furnace.server.attribute.AttributeModifier;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.entity.ai.behavior.UniformInt;
import org.domi.furnace.server.entity.ai.goal.*;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.monster.ZombifiedPiglin")
public class ZombifiedPiglin extends Zombie implements NeutralMob {
    private static final UUID SPEED_MODIFIER_ATTACKING_ID = UUID.fromString("49455A49-7EC5-45BA-B886-3B90B23A1718");
    private static final AttributeModifier SPEED_MODIFIER_ATTACKING = new AttributeModifier(SPEED_MODIFIER_ATTACKING_ID, "Attacking speed boost", 0.05, AttributeModifier.ADD_VALUE);
    private int playFirstAngerSoundIn;
    private int remainingPersistentAngerTime;
    private UUID persistentAngerTarget;
    private int ticksUntilNextAlert;
    // 바닐라 TimeUtil.rangeOfSeconds 값(틱): 첫 화난 소리 0~1초, 알림 4~6초, 화 20~39초
    private static final UniformInt FIRST_ANGER_SOUND_DELAY = UniformInt.of(0, 20);
    private static final UniformInt ALERT_INTERVAL = UniformInt.of(80, 120);
    private static final UniformInt PERSISTENT_ANGER_TIME = UniformInt.of(400, 780);
    /** Paper pathfinderGoalHurtByTarget: PigZombieAngerEvent 가 취소되면 멈춘다. */
    private HurtByTargetGoal pathfinderGoalHurtByTarget;

    public ZombifiedPiglin(ChunkLevel level, int id) {
        super(EntityType.ZOMBIFIED_PIGLIN, level, id);
        setPathfindingMalus(org.domi.furnace.server.entity.ai.navigation.PathType.LAVA, 8.0F);
    }

    @Override
    protected void createAttributes(AttributeMap map) {
        super.createAttributes(map);
        map.add(Attribute.SPAWN_REINFORCEMENTS, 0.0).add(Attribute.MOVEMENT_SPEED, 0.23F).add(Attribute.ATTACK_DAMAGE, 5.0);
    }

    @Override
    protected void addBehaviourGoals() {
        goalSelector.addGoal(2, new ZombieAttackGoal(this, 1.0, false));
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.0));
        pathfinderGoalHurtByTarget = new HurtByTargetGoal(this);
        targetSelector.addGoal(1, pathfinderGoalHurtByTarget.setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal(this, Player.class, 10, true, false, t -> isAngryAt(t)));
        targetSelector.addGoal(3, new ResetUniversalAngerTargetGoal<>(this, true));
    }

    @Override protected boolean convertsInWater() { return false; }

    @Override
    protected void customServerAiStep() {
        var speed = attributes().get(Attribute.MOVEMENT_SPEED);
        if (isAngry()) {
            if (!isBaby() && !speed.hasModifier(SPEED_MODIFIER_ATTACKING_ID)) speed.addOrReplaceTransientModifier(SPEED_MODIFIER_ATTACKING);
            maybePlayFirstAngerSound();
        } else if (speed.hasModifier(SPEED_MODIFIER_ATTACKING_ID)) {
            speed.removeModifier(SPEED_MODIFIER_ATTACKING_ID);
        }
        updatePersistentAnger(true);
        if (getTarget() != null) maybeAlertOthers();
        if (isAngry()) lastHurtByPlayerTime = tickCount;
        super.customServerAiStep();
    }

    private void maybePlayFirstAngerSound() {
        if (playFirstAngerSoundIn > 0) {
            playFirstAngerSoundIn--;
            if (playFirstAngerSoundIn == 0) playAngerSound();
        }
    }

    private void maybeAlertOthers() {
        if (ticksUntilNextAlert > 0) {
            ticksUntilNextAlert--;
        } else {
            Targetable t = getTarget();
            if (hasLineOfSight(t)) alertOthers();
            ticksUntilNextAlert = ALERT_INTERVAL.sample(random);
        }
    }

    private void alertOthers() {
        double d = attributeValue(Attribute.FOLLOW_RANGE);
        var box = boundingBox().inflate(d, 10.0, d);
        for (var other : level.getEntitiesOfClass(ZombifiedPiglin.class, box, e -> e != this && e.getTarget() == null)) {
            if (!other.isAlliedTo(getTarget())) other.setTarget(getTarget(), TargetReason.TARGET_ATTACKED_NEARBY_ENTITY, true);
        }
    }

    private void playAngerSound() { playSound("entity.zombified_piglin.angry", getSoundVolume() * 2.0F, getVoicePitch() * 1.8F); }

    @Override
    public boolean setTarget(Targetable t, TargetReason reason, boolean fireEvent) {
        if (getTarget() == null && t != null) {
            playFirstAngerSoundIn = FIRST_ANGER_SOUND_DELAY.sample(random);
            ticksUntilNextAlert = ALERT_INTERVAL.sample(random);
        }
        if (t instanceof Player p) setLastHurtByPlayer(p);
        return super.setTarget(t, reason, fireEvent);
    }

    /** Paper: 화낼 시간을 뽑아 PigZombieAngerEvent. 취소면 화난 대상을 지우고 맞은 대상 목표를 멈춘다. */
    @Override
    public void startPersistentAngerTimer() {
        UUID id = getPersistentAngerTarget();
        Targetable target = level == null || id == null ? null : level.getTargetableByUuid(id);
        int anger = PERSISTENT_ANGER_TIME.sample(random);
        Integer v = level == null ? Integer.valueOf(anger) : level.gameEvents().pigZombieAnger(this, target, anger);
        if (v == null) {
            setPersistentAngerTarget(null);
            if (pathfinderGoalHurtByTarget != null) pathfinderGoalHurtByTarget.stop();
            return;
        }
        setRemainingPersistentAngerTime(v);
    }

    @Override public void setRemainingPersistentAngerTime(int t) { remainingPersistentAngerTime = t; }

    @Override public int getRemainingPersistentAngerTime() { return remainingPersistentAngerTime; }

    @Override public void setPersistentAngerTarget(UUID u) { persistentAngerTarget = u; }

    @Override public UUID getPersistentAngerTarget() { return persistentAngerTarget; }

    @Override public boolean canAttackTarget(Targetable t) { return canAttackType(t); }

    @Override
    protected void populateDefaultEquipmentSlots(org.domi.furnace.server.block.RandomSource r, DifficultyInstance difficulty) {
        setItemSlot(EquipmentSlot.MAINHAND, stackOf("minecraft:golden_sword"));
    }

    @Override
    public void randomizeReinforcementsChance() { attributes().get(Attribute.SPAWN_REINFORCEMENTS).setBaseValue(0.0); }

    @Override public String getAmbientSound() { return isAngry() ? "entity.zombified_piglin.angry" : "entity.zombified_piglin.ambient"; }

    @Override protected String getHurtSound(Damage source) { return "entity.zombified_piglin.hurt"; }

    @Override protected String getDeathSound() { return "entity.zombified_piglin.death"; }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        addPersistentAngerSaveData(tag);
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        readPersistentAngerSaveData(tag);
    }

    /** ZombifiedPiglin.isPreventingPlayerRest: 그 플레이어에게 화났을 때만. */
    @Override
    public boolean isPreventingPlayerRest(Player player) { return isAngryAt(player); }

    /** getStandingEyeHeight(1.20.1). */
    @Override
    protected float getStandingEyeHeight(int pose, EntityDimensions d) { return isBaby() ? 0.96999997F : 1.79F; }

    @Override
    public double getMyRidingOffset() { return isBaby() ? -0.05 : -0.45; }

    @Override public boolean wantsToPickUp(ItemStack stack) { return canHoldItem(stack); }
}
