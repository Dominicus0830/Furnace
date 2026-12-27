// 바닐라 Camel: 브레인으로 움직이는 말과 동물. 앉았다 일어나는 자세 전환(마지막 자세 바뀐 틱)과 선인장 먹이로 번식한다.
// 두 명까지 탄다(앞·뒤 자리, 동물 승객은 0.2 앞으로). 앉은 자세는 몸 높이 -1.43(눈 0.845). 웅크려 우클릭하면 안장 칸 창.
package org.domi.furnace.server.entity;

import java.util.Optional;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.attribute.AttributeMap;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.RandomSource;
import org.domi.furnace.server.entity.ai.brain.Brain;
import org.domi.furnace.server.entity.ai.brain.MemoryModuleType;
import org.domi.furnace.server.entity.ai.brain.SensorType;
import org.domi.furnace.server.entity.ai.control.BodyRotationControl;
import org.domi.furnace.server.entity.ai.control.MoveControl;
import org.domi.furnace.server.entity.ai.control.Mth;
import org.domi.furnace.server.entity.ai.navigation.GroundPathNavigation;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.animal.camel.Camel")
public class Camel extends AbstractHorse {
    public static final int DATA_DASH = EntityDataIds.Camel_DASH, DATA_LAST_POSE_CHANGE_TICK = EntityDataIds.Camel_LAST_POSE_CHANGE_TICK;
    public static final float BABY_SCALE = 0.45F;
    public static final int DASH_COOLDOWN_TICKS = 55;
    public static final int MAX_HEAD_Y_ROT = 30;
    public static final int STANDING_TO_SITTING_TICKS = 52;
    public static final int SITTING_TO_STANDING_TICKS = 40;
    /** SITTING_DIMENSIONS: scalable(1.7, 2.375 - 1.43).withEyeHeight(0.845). */
    private static final float SITTING_HEIGHT = 2.375F - 1.43F, SITTING_EYE = 0.845F;
    private int dashCooldown;

