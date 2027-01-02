// 바닐라 Vex: 소환사가 부르는 날아다니는 작은 몹. 벽을 통과하고(noPhysics), 수명이 다하면 굶주림 피해를 받는다. 소환주와 같은 목표를 쫓는다.
package org.domi.furnace.server.entity;

import org.domi.furnace.api.event.entity.EntityTargetEvent.TargetReason;
import java.util.EnumSet;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.attribute.AttributeMap;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.ai.Goal;
import org.domi.furnace.server.entity.ai.control.VexMoveControl;
import org.domi.furnace.server.entity.ai.goal.*;
import org.domi.furnace.server.entity.ai.targeting.TargetingConditions;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.monster.Vex")
public class Vex extends Monster {
    public static final int DATA_FLAGS_ID = EntityDataIds.Vex_DATA_FLAGS_ID;
    private static final int FLAG_IS_CHARGING = 1;
    private Mob owner;
    private java.util.UUID ownerId;
    private Pos boundOrigin;
    private boolean hasLimitedLife;
    private int limitedLifeTicks;

    public Vex(ChunkLevel level, int id) {
        super(EntityType.VEX, level, id);
        moveControl = new VexMoveControl(this);
        xpReward = 3;
    }

    @Override
    protected void createAttributes(AttributeMap map) {
        super.createAttributes(map);
        map.add(Attribute.MAX_HEALTH, 14.0).add(Attribute.ATTACK_DAMAGE, 4.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_FLAGS_ID, SetEntityData.SERIALIZER_BYTE, (byte) 0);
    }

    @Override
    protected boolean isAffectedByBlocks() { return !isRemoved(); }

