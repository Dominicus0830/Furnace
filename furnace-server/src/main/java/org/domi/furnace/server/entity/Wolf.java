// 바닐라 Wolf: 길들이기(뼈 1/3), 앉기, 목걸이 색, 분노(NeutralMob), 구걸. 길들이면 체력 20.
// TODO: 젖어 털기 입자, 죽음 알림.
package org.domi.furnace.server.entity;

import org.domi.furnace.api.event.entity.EntityTargetEvent.TargetReason;
import java.util.UUID;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.attribute.AttributeMap;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.ai.goal.*;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.animal.Wolf")
public class Wolf extends TamableAnimal implements NeutralMob {
    /** canBeLeashed(디컴파일 y): 늑대(cgh)는 분노 중이면 못 맨다. */
    @Override
    public boolean canBeLeashed() { return !isAngry() && super.canBeLeashed(); }


    public static final int DATA_INTERESTED_ID = EntityDataIds.Wolf_DATA_INTERESTED_ID, DATA_COLLAR_COLOR = EntityDataIds.Wolf_DATA_COLLAR_COLOR, DATA_REMAINING_ANGER_TIME = EntityDataIds.Wolf_DATA_REMAINING_ANGER_TIME;

    private boolean isWet, isShaking;
    private float shakeAnim, shakeAnimO;
    private UUID persistentAngerTarget;

    public Wolf(ChunkLevel level, int id) {
        super(EntityType.WOLF, level, id);
        setTame(false);
        setPathfindingMalus(org.domi.furnace.server.entity.ai.navigation.PathType.POWDER_SNOW, -1.0F);
        setPathfindingMalus(org.domi.furnace.server.entity.ai.navigation.PathType.DANGER_POWDER_SNOW, -1.0F);
    }

