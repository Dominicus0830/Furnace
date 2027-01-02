// 바닐라 1.21.8 HappyGhast: 마구(BODY 칸)를 채우면 네 명까지 타고 모는 온순한 가스트. 어른은 목표(goal), 아기는 브레인으로 움직인다.
package org.domi.furnace.server.entity;

import java.util.List;

import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.attribute.AttributeMap;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.ai.brain.Brain;
import org.domi.furnace.server.entity.ai.brain.MemoryModuleType;
import org.domi.furnace.server.entity.ai.brain.SensorType;
import org.domi.furnace.server.entity.ai.control.BodyRotationControl;
import org.domi.furnace.server.entity.ai.control.FlyingMoveControl;
import org.domi.furnace.server.entity.ai.control.LookControl;
import org.domi.furnace.server.entity.ai.control.Mth;
import org.domi.furnace.server.entity.ai.goal.FloatGoal;
import org.domi.furnace.server.entity.ai.goal.TemptGoal;
import org.domi.furnace.server.entity.ai.navigation.FlyingPathNavigation;
import org.domi.furnace.server.entity.ai.navigation.PathNavigation;
import org.domi.furnace.server.entity.ai.navigation.WaterBoundPathNavigation;
import org.domi.furnace.server.item.ItemTags;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;
import org.domi.furnace.server.world.BiomeWeather;
import org.domi.furnace.server.world.GameMode;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.animal.HappyGhast")
public class HappyGhast extends Animal implements HardCollider {
    public static final int DATA_IS_LEASH_HOLDER = EntityDataIds.HappyGhast_IS_LEASH_HOLDER, DATA_STAYS_STILL = EntityDataIds.HappyGhast_STAYS_STILL;
    private static final float BABY_SCALE = 0.2375F;
    private static final int STILL_TIMEOUT_ON_LOAD_GRACE_PERIOD = 60, MAX_STILL_TIMEOUT = 10;
    /** 오버월드 계열 차원의 구름 높이(dimension_type cloud_height). */
    private static final int CLOUD_HEIGHT = 192;

    private int leashHolderTime;
    private int serverStillTimeout;

    public HappyGhast(ChunkLevel level, int id) {
        super(EntityType.HAPPY_GHAST, level, id);
        this.moveControl = new Ghast.GhastMoveControl(this, true, this::isOnStillTimeout);
        this.lookControl = new HappyGhastLookControl(this);
        this.bodyRotationControl = new BodyRotationControl(this) {
            @Override
            public void clientTick() {
                if (isVehicle()) yHeadRot = yBodyRot = yRot();
                super.clientTick();
            }
        };
        brain = makeBrain();
    }

    private static boolean isFoodItem(ItemStack s) { return ItemTags.is(s, "minecraft:happy_ghast_food"); }