    @Override
    public void tick() {
        noPhysics = true;
        super.tick();
        noPhysics = false;
        setNoGravity(true);
        if (hasLimitedLife && --limitedLifeTicks <= 0) {
            limitedLifeTicks = 20;
            hurt(new Damage("starve", false, false, false), 1.0F);
        }
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(4, new VexChargeAttackGoal());
        goalSelector.addGoal(8, new VexRandomMoveGoal());
        goalSelector.addGoal(9, new LookAtPlayerGoal(this, 3.0F, 1.0F));
        goalSelector.addGoal(10, new LookAtMobGoal(this, Mob.class, 8.0F, 0.02F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, Raider.class).setAlertOthers());
        targetSelector.addGoal(2, new VexCopyOwnerTargetGoal(this));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal(this, Player.class, true));
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        boundOrigin = tag.tags().get("bound_pos") instanceof int[] p && p.length == 3 ? new Pos(p[0], p[1], p[2]) : null;
        if (tag.tags().containsKey("life_ticks")) setLimitedLife(tag.getIntOr0("life_ticks"));
        else hasLimitedLife = false;
        owner = null;
        ownerId = tag.tags().get("owner") instanceof int[] u && u.length == 4 ? org.domi.furnace.server.bossbar.CustomBossEvents.uuidFromInts(u) : null;
    }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        if (boundOrigin != null) tag.putIntArray("bound_pos", new int[] {boundOrigin.x(), boundOrigin.y(), boundOrigin.z()});
        if (hasLimitedLife) tag.putInt("life_ticks", limitedLifeTicks);
        if (ownerId != null) tag.putIntArray("owner", org.domi.furnace.server.bossbar.CustomBossEvents.uuidToInts(ownerId));
    }

    /** EntityReference.get: 잡아 둔 주인이 빠졌으면 UUID 로 다시 찾는다. */
    public Mob getOwner() {
        if (owner != null && !owner.isRemoved()) return owner;
        if (ownerId != null && level.entityByUuid(ownerId) instanceof Mob found && !found.isRemoved()) owner = found;
        return owner != null && owner.isRemoved() ? null : owner;
    }

    public void setOwner(Mob m) {
        owner = m;
        ownerId = m == null ? null : m.uuid();
    }

    public Pos getBoundOrigin() { return boundOrigin; }

    public void setBoundOrigin(Pos p) { boundOrigin = p; }

    public boolean hasLimitedLife() { return hasLimitedLife; }

    public void setHasLimitedLife(boolean v) { hasLimitedLife = v; }

    public int limitedLifeTicks() { return limitedLifeTicks; }

    public void setLimitedLifeTicks(int t) { limitedLifeTicks = t; }

    /** Paper CraftVex.setLifeTicks: setLimitedLife(ticks) 뒤 음수면 수명 제한을 끈다. */
    public void setLifeTicks(int ticks) {
        setLimitedLife(ticks);
        if (ticks < 0) hasLimitedLife = false;
    }

    public void setLimitedLife(int ticks) {
        hasLimitedLife = true;
        limitedLifeTicks = ticks;
    }

    private boolean getVexFlag(int f) { return ((Byte) entityData.get(DATA_FLAGS_ID) & f) != 0; }

    private void setVexFlag(int f, boolean on) {
        int b = (Byte) entityData.get(DATA_FLAGS_ID);
        entityData.set(DATA_FLAGS_ID, (byte) ((on ? b | f : b & ~f) & 0xFF));
    }

    public boolean isCharging() { return getVexFlag(FLAG_IS_CHARGING); }

    public void setIsCharging(boolean v) { setVexFlag(FLAG_IS_CHARGING, v); }

    @Override public float getLightLevelDependentMagicValue() { return 1.0F; }

    @Override
    public void finalizeSpawn(org.domi.furnace.server.block.RandomSource r, DifficultyInstance difficulty) {
        populateDefaultEquipmentSlots(r, difficulty);
        populateDefaultEquipmentEnchantments(r, difficulty);
        super.finalizeSpawn(r, difficulty);
    }

    @Override
    protected void populateDefaultEquipmentSlots(org.domi.furnace.server.block.RandomSource r, DifficultyInstance difficulty) {
        setItemSlot(EquipmentSlot.MAINHAND, stackOf("minecraft:iron_sword"));
        setDropChance(EquipmentSlot.MAINHAND, 0.0F);
    }

    @Override public String getAmbientSound() { return "entity.vex.ambient"; }

    @Override protected String getDeathSound() { return "entity.vex.death"; }

    @Override protected String getHurtSound(Damage source) { return "entity.vex.hurt"; }

    private static double distSqr(Entity a, Targetable b) {
        double dx = b.x() - a.x(), dy = b.y() - a.y(), dz = b.z() - a.z();
        return dx * dx + dy * dy + dz * dz;
    }

    class VexChargeAttackGoal extends Goal {
        VexChargeAttackGoal() { setFlags(EnumSet.of(Flag.MOVE)); }

        @Override
        public boolean canUse() {
            Targetable t = getTarget();
            return t != null && t.isAlive() && !getMoveControl().hasWanted() && random.nextInt(reducedTickDelay(7)) == 0 && distSqr(Vex.this, t) > 4.0;
        }

        @Override
        public boolean canContinueToUse() {
            return getMoveControl().hasWanted() && isCharging() && getTarget() != null && getTarget().isAlive();
        }

        @Override
        public void start() {
            Targetable t = getTarget();
            if (t != null) getMoveControl().setWantedPosition(t.x(), t.eyeY(), t.z(), 1.0);
            setIsCharging(true);
            playSound("entity.vex.charge", 1.0F, 1.0F);
        }

        @Override public void stop() { setIsCharging(false); }

        @Override public boolean requiresUpdateEveryTick() { return true; }

        @Override
        public void tick() {
            Targetable t = getTarget();
            if (t != null) {
                if (boundingBox().intersects(t.boundingBox())) {
                    doHurtTarget(t);
                    setIsCharging(false);
                } else if (distSqr(Vex.this, t) < 9.0) {
                    getMoveControl().setWantedPosition(t.x(), t.eyeY(), t.z(), 1.0);
                }
            }
        }
    }

    class VexRandomMoveGoal extends Goal {
        VexRandomMoveGoal() { setFlags(EnumSet.of(Flag.MOVE)); }

        @Override public boolean canUse() { return !getMoveControl().hasWanted() && random.nextInt(reducedTickDelay(7)) == 0; }

        @Override public boolean canContinueToUse() { return false; }

        @Override
        public void tick() {
            Pos origin = getBoundOrigin() != null ? getBoundOrigin() : blockPosition();
            for (int i = 0; i < 3; i++) {
                Pos p = new Pos(origin.x() + random.nextInt(15) - 7, origin.y() + random.nextInt(11) - 5, origin.z() + random.nextInt(15) - 7);
                if (level.isEmptyBlock(p)) {
                    getMoveControl().setWantedPosition(p.x() + 0.5, p.y() + 0.5, p.z() + 0.5, 0.25);
                    if (getTarget() == null) getLookControl().setLookAt(p.x() + 0.5, p.y() + 0.5, p.z() + 0.5, 180.0F, 20.0F);
                    break;
                }
            }
        }
    }

    static class VexCopyOwnerTargetGoal extends TargetGoal {
        private final TargetingConditions copyOwnerTargeting = TargetingConditions.forNonCombat().ignoreLineOfSight().ignoreInvisibilityTesting();
        private final Vex vex;

        VexCopyOwnerTargetGoal(Vex vex) {
            super(vex, false);
            this.vex = vex;
        }

        @Override
        public boolean canUse() {
            Mob o = vex.getOwner();
            return o != null && o.getTarget() != null && canAttack(o.getTarget(), copyOwnerTargeting);
        }

        @Override
        public void start() {
            Mob o = vex.getOwner();
            vex.setTarget(o == null ? null : o.getTarget(), TargetReason.OWNER_ATTACKED_TARGET, true);
            super.start();
        }
    }

    /** 공중을 나는 동안 날갯짓 진동(FLAP)을 내는 때(Entity.applyMovementEmission). */
    @Override
    protected boolean isFlapping() { return tickCount % 4 == 0; }
}