    @Override
    protected void createAttributes(AttributeMap map) {
        super.createAttributes(map);
        map.add(Attribute.MOVEMENT_SPEED, 0.3F).add(Attribute.MAX_HEALTH, 8.0).add(Attribute.ATTACK_DAMAGE, 2.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_INTERESTED_ID, SetEntityData.SERIALIZER_BOOLEAN, false);
        entityData.define(DATA_COLLAR_COLOR, SetEntityData.SERIALIZER_INT, DyeColor.RED.id());
        entityData.define(DATA_REMAINING_ANGER_TIME, SetEntityData.SERIALIZER_INT, 0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(1, new WolfPanicGoal(1.5));
        goalSelector.addGoal(2, new SitWhenOrderedToDoGoal(this));
        goalSelector.addGoal(3, new WolfAvoidEntityGoal(this, Llama.class, 24.0F, 1.5, 1.5));
        goalSelector.addGoal(4, new LeapAtTargetGoal(this, 0.4F));
        goalSelector.addGoal(5, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(6, new FollowOwnerGoal(this, 1.0, 10.0F, 2.0F, false));
        goalSelector.addGoal(7, new BreedGoal(this, 1.0));
        goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 1.0));
        goalSelector.addGoal(9, new BegGoal(this, 8.0F));
        goalSelector.addGoal(10, new LookAtPlayerGoal(this, 8.0F));
        goalSelector.addGoal(10, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
        targetSelector.addGoal(3, new HurtByTargetGoal(this).setAlertOthers());
        targetSelector.addGoal(4, new NearestAttackableTargetGoal(this, Player.class, 10, true, false, t -> isAngryAt(t)));
        targetSelector.addGoal(5, new NonTameRandomTargetGoal(this, Animal.class, false, t -> t instanceof Entity e && PREY.contains(e.type().name())));
        targetSelector.addGoal(6, new NonTameRandomTargetGoal(this, Turtle.class, false, Turtle.BABY_ON_LAND_SELECTOR));
        targetSelector.addGoal(7, new NearestAttackableTargetGoal(this, AbstractSkeleton.class, false));
        targetSelector.addGoal(8, new ResetUniversalAngerTargetGoal<>(this, true));
    }

    private static final java.util.Set<String> PREY = java.util.Set.of("minecraft:sheep", "minecraft:rabbit", "minecraft:fox");

    public DyeColor getCollarColor() { return DyeColor.byId((Integer) entityData.get(DATA_COLLAR_COLOR)); }

    public void setCollarColor(DyeColor c) { entityData.set(DATA_COLLAR_COLOR, c.id()); }

    public boolean isInterested() { return (Boolean) entityData.get(DATA_INTERESTED_ID); }

    /** 바닐라 Wolf.isWet: 물·비에 젖었다가 아직 털지 않았다. */
    public boolean isWet() { return isWet; }

    /** 바닐라 Wolf.getTailAngle: 화나면 1.5393804, 길들였으면 (0.55 - 잃은 체력 * 0.02) * π, 아니면 π/5. */
    public float getTailAngle() {
        if (isAngry()) return 1.5393804F;
        return isTame() ? (0.55F - (maxHealth() - health()) * 0.02F) * (float) Math.PI : (float) (Math.PI / 5);
    }

    public void setIsInterested(boolean v) { entityData.set(DATA_INTERESTED_ID, v); }

    @Override
    public void setTame(boolean tame) {
        super.setTame(tame);
        if (tame) {
            attributes().get(Attribute.MAX_HEALTH).setBaseValue(20.0);
            setHealth(20.0F);
        } else {
            attributes().get(Attribute.MAX_HEALTH).setBaseValue(8.0);
        }
        attributes().get(Attribute.ATTACK_DAMAGE).setBaseValue(4.0);
    }

    /** 바닐라 이름 그대로(NMS shim 이 읽는다): 먹이를 든 플레이어를 볼 때 머리 기울기. */
    private float interestedAngle, interestedAngleO;

    @Override
    public void tick() {
        super.tick();
        interestedAngleO = interestedAngle;
        if (isInterested()) interestedAngle += (1.0F - interestedAngle) * 0.4F;
        else interestedAngle += (0.0F - interestedAngle) * 0.4F;
        if (isInWaterRainOrBubble()) {
            isWet = true;
            if (isShaking) {
                broadcastEntityEvent((byte) 56);
                cancelShake();
            }
        } else if (isShaking) {
            if (shakeAnim == 0.0F) {   // 털기 시작 틱에 소리와 ENTITY_SHAKE(소리 높이는 난수 두 번)
                playSound("entity.wolf.shake", 0.4F, (random.nextFloat() - random.nextFloat()) * 0.2F + 1.0F);
                gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.ENTITY_SHAKE);
            }
            shakeAnimO = shakeAnim;
            shakeAnim += 0.05F;
            if (shakeAnimO >= 2.0F) {
                isWet = false;
                isShaking = false;
                shakeAnimO = 0.0F;
                shakeAnim = 0.0F;
            }
        }
    }

    private void cancelShake() {
        isShaking = false;
        shakeAnim = 0.0F;
        shakeAnimO = 0.0F;
    }

    /** Wolf.aiStep: 젖은 채 땅에 서서 걷지 않으면 털기 시작하고, 화난 시간을 줄인다. */
    @Override
    protected void aiStep() {
        super.aiStep();
        if (isWet && !isShaking && !getNavigation().isInProgress() && onGround()) {
            isShaking = true;
            shakeAnim = 0.0F;
            shakeAnimO = 0.0F;
            broadcastEntityEvent((byte) 8);
        }
        updatePersistentAnger(true);
    }

    @Override public int getMaxHeadXRot() { return isInSittingPose() ? 20 : super.getMaxHeadXRot(); }

    @Override
    protected boolean hurtByBody(Damage source, float amount, Targetable attacker) {
        if (isInvulnerableTo(source, attacker)) return false;
        setOrderedToSit(false);
        // 플레이어가 아닌 엔티티가 원인이면 피해가 (피해 + 1) / 2 로 준다
        if (attacker != null && !(attacker instanceof Player)) amount = (amount + 1.0F) / 2.0F;
        return super.hurtByBody(source, amount, attacker);
    }