    @Override
    protected void createAttributes(AttributeMap map) {
        super.createAttributes(map);
        map.add(Attribute.MAX_HEALTH, 20.0).add(Attribute.TEMPT_RANGE, 16.0).add(Attribute.FLYING_SPEED, 0.05).add(Attribute.MOVEMENT_SPEED, 0.05)
                .add(Attribute.FOLLOW_RANGE, 16.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(3, new FloatGoal(this) {
            @Override public boolean canUse() { return !isOnStillTimeout() && super.canUse(); }
        });
        goalSelector.addGoal(4, new TemptGoal.ForNonPathfinders(this, 1.0,
                s -> !isWearingBodyArmor() && !isBaby() ? ItemTags.is(s, "minecraft:happy_ghast_tempt_items") : isFoodItem(s), false, 7.0));
        goalSelector.addGoal(5, new Ghast.RandomFloatAroundGoal(this, 16));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private Brain<HappyGhast> makeBrain() {
        Brain<HappyGhast> b = new Brain<>(List.of(MemoryModuleType.WALK_TARGET, MemoryModuleType.LOOK_TARGET, MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE, MemoryModuleType.PATH,
                MemoryModuleType.NEAREST_LIVING_ENTITIES, MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES, MemoryModuleType.TEMPTING_PLAYER,
                MemoryModuleType.TEMPTATION_COOLDOWN_TICKS, MemoryModuleType.IS_TEMPTED, MemoryModuleType.BREED_TARGET, MemoryModuleType.IS_PANICKING,
                MemoryModuleType.HURT_BY, MemoryModuleType.HURT_BY_ENTITY, MemoryModuleType.NEAREST_VISIBLE_ADULT, MemoryModuleType.NEAREST_PLAYERS,
                MemoryModuleType.NEAREST_VISIBLE_PLAYER, MemoryModuleType.NEAREST_VISIBLE_ATTACKABLE_PLAYER),
                (java.util.List) List.of(SensorType.NEAREST_LIVING_ENTITIES, SensorType.HURT_BY, SensorType.HAPPY_GHAST_TEMPTATIONS, SensorType.NEAREST_ADULT_ANY_TYPE,
                        SensorType.NEAREST_PLAYERS));
        return HappyGhastAi.makeBrain(b);
    }

    @SuppressWarnings("unchecked")
    public Brain<HappyGhast> happyGhastBrain() { return (Brain<HappyGhast>) brain; }

    private void adultGhastSetup() {
        moveControl = new Ghast.GhastMoveControl(this, true, this::isOnStillTimeout);
        lookControl = new HappyGhastLookControl(this);
        switchNavigation(createNavigation(level()));
        goalSelector.removeAllGoals(g -> true);
        registerGoals();
        happyGhastBrain().stopAll(level(), this);
        happyGhastBrain().clearMemories();
    }

    private void babyGhastSetup() {
        moveControl = new FlyingMoveControl(this, 180, true);
        lookControl = new LookControl(this);
        switchNavigation(createBabyNavigation(level()));
        setServerStillTimeout(0);
        goalSelector.removeAllGoals(g -> true);
    }

    private PathNavigation createBabyNavigation(ChunkLevel level) {
        FlyingPathNavigation nav = new FlyingPathNavigation(this, level) {
            @Override protected boolean canMoveDirectly(double[] a, double[] b) { return WaterBoundPathNavigation.isClearForMovementBetween(mob, a, b, false); }
        };
        nav.setCanOpenDoors(false);
        nav.setCanFloat(true);
        nav.setRequiredPathLength(48.0F);
        return nav;
    }

    @Override
    protected void ageBoundaryReached() {
        if (isBaby()) babyGhastSetup();
        else adultGhastSetup();
        super.ageBoundaryReached();
    }

    @Override protected float babyScale() { return BABY_SCALE; }

    @Override public boolean isFlyingVehicle() { return !isBaby(); }

    /** sanitizeScale: 크기 속성은 1 을 넘지 않는다. */
    @Override protected float dimensionScale() { return Math.min((float) attributeValue(Attribute.SCALE), 1.0F) * getAgeScale(); }

    @Override
    protected void checkFallDamage(double dy, boolean ground, int state, Pos pos) {}

    @Override public boolean onClimbable() { return false; }

    @Override
    protected void travel(float inX, float inY, float inZ) {
        float f = (float) attributeValue(Attribute.FLYING_SPEED) * 5.0F / 3.0F;
        Ghast.travelFlying(this, f, f, f, inX, inY, inZ);
    }

    @Override
    public float getWalkTargetValue(Pos pos, ChunkLevel level) {
        if (!level.isEmptyBlock(pos)) return 0.0F;
        return level.isEmptyBlock(pos.below()) && !level.isEmptyBlock(pos.below().below()) ? 10.0F : 5.0F;
    }

    @Override public boolean canBreatheUnderwater() { return isBaby() || super.canBreatheUnderwater(); }

    @Override protected boolean shouldStayCloseToLeashHolder() { return false; }

    @Override
    protected void playStepSound(Pos pos, int state) {}

    @Override public float getVoicePitch() { return 1.0F; }

    @Override public String soundSource() { return "neutral"; }

    @Override
    public int getAmbientSoundInterval() {
        int i = super.getAmbientSoundInterval();
        return isVehicle() ? i * 6 : i;
    }

    @Override public String getAmbientSound() { return isBaby() ? "entity.ghastling.ambient" : "entity.happy_ghast.ambient"; }

    @Override protected String getHurtSound(Damage source) { return isBaby() ? "entity.ghastling.hurt" : "entity.happy_ghast.hurt"; }

    @Override protected String getDeathSound() { return isBaby() ? "entity.ghastling.death" : "entity.happy_ghast.death"; }

    @Override public int getMaxSpawnClusterSize() { return 1; }

    @Override
    public AgeableMob getBreedOffspring(ChunkLevel level, AgeableMob partner) { return new HappyGhast(level, level.nextEntityId()); }

    @Override public boolean canFallInLove() { return false; }

    @Override public boolean isFood(ItemStack s) { return isFoodItem(s); }

    @Override
    public boolean canUseSlot(EquipmentSlot slot) { return slot != EquipmentSlot.BODY ? super.canUseSlot(slot) : isAlive() && !isBaby(); }

    @Override
    protected boolean canDispenserEquipIntoSlot(EquipmentSlot slot) { return slot == EquipmentSlot.BODY; }

    public boolean isWearingBodyArmor() { return !getItemBySlot(EquipmentSlot.BODY).isEmpty(); }

    /** HappyGhast.mobInteract: 마구 채우기 → 마구가 있고 웅크리지 않았으면 타기 → 먹이. */
    @Override
    public boolean interact(Player p, int hand, ItemStack held, org.domi.furnace.server.world.Region region) {
        if (isBaby()) return super.interact(p, hand, held, region);
        if (!held.isEmpty() && isEquippableInSlot(held, EquipmentSlot.BODY) && equipOnInteract(p, hand, held)) return true;
        if (isWearingBodyArmor() && !p.sneaking()) {
            p.startRiding(this, false);
            return true;
        }
        return super.interact(p, hand, held, region);
    }

    @Override
    protected void passengerAdded(Rider r) {
        if (passengers().size() == 1) level().playSound(null, x(), y(), z(), "minecraft:entity.happy_ghast.harness_goggles_down", "neutral", 1.0F, 1.0F);
        if (!scanPlayerAboveGhast()) setServerStillTimeout(0);
        else if (serverStillTimeout > MAX_STILL_TIMEOUT) setServerStillTimeout(MAX_STILL_TIMEOUT);
    }

    @Override
    protected void passengerRemoved(Rider r) {
        setServerStillTimeout(MAX_STILL_TIMEOUT);
        if (!isVehicle()) {
            clearRestriction();
            level().playSound(null, x(), y(), z(), "minecraft:entity.happy_ghast.harness_goggles_up", "neutral", 1.0F, 1.0F);
        }
    }

    @Override protected boolean canAddPassenger(Rider r) { return passengers().size() < 4; }

    @Override
    public Rider getControllingPassenger() {
        return isWearingBodyArmor() && !isOnStillTimeout() && firstPassenger() instanceof Player p ? p : super.getControllingPassenger();
    }

    /** tickRidden: 탄 사람 쪽으로 몸을 8% 씩 돌린다(이동은 클라이언트가 한다). */
    @Override
    protected void tickRidden(Player p) {
        super.tickRidden(p);
        float yaw = yRot();
        yaw += Mth.wrapDegrees(p.yaw() - yaw) * 0.08F;
        setYRot(yaw);
        setXRot(p.pitch() * 0.5F);
        yRotO = yBodyRot = yHeadRot = yaw;
    }

    @Override
    protected void customServerAiStep() {
        if (isBaby()) {
            happyGhastBrain().tick(level(), this);
            HappyGhastAi.updateActivity(this);
        }
        checkRestriction();
        super.customServerAiStep();
    }

    @Override
    public void tick() {
        super.tick();
        if (leashHolderTime > 0) leashHolderTime--;
        entityData.set(DATA_IS_LEASH_HOLDER, leashHolderTime > 0);
        if (serverStillTimeout > 0) {
            if (tickCount > STILL_TIMEOUT_ON_LOAD_GRACE_PERIOD) serverStillTimeout--;
            setServerStillTimeout(serverStillTimeout);
        }
        if (scanPlayerAboveGhast()) setServerStillTimeout(MAX_STILL_TIMEOUT);
    }

    @Override
    protected void aiStep() {
        requiresPrecisePosition = isOnStillTimeout();
        super.aiStep();
        continuousHeal();
    }

    private void checkRestriction() {
        if (isLeashed() || isVehicle()) return;
        int radius = !isBaby() && getItemBySlot(EquipmentSlot.BODY).isEmpty() ? 64 : 32;
        if (hasRestriction() && radius == (int) getRestrictRadius()) {
            Pos c = getRestrictCenter(), here = blockPosition();
            double dx = c.x() - here.x(), dy = c.y() - here.y(), dz = c.z() - here.z(), r = radius + 16;
            if (dx * dx + dy * dy + dz * dz < r * r) return;
        }
        restrictTo(blockPosition(), radius);
    }

    /** 비·눈·구름 속에서는 20틱, 아니면 600틱마다 1 회복. */
    private void continuousHeal() {
        if (!isAlive() || maxHealth() == health()) return;
        ChunkLevel level = level();
        boolean fast = level.dimensionType().natural() && (inClouds() || !BiomeWeather.NONE.equals(level.precipitationAt(blockPosition())));
        if (tickCount % (fast ? 20 : 600) == 0) heal(1.0F, org.domi.furnace.api.event.entity.EntityRegainHealthEvent.RegainReason.REGEN);
    }

    private boolean inClouds() { return y() + bbHeight() >= CLOUD_HEIGHT && y() <= CLOUD_HEIGHT + 4; }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_IS_LEASH_HOLDER, SetEntityData.SERIALIZER_BOOLEAN, false);
        entityData.define(DATA_STAYS_STILL, SetEntityData.SERIALIZER_BOOLEAN, false);
    }

