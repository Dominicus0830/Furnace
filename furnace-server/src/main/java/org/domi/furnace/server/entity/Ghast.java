// 바닐라 Ghast: 네더의 거대한 날아다니는 몹. 64칸 안에서 대상이 보이면 큰 불덩이(폭발력 explosionPower)를 쏜다. 가스트가 쏜 불덩이를 플레이어가 되치면 즉사한다.
package org.domi.furnace.server.entity;

import java.util.EnumSet;
import java.util.function.BooleanSupplier;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.attribute.AttributeMap;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Fluids;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.RandomSource;
import org.domi.furnace.server.block.Shape;
import org.domi.furnace.server.entity.ai.Goal;
import org.domi.furnace.server.entity.ai.control.MoveControl;
import org.domi.furnace.server.entity.ai.control.Mth;
import org.domi.furnace.server.entity.ai.goal.NearestAttackableTargetGoal;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.monster.Ghast")
public class Ghast extends FlyingMob implements Enemy {

    @Override
    protected boolean shouldDespawnInPeaceful() { return true; }

    public static final int DATA_IS_CHARGING = EntityDataIds.Ghast_DATA_IS_CHARGING;
    private boolean takingPlayerFireball;

    /** cjx.g: 직접 원인이 큰 불덩이이고 때린 쪽이 플레이어다(되친 불덩이). */
    private boolean isFireballFromPlayer(Targetable attacker) { return directCause() instanceof LargeFireball && attacker instanceof Player; }

    /** cjx.isInvulnerableTo: 되친 불덩이는 일반 면역을 건너뛴다(무적 플래그만 본다). */
    @Override
    public boolean isInvulnerableTo(Damage source) {
        if (takingPlayerFireball) return isRemoved() || isInvulnerable() && !source.bypassesInvulnerability();
        return super.isInvulnerableTo(source);
    }

    /** cjx.hurt: 되친 불덩이는 피해 1000(즉사), 그 밖에는 무적이면 거절. */
    @Override
    protected boolean hurtByBody(Damage source, float amount, Targetable attacker) {
        if (isFireballFromPlayer(attacker)) {
            takingPlayerFireball = true;
            try {
                super.hurtByBody(source, 1000.0F, attacker);
            } finally {
                takingPlayerFireball = false;
            }
            return true;
        }
        return isInvulnerableTo(source) ? false : super.hurtByBody(source, amount, attacker);
    }

    private int explosionPower = 1;

    /** 1.21.8 Ghast.travel: 물·용암·공중 마찰이 땅 위에서도 같다(travelFlying 0.02). */
    @Override
    protected void travel(float inX, float inY, float inZ) { travelFlying(this, 0.02F, 0.02F, 0.02F, inX, inY, inZ); }

    static void travelFlying(Mob m, float water, float lava, float air, float inX, float inY, float inZ) {
        if (!m.isControlledByLocalInstance()) return;
        double scale;
        if (m.isInWater()) {
            m.moveRelative(water, inX, inY, inZ);
            scale = 0.8F;
        } else if (m.isInLava()) {
            m.moveRelative(lava, inX, inY, inZ);
            scale = 0.5;
        } else {
            m.moveRelative(air, inX, inY, inZ);
            scale = 0.91F;
        }
        m.move(MOVER_SELF, m.vx(), m.vy(), m.vz());
        m.setDeltaMovement(m.vx() * scale, m.vy() * scale, m.vz() * scale);
    }

    @Override public boolean onClimbable() { return false; }

    @Override public boolean supportQuadLeashAsHolder() { return true; }

    @Override public double leashElasticDistance() { return 10.0; }

    @Override public double leashSnapDistance() { return 16.0; }

    /** faceMovementDirection: 대상이 없으면 움직이는 쪽, 64칸 안이면 대상 쪽을 본다. */
    static void faceMovementDirection(Mob m) {
        Targetable t = m.getTarget();
        if (t == null) {
            m.setYRot(-((float) Mth.atan2(m.vx(), m.vz())) * (180.0F / (float) Math.PI));
            m.setYBodyRot(m.yRot());
        } else {
            double dx = t.x() - m.x(), dy = t.y() - m.y(), dz = t.z() - m.z();
            if (dx * dx + dy * dy + dz * dz < 4096.0) {
                m.setYRot(-((float) Mth.atan2(t.x() - m.x(), t.z() - m.z())) * (180.0F / (float) Math.PI));
                m.setYBodyRot(m.yRot());
            }
        }
    }