    @Override
    public boolean doHurtTarget(Targetable t) {
        boolean hurt = t.hurtByMob(mobAttack(), (int) attributeValue(Attribute.ATTACK_DAMAGE), this);
        if (hurt) enchantDamageEffects(t);
        return hurt;
    }

    @Override
    public boolean interact(Player p, int hand, ItemStack held, org.domi.furnace.server.world.Region region) {
        String name = held.isEmpty() ? "" : ItemTools.itemName(held);
        if (isTame()) {
            if (isFood(held) && health() < maxHealth()) {
                usePlayerItem(p, hand, held);
                heal(MobItems.nutrition(held), org.domi.furnace.api.event.entity.EntityRegainHealthEvent.RegainReason.EATING);
                p.swing(hand, true);   // SUCCESS
                return true;
            }
            if (!(name.endsWith("_dye") && isOwnedBy(p))) {
                boolean handled = super.interact(p, hand, held, region);
                if ((!handled || isBaby()) && isOwnedBy(p)) {
                    setOrderedToSit(!isOrderedToSit());
                    jumping = false;
                    navigation.stop();
                    setTarget(null, TargetReason.FORGOT_TARGET, true);
                    p.swing(hand, true);   // SUCCESS
                    return true;
                }
                return handled;
            }
            DyeColor d = DyeColor.byKey(name.substring("minecraft:".length(), name.length() - "_dye".length()));
            if (d != getCollarColor()) {
                int color = level.gameEvents().entityDye(this, p, d.id());   // Paper EntityDyeEvent
                if (color < 0) return false;
                setCollarColor(DyeColor.byId(color));
                usePlayerItem(p, hand, held);
                p.swing(hand, true);   // SUCCESS
                return true;
            }
            return super.interact(p, hand, held, region);
        } else if (name.equals("minecraft:bone") && !isAngry()) {
            usePlayerItem(p, hand, held);
            tryToTame(p);
            p.swing(hand, true);   // SUCCESS
            return true;
        }
        return super.interact(p, hand, held, region);
    }

    @Override protected String getHurtSound(Damage source) { return "entity.wolf.hurt"; }

    private void tryToTame(Player p) {
        if (random.nextInt(3) == 0 && tameAllowed(p)) {
            tame(p);
            navigation.stop();
            setTarget(null);
            setOrderedToSit(true);
            broadcastEntityEvent((byte) 7);
        } else {
            broadcastEntityEvent((byte) 6);
        }
    }

    @Override public boolean isFood(ItemStack s) { return MobItems.isMeat(s); }

    @Override
    public boolean canMate(Animal o) {
        if (o == this) return false;
        if (!isTame()) return false;
        if (!(o instanceof Wolf w)) return false;
        if (!w.isTame()) return false;
        return w.isInSittingPose() ? false : isInLove() && w.isInLove();
    }

    @Override
    public AgeableMob getBreedOffspring(ChunkLevel level, AgeableMob partner) {
        Wolf child = new Wolf(level, level.nextEntityId());
        UUID owner = getOwnerUUID();
        if (owner != null) {
            child.setOwnerUUID(owner);
            child.setTame(true);
        }
        return child;
    }

    @Override
    public boolean wantsToAttack(Targetable target, Targetable owner) {
        if (target instanceof Entity e) {
            String t = e.type().name();
            if (t.equals("minecraft:creeper") || t.equals("minecraft:ghast")) return false;
            if (e instanceof Wolf w) return !w.isTame() || w.getOwner() != owner;
        }
        // 플레이어끼리 때릴 수 없으면(주인 쪽 pvp 꺼짐·같은 팀이고 아군 피해 꺼짐) 주인의 적이 플레이어라도 공격하지 않는다
        if (target instanceof Player tp && owner instanceof Player op && !op.canHarmPlayer(tp, level.pvp())) return false;
        if (target instanceof AbstractHorse h && h.isTamed()) return false;
        return !(target instanceof TamableAnimal ta && ta.isTame());
    }

