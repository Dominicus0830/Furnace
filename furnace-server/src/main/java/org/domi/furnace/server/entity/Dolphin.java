// 바닐라 Dolphin: 물속을 부드럽게 헤엄치고, 물 위로 뛰어오르며, 숨이 모자라면 수면으로 올라온다. 마르면(moistness) 피해를 입는다.
// 보물 찾기는 레벨의 ExplorerMaps.Backend(구조물 탐색)가 있을 때만 작동한다(없으면 못 찾은 것으로 처리).
package org.domi.furnace.server.entity;

import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.attribute.AttributeMap;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Fluids;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.ai.Goal;
import org.domi.furnace.server.entity.ai.control.Mth;
import org.domi.furnace.server.entity.ai.control.SmoothSwimmingLookControl;
import org.domi.furnace.server.entity.ai.control.SmoothSwimmingMoveControl;
import org.domi.furnace.server.entity.ai.goal.*;
import org.domi.furnace.server.entity.ai.navigation.PathNavigation;
import org.domi.furnace.server.entity.ai.navigation.WaterBoundPathNavigation;
import org.domi.furnace.server.item.ItemTags;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.animal.Dolphin")
public class Dolphin extends AgeableWaterCreature {
    /** canBeLeashed(디컴파일 y): 돌고래(cfm)는 맬 수 있다. */
    @Override
    public boolean canBeLeashed() { return true; }


    @Override
    protected float babyScale() { return 0.65F; }

    @Override
    public boolean canAttackType(Targetable t) { return !isBaby() && super.canAttackType(t); }

    @Override
    public AgeableMob getBreedOffspring(ChunkLevel level, AgeableMob partner) { return new Dolphin(level, level.nextEntityId()); }

    public static final int DATA_TREASURE_POS = EntityDataIds.Dolphin_TREASURE_POS, DATA_GOT_FISH = EntityDataIds.Dolphin_GOT_FISH, DATA_MOISTNESS = EntityDataIds.Dolphin_MOISTNESS_LEVEL;
    public static final int TOTAL_AIR_SUPPLY = 4800;
    private static final int TOTAL_MOISTNESS_LEVEL = 2400;

    public Dolphin(ChunkLevel level, int id) {
        super(EntityType.DOLPHIN, level, id);
        this.moveControl = new SmoothSwimmingMoveControl(this, 85, 10, 0.02F, 0.1F, true);
        this.lookControl = new SmoothSwimmingLookControl(this, 10);
        setCanPickUpLoot(true);
    }

    @Override
    public AgeableMob.GroupData finalizeSpawn(org.domi.furnace.server.block.RandomSource r, DifficultyInstance difficulty, AgeableMob.GroupData data) {
        setAirSupply(getMaxAirSupply());
        setXRot(0.0F);
        return super.finalizeSpawn(r, difficulty, data != null ? data : new AgeableMob.GroupData(0.1F));
    }

    @Override
    protected void handleAirSupply(int previousAir) { }