    public boolean isLeashHolder() { return (Boolean) entityData.get(DATA_IS_LEASH_HOLDER); }

    public boolean staysStill() { return (Boolean) entityData.get(DATA_STAYS_STILL); }

    public boolean isOnStillTimeout() { return staysStill() || serverStillTimeout > 0; }

    private void setServerStillTimeout(int ticks) {
        if (serverStillTimeout <= 0 && ticks > 0) {   // 멈추기 시작: 정확한 자리를 바로 보낸다
            requiresPrecisePosition = true;
            hasImpulse = true;
        }
        serverStillTimeout = ticks;
        entityData.set(DATA_STAYS_STILL, serverStillTimeout > 0);
    }

    /** 몸 위 공간에 (관전자가 아니고 행복한 가스트를 타지 않은) 플레이어가 있는가 — 있으면 멈춰 선다. */
    private boolean scanPlayerAboveGhast() {
        AABB bb = boundingBox();
        AABB above = new AABB(bb.minX() - 1.0, bb.maxY() - 1.0E-5F, bb.minZ() - 1.0, bb.maxX() + 1.0, bb.maxY() + bb.getYsize() / 2.0, bb.maxZ() + 1.0);
        boolean[] found = new boolean[1];
        level().forEachPlayer(p -> {
            if (found[0] || p.isDisconnected() || p.gameMode() == GameMode.SPECTATOR) return;
            Rider root = p.rootVehicle();
            if (!(root instanceof HappyGhast) && above.contains(root.x(), root.y(), root.z())) found[0] = true;
        });
        return found[0];
    }