    @Override public boolean canAttackTarget(Targetable t) { return canAttackType(t); }

    @Override public int getRemainingPersistentAngerTime() { return (Integer) entityData.get(DATA_REMAINING_ANGER_TIME); }

    @Override public void setRemainingPersistentAngerTime(int t) { entityData.set(DATA_REMAINING_ANGER_TIME, t); }

    @Override public UUID getPersistentAngerTarget() { return persistentAngerTarget; }

    @Override public void setPersistentAngerTarget(UUID u) { persistentAngerTarget = u; }

    /** 바닐라 PERSISTENT_ANGER_TIME = TimeUtil.rangeOfSeconds(20, 39) — 초가 아니라 틱 400~780. */
    private static final org.domi.furnace.server.entity.ai.behavior.UniformInt PERSISTENT_ANGER_TIME = org.domi.furnace.server.entity.ai.behavior.UniformInt.of(400, 780);

    @Override public void startPersistentAngerTimer() { setRemainingPersistentAngerTime(PERSISTENT_ANGER_TIME.sample(random)); }

    @Override protected float getSoundVolume() { return 0.4F; }

    @Override
    public String getAmbientSound() {
        if (isAngry()) return "entity.wolf.growl";
        if (random.nextInt(3) == 0) return isTame() && health() < 10.0F ? "entity.wolf.whine" : "entity.wolf.pant";
        return "entity.wolf.ambient";
    }


    @Override protected String getDeathSound() { return "entity.wolf.death"; }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("CollarColor", (byte) getCollarColor().id());
        addPersistentAngerSaveData(tag);
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("CollarColor")) setCollarColor(DyeColor.byId(tag.getByte("CollarColor")));
        readPersistentAngerSaveData(tag);
    }

    /** 무리 크기(Mob.getMaxSpawnClusterSize)는 자연 스폰 때 쓴다. */
    public int maxSpawnClusterSize() { return 8; }
    @Override public int getMaxSpawnClusterSize() { return 8; }

    /** Wolf.WolfPanicGoal: 얼거나 불붙었을 때만 달아난다. */
    final class WolfPanicGoal extends PanicGoal {
        WolfPanicGoal(double speed) { super(Wolf.this, speed); }

        @Override protected boolean shouldPanic() { return isFreezing() || isOnFire(); }
    }

    /** 바닐라 Wolf.WolfAvoidEntityGoal: 길들지 않은 늑대는 힘(1~5)이 난수(0~4) 이상인 라마를 피하고, 피하는 동안 대상을 버린다. */
    final class WolfAvoidEntityGoal extends AvoidEntityGoal {
        WolfAvoidEntityGoal(Wolf wolf, Class<? extends Targetable> cls, float dist, double walk, double sprint) { super(wolf, cls, dist, walk, sprint); }

        @Override
        public boolean canUse() {
            return super.canUse() && toAvoid instanceof Llama llama ? !isTame() && avoidLlama(llama) : false;
        }

        private boolean avoidLlama(Llama llama) { return llama.getStrength() >= random.nextInt(5); }

        @Override
        public void start() {
            setTarget(null);
            super.start();
        }

        @Override
        public void tick() {
            setTarget(null);
            super.tick();
        }
    }

    /** Wolf.playStepSound: wolf.step 크기 0.15(블록 소리를 쓰지 않는다). */
    @Override
    protected void playStepSound(org.domi.furnace.server.block.Pos pos, int state) { playSound("minecraft:entity.wolf.step", 0.15F, 1.0F); }

    /** getStandingEyeHeight(1.20.1). */
    @Override
    protected float getStandingEyeHeight(int pose, EntityDimensions d) { return d.height() * 0.8F; }
}