    public Ghast(ChunkLevel level, int id) {
        super(EntityType.GHAST, level, id);
        this.xpReward = 5;
        this.moveControl = new GhastMoveControl(this, false, () -> false);
    }

    @Override
    protected void createAttributes(AttributeMap map) {
        super.createAttributes(map);
        map.add(Attribute.MAX_HEALTH, 10.0).add(Attribute.FOLLOW_RANGE, 100.0).add(Attribute.FLYING_SPEED, 0.06);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(5, new RandomFloatAroundGoal(this));
        goalSelector.addGoal(7, new GhastLookGoal(this));
        goalSelector.addGoal(7, new GhastShootFireballGoal(this));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal(this, Player.class, 10, true, false, t -> Math.abs(t.y() - y()) <= 4.0));
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_IS_CHARGING, SetEntityData.SERIALIZER_BOOLEAN, false);
    }

    public boolean isCharging() { return (Boolean) entityData.get(DATA_IS_CHARGING); }

    public void setCharging(boolean v) { entityData.set(DATA_IS_CHARGING, v); }

    public int getExplosionPower() { return explosionPower; }

    public void setExplosionPower(int p) { explosionPower = p; }

    @Override public String getAmbientSound() { return "entity.ghast.ambient"; }

    @Override protected String getHurtSound(Damage source) { return "entity.ghast.hurt"; }

    @Override protected String getDeathSound() { return "entity.ghast.death"; }

    @Override
    protected float getSoundVolume() { return 5.0F; }

    @Override public String soundSource() { return "hostile"; }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("ExplosionPower", (byte) explosionPower);
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("ExplosionPower")) explosionPower = tag.getByte("ExplosionPower");
    }

    /** 1.21.8 GhastMoveControl: careful 이면 주변 한 칸까지 비어야 하고 피할 블록·유체를 본다(행복한 가스트). */
    static final class GhastMoveControl extends MoveControl {
        private final Mob ghast;
        private int floatDuration;
        private final boolean careful;
        private final BooleanSupplier shouldBeStopped;

        GhastMoveControl(Mob ghast, boolean careful, BooleanSupplier shouldBeStopped) {
            super(ghast);
            this.ghast = ghast;
            this.careful = careful;
            this.shouldBeStopped = shouldBeStopped;
        }

        @Override
        public void tick() {
            if (shouldBeStopped.getAsBoolean()) {
                operation = Operation.WAIT;
                ghast.stopInPlace();
            }
            if (operation == Operation.MOVE_TO) {
                if (floatDuration-- <= 0) {
                    floatDuration += ghast.random().nextInt(5) + 2;
                    double dx = wantedX - ghast.x(), dy = wantedY - ghast.y(), dz = wantedZ - ghast.z();
                    if (canReach(dx, dy, dz)) {
                        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
                        double k = len < 1.0E-5F ? 0.0 : ghast.attributeValue(Attribute.FLYING_SPEED) * 5.0 / 3.0 / len;
                        ghast.setDeltaMovement(ghast.vx() + dx * k, ghast.vy() + dy * k, ghast.vz() + dz * k);
                    } else {
                        operation = Operation.WAIT;
                    }
                }
            }
        }

        private boolean canReach(double dx, double dy, double dz) {
            AABB box = ghast.boundingBox(), moved = box.move(dx, dy, dz);
            if (careful) {
                AABB wide = moved.inflate(1.0);
                for (int z = floor(wide.minZ()); z <= floor(wide.maxZ()); z++)
                    for (int y = floor(wide.minY()); y <= floor(wide.maxY()); y++)
                        for (int x = floor(wide.minX()); x <= floor(wide.maxX()); x++)
                            if (!traversable(new Pos(x, y, z), null, false, false)) return false;
            }
            boolean water = ghast.isInWater(), lava = ghast.isInLava();
            double[] to = {ghast.x() + dx, ghast.y() + dy, ghast.z() + dz};
            boolean[] ok = {true};
            BoxTraversal.forEach(ghast.x(), ghast.y(), ghast.z(), to[0], to[1], to[2], moved, (p, step) -> {
                if (!box.intersects(new AABB(p.x(), p.y(), p.z(), p.x() + 1, p.y() + 1, p.z() + 1)) && !traversable(p, to, water, lava)) ok[0] = false;
                return ok[0];
            });
            return ok[0];
        }

        /** to 가 null 이면 길 검사가 아닌 둘레 검사. */
        private boolean traversable(Pos p, double[] to, boolean inWater, boolean inLava) {
            ChunkLevel level = ghast.level();
            int state = level.getBlockState(p);
            if (B.isAir(state)) return true;
            Shape shape = B.INFO.collisionShape(state);
            boolean free = to == null ? shape.boxCount() == 0
                    : !BoxTraversal.touches(ghast.boundingBox(), ghast.x(), ghast.y(), ghast.z(), to[0], to[1], to[2], p, shape);
            if (!careful) return free;
            if (B.isTag(state, "minecraft:happy_ghast_avoids")) return false;
            int fluid = level.getFluidState(p);
            if (!Fluids.isEmpty(fluid) && (to == null || touchesFluid(fluid, p, to))) {
                if (Fluids.isWater(fluid)) return inWater;
                if (Fluids.isLava(fluid)) return inLava;
            }
            return free;
        }

        private boolean touchesFluid(int fluid, Pos p, double[] to) {
            int above = ghast.level().getFluidState(p.above());
            boolean same = Fluids.isWater(fluid) ? Fluids.isWater(above) : Fluids.isLava(above);
            double h = same ? 1.0 : Fluids.amount(fluid) / 9.0F;
            if (h <= 0.0) return false;
            return BoxTraversal.touches(ghast.boundingBox(), ghast.x(), ghast.y(), ghast.z(), to[0], to[1], to[2], p, Shape.box(0.0, 0.0, 0.0, 1.0, h, 1.0));
        }

        private static int floor(double d) { return (int) Math.floor(d); }
    }

    /** distanceToBlocks > 0 이면 그 거리 안에 블록이 있는 빈 지점만 고른다. 집(제한 구역)이 있으면 그 안에서. */
    static final class RandomFloatAroundGoal extends Goal {
        private final Mob ghast;
        private final int distanceToBlocks;

        RandomFloatAroundGoal(Mob ghast) { this(ghast, 0); }

        RandomFloatAroundGoal(Mob ghast, int distanceToBlocks) {
            this.ghast = ghast;
            this.distanceToBlocks = distanceToBlocks;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            MoveControl mc = ghast.getMoveControl();
            if (!mc.hasWanted()) return true;
            double dx = mc.getWantedX() - ghast.x(), dy = mc.getWantedY() - ghast.y(), dz = mc.getWantedZ() - ghast.z();
            double d = dx * dx + dy * dy + dz * dz;
            return d < 1.0 || d > 3600.0;
        }

        @Override public boolean canContinueToUse() { return false; }

        @Override
        public void start() {
            Vec3 v = flyToPosition();
            ghast.getMoveControl().setWantedPosition(v.x(), v.y(), v.z(), 1.0);
        }

        private Vec3 flyToPosition() {
            ChunkLevel level = ghast.level();
            var r = ghast.random();
            Vec3 from = new Vec3(ghast.x(), ghast.y(), ghast.z()), v = null;
            for (int i = 0; i < 64; i++) {
                v = randomPosition(from, r);
                if (!withinHome(v)) v = null;
                if (v != null && goodTarget(level, v)) return v;
            }
            if (v == null) v = randomPosition(from, r);
            int x = (int) Math.floor(v.x()), y = (int) Math.floor(v.y()), z = (int) Math.floor(v.z());
            int height = level.getMotionBlockingHeight(x, z);
            if (height < y && height > level.minBuildHeight()) v = new Vec3(v.x(), ghast.y() - Math.abs(ghast.y() - v.y()), v.z());
            return v;
        }

        private static Vec3 randomPosition(Vec3 from, RandomSource r) {
            double x = from.x() + (r.nextFloat() * 2.0F - 1.0F) * 16.0F;
            double y = from.y() + (r.nextFloat() * 2.0F - 1.0F) * 16.0F;
            double z = from.z() + (r.nextFloat() * 2.0F - 1.0F) * 16.0F;
            return new Vec3(x, y, z);
        }

        private boolean withinHome(Vec3 v) {
            if (!ghast.hasRestriction()) return true;
            Pos c = ghast.getRestrictCenter();
            double dx = c.x() + 0.5 - v.x(), dy = c.y() + 0.5 - v.y(), dz = c.z() + 0.5 - v.z();
            return dx * dx + dy * dy + dz * dz < (double) (ghast.getRestrictRadius() * ghast.getRestrictRadius());
        }

        private boolean goodTarget(ChunkLevel level, Vec3 v) {
            if (distanceToBlocks <= 0) return true;
            Pos p = new Pos((int) Math.floor(v.x()), (int) Math.floor(v.y()), (int) Math.floor(v.z()));
            if (!B.isAir(level.getBlockState(p))) return false;
            for (int dir : Dir.ALL) {
                for (int i = 1; i < distanceToBlocks; i++) {
                    if (!B.isAir(level.getBlockState(p.relative(dir, i)))) return true;
                }
            }
            return false;
        }
    }

    static final class GhastLookGoal extends Goal {
        private final Mob ghast;

        GhastLookGoal(Mob ghast) {
            this.ghast = ghast;
            setFlags(EnumSet.of(Flag.LOOK));
        }

        @Override public boolean canUse() { return true; }

        @Override public boolean requiresUpdateEveryTick() { return true; }

        @Override public void tick() { faceMovementDirection(ghast); }
    }

    static final class GhastShootFireballGoal extends Goal {
        private final Ghast ghast;
        private int chargeTime;

        GhastShootFireballGoal(Ghast ghast) { this.ghast = ghast; }

        @Override public boolean canUse() { return ghast.getTarget() != null; }

        @Override public void start() { chargeTime = 0; }

        @Override public void stop() { ghast.setCharging(false); }

        @Override public boolean requiresUpdateEveryTick() { return true; }

        @Override
        public void tick() {
            Targetable t = ghast.getTarget();
            if (t != null) {
                double dx0 = t.x() - ghast.x(), dy0 = t.y() - ghast.y(), dz0 = t.z() - ghast.z();
                if (dx0 * dx0 + dy0 * dy0 + dz0 * dz0 < 4096.0 && ghast.hasLineOfSight(t)) {
                    ChunkLevel level = ghast.level();
                    chargeTime++;
                    if (chargeTime == 10 && !ghast.isSilent()) level.levelEvent(null, 1015, ghast.blockPosition(), 0);
                    if (chargeTime == 20) {
                        Vec3 v = ghast.getViewVector(1.0F);
                        double dx = t.x() - (ghast.x() + v.x() * 4.0);
                        double dy = t.y() + t.bbHeight() * 0.5 - (0.5 + ghast.y() + ghast.bbHeight() * 0.5);
                        double dz = t.z() - (ghast.z() + v.z() * 4.0);
                        if (!ghast.isSilent()) level.levelEvent(null, 1016, ghast.blockPosition(), 0);
                        LargeFireball fireball = new LargeFireball(level, level.nextEntityId());
                        fireball.setExplosionPower(ghast.getExplosionPower());
                        fireball.bukkitYield = ghast.getExplosionPower();   // Paper
                        fireball.launchFrom(ghast, dx, dy, dz);
                        fireball.setPos(ghast.x() + v.x() * 4.0, ghast.y() + ghast.bbHeight() * 0.5 + 0.5, fireball.z() + v.z() * 4.0);
                        level.addFreshEntity(fireball);
                        chargeTime = -40;
                    }
                } else if (chargeTime > 0) {
                    chargeTime--;
                }
                ghast.setCharging(chargeTime > 10);
            }
        }
    }
    @Override public int getMaxSpawnClusterSize() { return 1; }
}