    @Override public boolean canBeCollidedWith() { return !isBaby() && isAlive() && isOnStillTimeout(); }

    /** canBeCollidedWith(entity): 사람이 탄 행복한 가스트는 다른 행복한 가스트에게도 단단하다. */
    @Override
    public boolean canCollideWith(Entity e) {
        if (e instanceof HappyGhast g && !g.isBaby() && g.isAlive() && g.isVehicle()) return !isPassengerOfSameVehicle(e);
        return super.canCollideWith(e);
    }

    @Override public boolean collidesOnlyWithHardColliders() { return false; }

    @Override public boolean supportQuadLeashAsHolder() { return true; }

    @Override public double leashElasticDistance() { return 10.0; }

    @Override public double leashSnapDistance() { return 16.0; }

    @Override
    public void onElasticLeashPull() {
        super.onElasticLeashPull();
        getMoveControl().setWait();
    }

    @Override
    public void notifyLeashHolder(Leashable leashed) {
        if (leashed.supportQuadLeash()) leashHolderTime = 5;
    }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("still_timeout", serverStillTimeout);
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        setServerStillTimeout(tag.contains("still_timeout") ? tag.getInt("still_timeout") : 0);
    }

    /** 가만히 서면 90도 단위로 몸을 맞추고, 아니면 볼 곳이나 움직이는 쪽을 본다. */
    private static final class HappyGhastLookControl extends LookControl {
        private final HappyGhast ghast;

        HappyGhastLookControl(HappyGhast ghast) {
            super(ghast);
            this.ghast = ghast;
        }

        @Override
        public void tick() {
            if (ghast.isOnStillTimeout()) {
                float f = ghast.yRot() % 90.0F;
                if (f >= 45.0F) f -= 90.0F;
                if (f < -45.0F) f += 90.0F;
                ghast.setYRot(ghast.yRot() - f);
                ghast.yHeadRotField(ghast.yRot());
            } else if (lookAtCooldown > 0) {
                lookAtCooldown--;
                double dx = wantedX - ghast.x(), dz = wantedZ - ghast.z();
                ghast.setYRot(-((float) Mth.atan2(dx, dz)) * (180.0F / (float) Math.PI));
                ghast.setYBodyRot(ghast.yRot());
                ghast.yHeadRotField(ghast.yRot());
            } else {
                Ghast.faceMovementDirection(ghast);
            }
        }
    }
}