    public Camel(ChunkLevel level, int id) {
        super(EntityType.CAMEL, level, id);
        setMaxUpStep(1.5F);
        moveControl = new CamelMoveControl(this);
        if (getNavigation() instanceof GroundPathNavigation g) {
            g.setCanFloat(true);
            g.setCanWalkOverFences(true);
        }
        bodyRotationControl = new BodyRotationControl(this) {
            @Override
            public void clientTick() {
                if (!refuseToMove()) super.clientTick();
            }
        };
        brain = makeBrain();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private Brain<Camel> makeBrain() {
        Brain<Camel> b = new Brain<>(java.util.List.of(MemoryModuleType.IS_PANICKING, MemoryModuleType.HURT_BY, MemoryModuleType.HURT_BY_ENTITY, MemoryModuleType.WALK_TARGET,
                MemoryModuleType.LOOK_TARGET, MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE, MemoryModuleType.PATH, MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES,
                MemoryModuleType.TEMPTING_PLAYER, MemoryModuleType.TEMPTATION_COOLDOWN_TICKS, MemoryModuleType.GAZE_COOLDOWN_TICKS, MemoryModuleType.IS_TEMPTED,
                MemoryModuleType.BREED_TARGET, MemoryModuleType.NEAREST_VISIBLE_ADULT),
                (java.util.List) java.util.List.of(SensorType.NEAREST_LIVING_ENTITIES, SensorType.HURT_BY, SensorType.CAMEL_TEMPTATIONS, SensorType.NEAREST_ADULT));
        return CamelAi.makeBrain(b);
    }

    @SuppressWarnings("unchecked")
    public Brain<Camel> camelBrain() { return (Brain<Camel>) brain; }

    @Override
    protected void registerGoals() { }

    @Override
    protected void createAttributes(AttributeMap map) {
        super.createAttributes(map);
        map.add(Attribute.MAX_HEALTH, 32.0).add(Attribute.MOVEMENT_SPEED, 0.09F).add(Attribute.JUMP_STRENGTH, 0.42F);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_DASH, SetEntityData.SERIALIZER_BOOLEAN, false);
        entityData.define(DATA_LAST_POSE_CHANGE_TICK, SetEntityData.SERIALIZER_LONG, 0L);
    }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        tag.putLong("LastPoseTick", (Long) entityData.get(DATA_LAST_POSE_CHANGE_TICK));
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        long t = tag.getLong("LastPoseTick");
        if (t < 0L) setPose(POSE_SITTING);
        resetLastPoseChangeTick(t);
    }

    @Override
    public GroupData finalizeSpawn(RandomSource r, DifficultyInstance difficulty, GroupData data) {
        CamelAi.initMemories(this, r);
        resetLastPoseChangeTickToFullStand(level.gameTime());
        return super.finalizeSpawn(r, difficulty, data);
    }

    private static final EntityDimensions SITTING_DIMENSIONS = EntityDimensions.scalable(EntityType.CAMEL.width(), EntityType.CAMEL.height() - 1.43F);

    /** 앉은 자세면 몸이 1.43 낮다. */
    @Override
    public EntityDimensions getDimensions(int pose) { return pose == POSE_SITTING ? SITTING_DIMENSIONS.scale(getScale()) : super.getDimensions(pose); }

    /** Camel.onSyncedDataUpdated: 질주 칸이 바뀌면(첫 틱 제외) 쿨다운이 0 일 때 55. 서버에서도 불려 dash_ready 소리가 난다. 자세는 Entity 훅이 크기를 다시 잰다. */
    @Override
    protected void onSyncedDataUpdated(int index) {
        if (!firstTick && index == DATA_DASH) dashCooldown = dashCooldown == 0 ? DASH_COOLDOWN_TICKS : dashCooldown;
        super.onSyncedDataUpdated(index);
    }


    @Override public boolean isTamed() { return true; }

    @Override public int getMaxHeadYRot() { return MAX_HEAD_Y_ROT; }

    @Override
    protected void customServerAiStep() {
        camelBrain().tick(level, this);
        CamelAi.updateActivity(this);
        super.customServerAiStep();
    }

    @Override
    public void tick() {
        super.tick();
        if (isDashing() && dashCooldown < 50 && (onGround() || isInWater() || isPassenger())) setDashing(false);
        if (dashCooldown > 0) {
            dashCooldown--;
            if (dashCooldown == 0) level.playSound(null, blockPosition().x() + 0.5, blockPosition().y() + 0.5, blockPosition().z() + 0.5, "entity.camel.dash_ready", "neutral", 1.0F, 1.0F);
        }
        if (refuseToMove()) clampHeadRotationToBody(MAX_HEAD_Y_ROT);
        if (isCamelSitting() && isInWater()) standUpInstantly();
    }

    private void clampHeadRotationToBody(float max) {
        float head = yHeadRot();
        float diff = Mth.wrapDegrees(yBodyRot() - head);
        setYHeadRot(head + diff - Math.clamp(diff, -max, max));
    }

    @Override
    protected void travel(float inX, float inY, float inZ) {
        if (refuseToMove() && onGround()) {
            setDeltaMovement(0.0, vy(), 0.0);
            inX = 0.0F;
            inZ = 0.0F;
        }
        super.travel(inX, inY, inZ);
    }

    /** Camel.updateWalkAnimation: 서 있고 질주 애니메이션 중이 아니면 min(거리×6, 1), 아니면 0 → 0.2. 질주 애니메이션 상태는 클라이언트만 시작하므로 서버에서는 늘 시작 전이다. */
    @Override
    protected void updateWalkAnimation(float distance) {
        float target = getPose() == POSE_STANDING ? Math.min(distance * 6.0F, 1.0F) : 0.0F;
        walkAnimation.update(target, 0.2F);
    }

    public boolean isPanicking() { return getBrain().hasMemoryValue(MemoryModuleType.IS_PANICKING); }

    /** Camel.getControllingPassenger: 안장이 있으면 첫 승객(살아 있는 엔티티 종류), 없으면 null. */
    @Override
    public Rider getControllingPassenger() { return isSaddled() && (firstPassenger() instanceof Player || firstPassenger() instanceof LivingEntity) ? firstPassenger() : null; }

    public boolean refuseToMove() { return isCamelSitting() || isInPoseTransition(); }

    @Override public boolean canMate(Animal other) { return other != this && other instanceof Camel c && canParent() && c.canParent(); }

    @Override
    public AgeableMob getBreedOffspring(ChunkLevel level, AgeableMob partner) { return new Camel(level, level.nextEntityId()); }

    @Override public boolean isFood(ItemStack s) { return MobItems.is(s, "minecraft:cactus"); }

    @Override
    public boolean interact(Player p, int hand, ItemStack held, org.domi.furnace.server.world.Region region) {
        if (p.sneaking() && !isBaby()) {
            openCustomInventoryScreen(p);
            return true;
        }
        if (isFood(held)) return fedFood(p, hand, held);
        if (getPassengerCount() < 2 && !isBaby()) doPlayerRide(p);
        return true;
    }

    private int getPassengerCount() { return passengers().size(); }

    /** Camel.openCustomInventoryScreen: 길들임·승객 조건 없이 바로 안장 칸 창. */
    @Override
    public void openCustomInventoryScreen(Player p) {
        Player.InventoryHost host = p.inventoryHost();
        if (host != null) host.openHorseInventory(this, inventoryContainer());
    }

    /** Camel.canAddPassenger: 승객이 둘 이하면(바닐라 그대로 size() <= 2). */
    @Override
    protected boolean canAddPassenger(Rider r) { return passengers().size() <= 2; }

    /** Camel.positionRider: 앞자리 0.5, 둘이 타면 뒷자리 -0.7, 동물 승객은 +0.2. 높이는 자세 전환 애니메이션을 따르고(사라진 낙타는 0.01) 승객을 내 몸 방향으로 묶는다. */
    @Override
    protected void placeRider(Rider r) {
        var ps = passengers();
        int i = ps.indexOf(r);
        if (i < 0) return;
        boolean first = i == 0;
        float z = 0.5F;
        float y = (float) (isRemoved() ? 0.01F : bodyAnchorAnimationYOffset(first, 0.0F) + r.getMyRidingOffset());
        if (ps.size() > 1) {
            if (!first) z = -0.7F;
            if (r instanceof Animal) z += 0.2F;
        }
        Vec3 v = new Vec3(0.0, 0.0, z).yRot(-yBodyRot * (float) (Math.PI / 180.0));
        r.setRidingPos(x() + v.x(), y() + y, z() + v.z());
        clampRotation(r);
    }

    /** Camel.clampRotation: 승객의 몸을 내 몸 방향으로 두고 시선을 앉았을 때·서 있을 때 묶는다. */
    private void clampRotation(Rider r) {
        if (r instanceof LivingEntity le) le.setYBodyRot(yRot());
        float f = r.riderYRot();
        float f1 = org.domi.furnace.server.entity.ai.control.Mth.wrapDegrees(f - yRot());
        float f2 = Math.clamp(f1, -160.0F, 160.0F);
        float f3 = f + f2 - f1;
        if (r instanceof Entity e) {
            e.yRotO += f2 - f1;
            e.setYRot(f3);
            if (e instanceof LivingEntity le) le.setYHeadRot(f3);
        } else if (r instanceof Player p) {
            p.setRotRaw(f3, p.pitch());
        }
    }

    @Override
    public double getPassengersRidingOffset() { return getDimensions(isCamelSitting() ? POSE_SITTING : POSE_STANDING).height() - (isBaby() ? 0.35F : 0.6F); }

    /** Camel.getBodyAnchorAnimationYOffset(first, partialTick). */
    private double bodyAnchorAnimationYOffset(boolean first, float partialTick) {
        double y = getPassengersRidingOffset();
        float scale = getScale();
        float sittingOffset = scale * 1.43F;
        float lowered = sittingOffset - scale * 0.2F;
        float remain = sittingOffset - lowered;
        boolean transition = isInPoseTransition();
        boolean sitting = isCamelSitting();
        if (transition) {
            int total = sitting ? SITTING_TO_STANDING_TICKS : STANDING_TO_SITTING_TICKS;
            int mid;
            float f;
            if (sitting) {
                mid = 28;
                f = first ? 0.5F : 0.1F;
            } else {
                mid = first ? 24 : 32;
                f = first ? 0.6F : 0.35F;
            }
            float t = Math.clamp((float) getPoseTime() + partialTick, 0.0F, (float) total);
            boolean firstHalf = t < mid;
            float a = firstHalf ? t / mid : (t - mid) / (total - mid);
            float b = sittingOffset - f * lowered;
            y += sitting ? lerp(a, firstHalf ? sittingOffset : b, firstHalf ? b : remain)
                    : lerp(a, firstHalf ? remain - sittingOffset : remain - b, firstHalf ? remain - b : 0.0F);
        }
        if (sitting && !transition) y += remain;
        return y;
    }

    private static float lerp(float t, float a, float b) { return a + t * (b - a); }

    /** Camel.tickRidden: 앉았거나 자세가 바뀌는 중이면 몸을 돌리지 않고, 앞으로 가려 하면 앉아 있다가 일어난다. */
    @Override
    protected void tickRidden(Player p) {
        if (refuseToMove()) yRotO = yBodyRot = yHeadRot = yRot();   // getRiddenRotation = 내 회전 그대로
        else super.tickRidden(p);
        if (p.inputZza() > 0.0F && isCamelSitting() && !isInPoseTransition()) standUp();
    }

    @Override
    protected boolean handleEating(Player p, ItemStack s) {
        if (!isFood(s)) return false;
        boolean canHeal = health() < maxHealth();
        if (canHeal) heal(2.0F, org.domi.furnace.api.event.entity.EntityRegainHealthEvent.RegainReason.EATING);
        boolean canAge = isTamed() && getAge() == 0 && canFallInLove();
        if (canAge) setInLove(p, s);
        boolean baby = isBaby();
        if (baby) {
            for (int i = 0; i < 3; i++) random.nextDouble();   // addParticle(HAPPY_VILLAGER) 인자
            ageUp(10);
        }
        if (!canHeal && !canAge && !baby) return false;
        if (!isSilent()) {
            String eat = getEatingSound();
            if (eat != null) level.playSound(null, x(), y(), z(), eat, soundSource(), 1.0F, 1.0F + (random.nextFloat() - random.nextFloat()) * 0.2F);
        }
        return true;
    }

    // ------------------------------------------------------------------ 질주(PlayerRideableJumping)

    /** Camel.canJump: 움직임을 거부하지 않고(앉음·자세 변경 중 아님) 안장이 있다. 질주 쿨다운은 조종하는 클라이언트가 가진다. */
    @Override public boolean canJump() { return !refuseToMove() && super.canJump(); }

    /**
     * Camel.handleStartJump(int): 질주 시작 — 소리, 질주 표시.
     * 질주 힘(executeRidersJump)은 조종하는 클라이언트가 계산하고 서버는 탈것 이동 패킷으로 받는다.
     */
    @Override
    public void handleStartJump(int power) {
        playSound("entity.camel.dash", 1.0F, 1.0F);
        setDashing(true);
    }

    @Override public void handleStopJump() {}

    /** Camel.getJumpCooldown: 남은 질주 쿨다운. */
    public int getJumpCooldown() { return dashCooldown; }

    // ------------------------------------------------------------------ 자세 전환(앉기/서기)

    public boolean isDashing() { return (Boolean) entityData.get(DATA_DASH); }

    public void setDashing(boolean v) { entityData.set(DATA_DASH, v); }

    /** 마지막 자세가 바뀐 틱이 음수면 앉은 상태(양수면 선 상태). */
    public boolean isCamelSitting() { return (Long) entityData.get(DATA_LAST_POSE_CHANGE_TICK) < 0L; }

    public boolean isInPoseTransition() { return getPoseTime() < (isCamelSitting() ? SITTING_TO_STANDING_TICKS : STANDING_TO_SITTING_TICKS); }

    public boolean isVisuallySittingDown() { return isCamelSitting() && getPoseTime() < SITTING_TO_STANDING_TICKS && getPoseTime() >= 0L; }

    public void sitDown() { sitDown(level.gameTime()); }

    public void standUp() { standUp(level.gameTime()); }

    public void standUpInstantly() { standUpInstantly(level.gameTime()); }

    /** 게임 시간을 받는 판: 월드 밖 낙타(플러그인 NPC)를 샌드박스에서 재생할 때 호출한 월드의 시간을 쓴다(바닐라는 엔티티의 level 시간). */
    public void sitDown(long gameTime) {
        // Paper: 서 있을 때만 EntityToggleSitEvent(취소면 그대로)
        if (!isCamelSitting() && (level == null || level.gameEvents().entityToggleSit(this, true))) {
            playSound("entity.camel.sit", 1.0F, 1.0F);
            setPose(POSE_SITTING);
            resetLastPoseChangeTick(-gameTime);
        }
    }

    public void standUp(long gameTime) {
        if (isCamelSitting() && (level == null || level.gameEvents().entityToggleSit(this, false))) {
            playSound("entity.camel.stand", 1.0F, 1.0F);
            setPose(POSE_STANDING);
            resetLastPoseChangeTick(gameTime);
        }
    }

    public void standUpInstantly(long gameTime) {
        setPose(POSE_STANDING);
        resetLastPoseChangeTickToFullStand(gameTime);
    }

    private void resetLastPoseChangeTick(long t) { entityData.set(DATA_LAST_POSE_CHANGE_TICK, t); }

    private void resetLastPoseChangeTickToFullStand(long gameTime) { resetLastPoseChangeTick(Math.max(0L, gameTime - STANDING_TO_SITTING_TICKS - 1L)); }

    public long getPoseTime() { return level.gameTime() - Math.abs((Long) entityData.get(DATA_LAST_POSE_CHANGE_TICK)); }

    /** Paper Camel.actuallyHurt: 피해가 들어간 뒤(체력을 깎았으면) 바로 일어선다. */
    @Override
    protected boolean actuallyHurt(Damage source, float amount) {
        if (!super.actuallyHurt(source, amount)) return false;
        standUpInstantly();
        return true;
    }

    // ------------------------------------------------------------------ 소리

    @Override public String getAmbientSound() { return "entity.camel.ambient"; }

    @Override protected String getDeathSound() { return "entity.camel.death"; }

    @Override protected String getHurtSound(Damage source) { return "entity.camel.hurt"; }

    @Override protected String getEatingSound() { return "entity.camel.eat"; }

    /** 6칸 넘게 당기면 앉아 있다가 일어난다(AbstractHorse 의 먹기 해제는 부르지 않는다). */
    @Override
    protected void onLeashDistance(float dist) {
        if (dist > 6.0F && isCamelSitting() && !isInPoseTransition()) standUp();
    }

    /** RiderShieldingMount: 탑승자를 근접 공격에서 이만큼 위로 떼어 놓는다. */
    public double getRiderShieldingHeight() { return 0.5; }

    private static class CamelMoveControl extends MoveControl {
        private final Camel camel;

        CamelMoveControl(Camel camel) {
            super(camel);
            this.camel = camel;
        }

        @Override
        public void tick() {
            if (operation == Operation.MOVE_TO && !camel.isLeashed() && camel.isCamelSitting() && !camel.isInPoseTransition()) camel.standUp();
            super.tick();
        }
    }

    /** Camel.playStepSound: 소리 종류가 SAND 인 블록 위면 step_sand, 아니면 step. 크기 1. */
    @Override
    protected void playStepSound(org.domi.furnace.server.block.Pos pos, int state) {
        playSound(org.domi.furnace.server.block.BlockSounds.get().of(state).stepSound().equals("minecraft:block.sand.step") ? "minecraft:entity.camel.step_sand" : "minecraft:entity.camel.step", 1.0F, 1.0F);
    }

    /** getStandingEyeHeight(1.20.1). */
    @Override
    protected float getStandingEyeHeight(int pose, EntityDimensions d) { return d.height() - 0.1F; }

    @Override protected boolean canPerformRearing() { return false; }
}