    /** 발사기는 주 손에만, 줍기가 켜져 있을 때만. */
    @Override
    protected boolean canDispenserEquipIntoSlot(EquipmentSlot slot) { return slot == EquipmentSlot.MAINHAND && canPickUpLoot(); }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_TREASURE_POS, SetEntityData.SERIALIZER_BLOCK_POS, new int[] {0, 0, 0});
        entityData.define(DATA_GOT_FISH, SetEntityData.SERIALIZER_BOOLEAN, false);
        entityData.define(DATA_MOISTNESS, SetEntityData.SERIALIZER_INT, TOTAL_MOISTNESS_LEVEL);
    }

    public void setTreasurePos(Pos p) { entityData.set(DATA_TREASURE_POS, new int[] {p.x(), p.y(), p.z()}); }

    public Pos getTreasurePos() {
        int[] p = (int[]) entityData.get(DATA_TREASURE_POS);
        return new Pos(p[0], p[1], p[2]);
    }

    public boolean gotFish() { return (Boolean) entityData.get(DATA_GOT_FISH); }

    public void setGotFish(boolean v) { entityData.set(DATA_GOT_FISH, v); }

    public int getMoistnessLevel() { return (Integer) entityData.get(DATA_MOISTNESS); }

    public void setMoisntessLevel(int v) { entityData.set(DATA_MOISTNESS, v); }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        Pos p = getTreasurePos();
        tag.putInt("TreasurePosX", p.x());
        tag.putInt("TreasurePosY", p.y());
        tag.putInt("TreasurePosZ", p.z());
        tag.putBoolean("GotFish", gotFish());
        tag.putInt("Moistness", getMoistnessLevel());
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        int x = tag.getIntOr0("TreasurePosX"), y = tag.getIntOr0("TreasurePosY"), z = tag.getIntOr0("TreasurePosZ");
        setTreasurePos(new Pos(x, y, z));
        super.readAdditionalSaveData(tag);
        setGotFish(tag.getBoolean("GotFish"));
        setMoisntessLevel(tag.getIntOr0("Moistness"));
    }

    @Override
    protected void createAttributes(AttributeMap map) {
        super.createAttributes(map);
        map.add(Attribute.MAX_HEALTH, 10.0).add(Attribute.MOVEMENT_SPEED, 1.2F).add(Attribute.ATTACK_DAMAGE, 3.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new BreathAirGoal(this));
        goalSelector.addGoal(0, new TryFindWaterGoal(this));
        goalSelector.addGoal(1, new DolphinSwimToTreasureGoal(this));
        goalSelector.addGoal(2, new DolphinSwimWithPlayerGoal(this, 4.0));
        goalSelector.addGoal(4, new RandomSwimmingGoal(this, 1.0, 10));
        goalSelector.addGoal(4, new RandomLookAroundGoal(this));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, 6.0F));
        goalSelector.addGoal(5, new DolphinJumpGoal(this, 10));
        goalSelector.addGoal(6, new MeleeAttackGoal(this, 1.2, true));
        goalSelector.addGoal(8, new PlayWithItemsGoal());
        goalSelector.addGoal(8, new FollowBoatGoal(this));
        goalSelector.addGoal(9, new AvoidEntityGoal(this, Guardian.class, 8.0F, 1.0, 1.0));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, Guardian.class).setAlertOthers());
    }

    /** Dolphin.canHoldItem: 주 손이 비어 있고 주 손에 들 물건일 때만. */
    @Override
    public boolean canHoldItem(ItemStack stack) {
        EquipmentSlot slot = equipmentSlotFor(stack);
        return getItemBySlot(slot).isEmpty() && slot == EquipmentSlot.MAINHAND && super.canHoldItem(stack);
    }

    /** Dolphin.pickUpItem: 주 손이 비었으면 통째로 들고(죽으면 확실히 떨굼) 아이템 엔티티를 지운다. */
    @Override
    protected void pickUpItem(ItemEntity ie) {
        if (getItemBySlot(EquipmentSlot.MAINHAND).isEmpty()) {
            ItemStack stack = ie.getItem();
            if (canHoldItem(stack)) {
                if (!level.gameEvents().mobPickup(this, ie, 0, false)) return;
                stack = ie.getItem();   // 처리기가 바꿨을 수 있다
                onItemPickup(ie);
                setItemSlot(EquipmentSlot.MAINHAND, stack);
                setDropChance(EquipmentSlot.MAINHAND, 2.0F);
                ie.broadcastTake(this, stack.count());
                ie.discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.PICKUP);
            }
        }
    }

    @Override
    protected PathNavigation createNavigation(ChunkLevel level) { return new WaterBoundPathNavigation(this, level); }

    @Override
    public boolean doHurtTarget(Targetable t) {
        boolean hit = t.hurtByMob(new Damage("mob_attack", false, false, false), (int) attributeValue(Attribute.ATTACK_DAMAGE), this);
        if (hit) {
            playSound("entity.dolphin.attack", 1.0F, 1.0F);
            setLastHurtMob(t);
        }
        return hit;
    }

    @Override
    public int getMaxAirSupply() { return TOTAL_AIR_SUPPLY; }

    @Override
    protected int increaseAirSupply(int air) { return getMaxAirSupply(); }

    @Override
    public int getMaxHeadXRot() { return 1; }

    @Override
    public int getMaxHeadYRot() { return 1; }

    @Override
    public void tick() {
        super.tick();
        if (isNoAi()) {
            setAirSupply(getMaxAirSupply());
        } else if (isInWaterRainOrBubble()) {
            setMoisntessLevel(TOTAL_MOISTNESS_LEVEL);
        } else {
            setMoisntessLevel(getMoistnessLevel() - 1);
            if (getMoistnessLevel() <= 0) hurt(new Damage("dry_out", false, false, false), 1.0F);
            if (onGround()) {
                setDeltaMovement(vx() + (random.nextFloat() * 2.0F - 1.0F) * 0.2F, vy() + 0.5, vz() + (random.nextFloat() * 2.0F - 1.0F) * 0.2F);
                setYRot(random.nextFloat() * 360.0F);
                setOnGround(false);
                hasImpulse = true;
            }
        }
    }

    @Override
    public boolean interact(Player p, int hand, ItemStack held, org.domi.furnace.server.world.Region region) {
        if (!held.isEmpty() && ItemTags.is(held, "minecraft:fishes")) {
            playSound("entity.dolphin.eat", 1.0F, 1.0F);
            if (isBaby()) {
                int age = getAge();
                usePlayerItem(p, hand, held);
                ageUp((int) (-age / 20 * 0.1F), true);
            } else {
                setGotFish(true);
                usePlayerItem(p, hand, held);
            }
            return true;
        }
        return super.interact(p, hand, held, region);
    }

    @Override
    protected void travel(float inX, float inY, float inZ) {
        if (isControlledByLocalInstance() && isInWater()) {
            moveRelative(getSpeed(), inX, inY, inZ);
            move(MOVER_SELF, vx(), vy(), vz());
            setDeltaMovement(vx() * 0.9, vy() * 0.9, vz() * 0.9);
            if (getTarget() == null) setDeltaMovement(vx(), vy() - 0.005, vz());
        } else {
            super.travel(inX, inY, inZ);
        }
    }

    /** gl(): 길찾기 목표 칸 중심이 돌고래 위치에서 12 미만인가. */
    boolean closeToNextPos() {
        Pos t = getNavigation().getTargetPos();
        if (t == null) return false;
        double dx = t.x() + 0.5 - x(), dy = t.y() + 0.5 - y(), dz = t.z() + 0.5 - z();
        return dx * dx + dy * dy + dz * dz < 144.0;
    }

    @Override protected String swimSplashSound() { return "minecraft:entity.dolphin.splash"; }

    @Override protected String getSwimSound() { return "minecraft:entity.dolphin.swim"; }

    @Override public String getAmbientSound() { return isInWater() ? "entity.dolphin.ambient_water" : "entity.dolphin.ambient"; }

    @Override protected String getHurtSound(Damage source) { return "entity.dolphin.hurt"; }

    @Override protected String getDeathSound() { return "entity.dolphin.death"; }

    /** 보물 구조물을 가까이서 찾지 못하는 것으로 처리하는 DolphinSwimToTreasureGoal. */
    static final class DolphinSwimToTreasureGoal extends Goal {
        private final Dolphin dolphin;
        private boolean stuck;

        DolphinSwimToTreasureGoal(Dolphin dolphin) {
            this.dolphin = dolphin;
            setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override public boolean isInterruptable() { return false; }

        @Override public boolean canUse() { return dolphin.gotFish() && dolphin.getAirSupply() >= 100; }

        @Override
        public boolean canContinueToUse() {
            return !closeTo(dolphin, 4.0) && !stuck && dolphin.getAirSupply() >= 100;
        }

        @Override
        public void start() {
            stuck = false;
            dolphin.getNavigation().stop();
            var maps = dolphin.level().explorerMaps();
            Pos here = dolphin.blockPosition();
            int[] found = maps == null ? null : maps.findNearestStructurePos("minecraft:dolphin_located", here.x(), here.y(), here.z(), 50);
            if (found != null) {
                dolphin.setTreasurePos(new Pos(found[0], found[1], found[2]));
                dolphin.broadcastEntityEvent((byte) 38);
            } else {
                stuck = true;
            }
        }

        /** Vec3i.closerToCenterThan: 목표 x·z 에 돌고래 칸 높이를 합친 칸의 중심까지 4 미만인가(바닐라 jd.a(x, y, z) 칸). */
        private static boolean closeTo(Dolphin d, double dist) {
            Pos p = d.getTreasurePos();
            double dx = p.x() + 0.5 - d.x(), dy = Math.floor(d.y()) + 0.5 - d.y(), dz = p.z() + 0.5 - d.z();
            return dx * dx + dy * dy + dz * dz < dist * dist;
        }

        @Override
        public void tick() {
            if (dolphin.closeToNextPos() || dolphin.getNavigation().isDone()) {
                Pos tp = dolphin.getTreasurePos();
                double[] center = {tp.x() + 0.5, tp.y() + 0.5, tp.z() + 0.5};
                double[] pos = org.domi.furnace.server.entity.ai.util.DefaultRandomPos.getPosTowards(dolphin, 16, 1, center, Math.PI / 8);
                if (pos == null) pos = org.domi.furnace.server.entity.ai.util.DefaultRandomPos.getPosTowards(dolphin, 8, 4, center, Math.PI / 2);
                if (pos != null) {
                    Pos bp = new Pos((int) Math.floor(pos[0]), (int) Math.floor(pos[1]), (int) Math.floor(pos[2]));
                    if (!Fluids.isWater(dolphin.level().getFluidState(bp))
                            || !org.domi.furnace.server.block.Pathfinding.isPathfindable(dolphin.level().getBlockState(bp), org.domi.furnace.server.block.Pathfinding.WATER)) {
                        pos = org.domi.furnace.server.entity.ai.util.DefaultRandomPos.getPosTowards(dolphin, 8, 5, center, Math.PI / 2);
                    }
                }
                if (pos == null) {
                    stuck = true;
                    return;
                }
                dolphin.getLookControl().setLookAt(pos[0], pos[1], pos[2], dolphin.getMaxHeadYRot() + 20, dolphin.getMaxHeadXRot());
                dolphin.getNavigation().moveTo(pos[0], pos[1], pos[2], 1.3);
                if (dolphin.level().random().nextInt(adjustedTickDelay(80)) == 0) dolphin.broadcastEntityEvent((byte) 38);
            }
        }

        @Override
        public void stop() {
            if (closeTo(dolphin, 4.0) || stuck) dolphin.setGotFish(false);
        }
    }

    /** DolphinSwimWithPlayerGoal: 헤엄치는 플레이어(10칸 안)를 따라가며, 가끔 돌고래의 가호(100틱)를 준다. */
    static final class DolphinSwimWithPlayerGoal extends Goal {
        private static final org.domi.furnace.server.entity.ai.targeting.TargetingConditions SWIM_WITH_PLAYER_TARGETING =
                org.domi.furnace.server.entity.ai.targeting.TargetingConditions.forNonCombat().range(10.0).ignoreLineOfSight();
        private final Dolphin dolphin;
        private final double speedModifier;
        private Player player;

        DolphinSwimWithPlayerGoal(Dolphin dolphin, double speedModifier) {
            this.dolphin = dolphin;
            this.speedModifier = speedModifier;
            setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            player = dolphin.level().getNearestPlayer(SWIM_WITH_PLAYER_TARGETING, dolphin, dolphin.x(), dolphin.y(), dolphin.z());
            return player != null && player.swimming && dolphin.getTarget() != player;
        }

        @Override
        public boolean canContinueToUse() {
            if (player == null || !player.swimming) return false;
            double dx = dolphin.x() - player.x(), dy = dolphin.y() - player.y(), dz = dolphin.z() - player.z();
            return dx * dx + dy * dy + dz * dz < 256.0;
        }

        @Override
        public void start() {
            { var pl = player; pl.runOnOwner(() -> pl.vitals().addEffect(new org.domi.furnace.server.effect.MobEffectInstance(org.domi.furnace.server.effect.MobEffect.DOLPHINS_GRACE, 100), org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.DOLPHIN)); }
        }

        @Override
        public void stop() {
            player = null;
            dolphin.getNavigation().stop();
        }

        @Override
        public void tick() {
            dolphin.getLookControl().setLookAt(player.x(), player.eyeY(), player.z(), dolphin.getMaxHeadYRot() + 20, dolphin.getMaxHeadXRot());
            double dx = dolphin.x() - player.x(), dy = dolphin.y() - player.y(), dz = dolphin.z() - player.z();
            if (dx * dx + dy * dy + dz * dz < 6.25) dolphin.getNavigation().stop();
            else dolphin.getNavigation().moveTo(player, speedModifier);
            if (player.swimming && dolphin.level().random().nextInt(6) == 0) {
                { var pl = player; pl.runOnOwner(() -> pl.vitals().addEffect(new org.domi.furnace.server.effect.MobEffectInstance(org.domi.furnace.server.effect.MobEffect.DOLPHINS_GRACE, 100), org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.DOLPHIN)); }
            }
        }
    }

    /** DolphinJumpGoal: 앞쪽 물이 충분히 트여 있으면 물 위로 뛰어오른다. */
    static final class DolphinJumpGoal extends Goal {
        private static final int[] STEPS_TO_CHECK = {0, 1, 4, 5, 6, 7};
        private final Dolphin dolphin;
        private final int interval;
        private boolean breached;

        DolphinJumpGoal(Dolphin dolphin, int interval) {
            this.dolphin = dolphin;
            this.interval = reducedTickDelay(interval);
            setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            if (dolphin.random().nextInt(interval) != 0) return false;
            int dir = Dir.fromYRot(dolphin.yRot());
            int dx = Dir.DX[dir], dz = Dir.DZ[dir];
            Pos pos = dolphin.blockPosition();
            for (int step : STEPS_TO_CHECK) {
                if (!waterIsClear(pos, dx, dz, step) || !surfaceIsClear(pos, dx, dz, step)) return false;
            }
            return true;
        }

        private boolean waterIsClear(Pos pos, int dx, int dz, int i) {
            Pos p = pos.offset(dx * i, 0, dz * i);
            return Fluids.isWater(dolphin.level().getFluidState(p)) && !B.INFO.blocksMotion(dolphin.level().getBlockState(p));
        }

        private boolean surfaceIsClear(Pos pos, int dx, int dz, int i) {
            return B.isAir(dolphin.level().getBlockState(pos.offset(dx * i, 1, dz * i))) && B.isAir(dolphin.level().getBlockState(pos.offset(dx * i, 2, dz * i)));
        }

        @Override
        public boolean canContinueToUse() {
            double d = dolphin.vy();
            return (!(d * d < 0.03F) || dolphin.xRot() == 0.0F || !(Math.abs(dolphin.xRot()) < 10.0F) || !dolphin.isInWater()) && !dolphin.onGround();
        }

        @Override public boolean isInterruptable() { return false; }

        @Override
        public void start() {
            int dir = Dir.fromYRot(dolphin.yRot());
            dolphin.setDeltaMovement(dolphin.vx() + Dir.DX[dir] * 0.6, dolphin.vy() + 0.7, dolphin.vz() + Dir.DZ[dir] * 0.6);
            dolphin.getNavigation().stop();
        }

        @Override public void stop() { dolphin.setXRot(0.0F); }

        @Override
        public void tick() {
            boolean was = breached;
            if (!was) breached = Fluids.isWater(dolphin.level().getFluidState(dolphin.blockPosition()));
            if (breached && !was) dolphin.playSound("entity.dolphin.jump", 1.0F, 1.0F);
            double vx = dolphin.vx(), vy = dolphin.vy(), vz = dolphin.vz();
            if (vy * vy < 0.03F && dolphin.xRot() != 0.0F) {
                dolphin.setXRot(dolphin.xRot() + 0.2F * Mth.wrapDegrees(0.0F - dolphin.xRot()));
            } else if (vx * vx + vy * vy + vz * vz > 1.0E-5F) {
                double h = Math.sqrt(vx * vx + vz * vz);
                double d = Math.atan2(-vy, h) * (double) (180.0F / (float) Math.PI);
                dolphin.setXRot((float) d);
            }
        }
    }

    /** PlayWithItemsGoal: 물속의 떨어진 아이템 쪽으로 가서 주워 든 뒤, 일정 시간 가지고 놀다 던진다. */
    private final class PlayWithItemsGoal extends Goal {
        private int cooldown;

        private java.util.List<ItemEntity> nearbyItems() {
            return level().getEntitiesOfClass(ItemEntity.class, boundingBox().inflate(8.0, 8.0, 8.0), ie -> !ie.hasPickUpDelay() && ie.isAlive() && ie.isInWater());
        }

        @Override
        public boolean canUse() {
            if (cooldown > tickCount) return false;
            return !nearbyItems().isEmpty() || !getItemBySlot(EquipmentSlot.MAINHAND).isEmpty();
        }

        @Override
        public void start() {
            var list = nearbyItems();
            if (!list.isEmpty()) {
                getNavigation().moveToEntity(list.get(0), 1.2F);
                playSound("entity.dolphin.play", 1.0F, 1.0F);
            }
            cooldown = 0;
        }

        @Override
        public void stop() {
            ItemStack stack = getItemBySlot(EquipmentSlot.MAINHAND);
            if (!stack.isEmpty()) {
                drop(stack);
                setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                cooldown = tickCount + random.nextInt(100);
            }
        }

        @Override
        public void tick() {
            var list = nearbyItems();
            ItemStack stack = getItemBySlot(EquipmentSlot.MAINHAND);
            if (!stack.isEmpty()) {
                drop(stack);
                setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            } else if (!list.isEmpty()) {
                getNavigation().moveToEntity(list.get(0), 1.2F);
            }
        }

        private void drop(ItemStack stack) {
            if (stack.isEmpty()) return;
            double y = eyeY() - 0.3F;
            var ie = new ItemEntity(level(), level().nextEntityId(), x(), y, z(), stack);
            ie.setPickUpDelay(40);
            ie.setThrower(Dolphin.this);
            float f1 = random.nextFloat() * (float) (Math.PI * 2);
            float f2 = 0.02F * random.nextFloat();
            float yr = yRot() * (float) (Math.PI / 180.0), xr = xRot() * (float) (Math.PI / 180.0);
            ie.setDeltaMovement(
                    0.3F * -Mth.sin(yr) * Mth.cos(xr) + Mth.cos(f1) * f2,
                    0.3F * Mth.sin(xr) * 1.5F,
                    0.3F * Mth.cos(yr) * Mth.cos(xr) + Mth.sin(f1) * f2);
            dropItemEntity(ie);
        }
    }

    /** FollowBoatGoal: 근처 보트를 모는 플레이어를 따라간다(먼저 뒤쪽으로 붙고, 가까워지면 진행 방향으로). */
    static final class FollowBoatGoal extends Goal {
        private enum Mode { TOWARDS_PLAYER, IN_BOAT_DIRECTION }

        private int timeToRecalcPath;
        private final PathfinderMob mob;
        private Player following;
        private Mode currentGoal;

        FollowBoatGoal(PathfinderMob mob) { this.mob = mob; }

        private static boolean moving(Player p) { return Math.abs(p.inputXxa()) > 0.0F || Math.abs(p.inputZza()) > 0.0F; }

        private java.util.List<Boat> nearbyBoats() { return mob.level().getEntitiesOfClass(Boat.class, mob.boundingBox().inflate(5.0), b -> true); }

        @Override
        public boolean canUse() {
            boolean flag = false;
            for (Boat boat : nearbyBoats()) {
                if (boat.getControllingPassenger() instanceof Player p && moving(p)) {
                    flag = true;
                    break;
                }
            }
            return following != null && moving(following) || flag;
        }

        @Override public boolean requiresUpdateEveryTick() { return true; }

        @Override public boolean canContinueToUse() { return following != null && following.isPassenger() && moving(following); }

        @Override
        public void start() {
            for (Boat boat : nearbyBoats()) {
                if (boat.getControllingPassenger() instanceof Player p) {
                    following = p;
                    break;
                }
            }
            timeToRecalcPath = 0;
            currentGoal = Mode.TOWARDS_PLAYER;
        }

        @Override public void stop() { following = null; }

        @Override
        public void tick() {
            boolean flag = moving(following);
            float f = currentGoal == Mode.IN_BOAT_DIRECTION ? (flag ? 0.01F : 0.0F) : 0.015F;
            mob.moveRelative(f, mob.getXxa(), mob.getYya(), mob.getZza());
            mob.move(Entity.MOVER_SELF, mob.vx(), mob.vy(), mob.vz());
            if (--timeToRecalcPath <= 0) {
                timeToRecalcPath = adjustedTickDelay(10);
                int dir = Dir.fromYRot(following.yaw());
                Pos at = following.blockPosition();
                double dx = mob.x() - following.x(), dy = mob.y() - following.y(), dz = mob.z() - following.z();
                double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (currentGoal == Mode.TOWARDS_PLAYER) {
                    Pos p = at.relative(Dir.opposite(dir)).offset(0, -1, 0);
                    mob.getNavigation().moveTo(p.x(), p.y(), p.z(), 1.0);
                    if (dist < 4.0F) {
                        timeToRecalcPath = 0;
                        currentGoal = Mode.IN_BOAT_DIRECTION;
                    }
                } else {
                    Pos p = at.relative(dir, 10);
                    mob.getNavigation().moveTo(p.x(), p.y() - 1, p.z(), 1.0);
                    if (dist > 12.0F) {
                        timeToRecalcPath = 0;
                        currentGoal = Mode.TOWARDS_PLAYER;
                    }
                }
            }
        }
    }
}
