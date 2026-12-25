// 바닐라 Squid: 물속을 이동 벡터(tx, ty, tz)를 따라 밀려 다닌다. 맞으면 먹물을 뿜고(30개 입자) 때린 쪽에서 도망친다. 체력 10.
// TODO(파티클): 먹물·거품 입자 패킷(난수만 같은 수 소비). 촉수·몸통 회전 애니메이션은 클라이언트 몫이라 생략.
package org.domi.furnace.server.entity;

import java.util.EnumSet;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.attribute.AttributeMap;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Fluids;
import org.domi.furnace.server.block.LegacyRandomSource;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.entity.ai.Goal;
import org.domi.furnace.server.entity.ai.control.Mth;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.animal.Squid")
public class Squid extends AgeableWaterCreature {
    /** canBeLeashed(디컴파일 y): 오징어(cgd)는 맬 수 있다. */
    @Override
    public boolean canBeLeashed() { return true; }


    /** Squid.finalizeSpawn: 무리의 새끼 확률 0.05. */
    @Override
    public AgeableMob.GroupData finalizeSpawn(org.domi.furnace.server.block.RandomSource r, DifficultyInstance difficulty, AgeableMob.GroupData data) {
        return super.finalizeSpawn(r, difficulty, data != null ? data : new AgeableMob.GroupData(0.05F));
    }

    @Override
    public AgeableMob getBreedOffspring(ChunkLevel level, AgeableMob partner) { return new Squid(level, level.nextEntityId()); }

    private float tentacleMovement;
    private float tentacleSpeed;
    private float rotateSpeed;
    /** 몸통 앞뒤 기울기(도). 바닐라 서버도 계산한다 — 먹물이 나가는 방향에 쓴다. */
    private float xBodyRot, xBodyRotO;
    private double tx, ty, tz;
    /** 바닐라 1.21.3 에는 선언만 남은 필드(항상 0). 플러그인이 NMS 로 읽고 쓴다. */
    private float speed;

    public Squid(ChunkLevel level, int id) { this(EntityType.SQUID, level, id); }

    protected Squid(EntityType type, ChunkLevel level, int id) {
        super(type, level, id);
        ((LegacyRandomSource) random).setSeed(id());
        this.tentacleSpeed = 1.0F / (random.nextFloat() + 1.0F) * 0.2F;
    }

    @Override
    protected void createAttributes(AttributeMap map) {
        super.createAttributes(map);
        map.add(Attribute.MAX_HEALTH, 10.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new SquidRandomMovementGoal(this));
        goalSelector.addGoal(1, new SquidFleeGoal());
    }

    @Override
    protected double defaultGravity() { return 0.08; }

    @Override public String getAmbientSound() { return "entity.squid.ambient"; }

    @Override protected float getSoundVolume() { return 0.4F; }

    @Override protected String getHurtSound(Damage source) { return "entity.squid.hurt"; }

    @Override protected String getDeathSound() { return "entity.squid.death"; }

    protected String getSquirtSound() { return "entity.squid.squirt"; }

    @Override
    protected void aiStep() {
        super.aiStep();
        xBodyRotO = xBodyRot;
        tentacleMovement += tentacleSpeed;
        if (tentacleMovement > (float) (Math.PI * 2)) {
            tentacleMovement -= (float) (Math.PI * 2);
            if (random.nextInt(10) == 0) tentacleSpeed = 1.0F / (random.nextFloat() + 1.0F) * 0.2F;
            broadcastEntityEvent((byte) 19);
        }
        if (isInWaterOrBubble()) {
            if (tentacleMovement < (float) Math.PI) {
                float f = tentacleMovement / (float) Math.PI;
                if (f > 0.75) {
                    if (isControlledByLocalInstance()) setDeltaMovement(tx, ty, tz);
                    rotateSpeed = 1.0F;
                } else {
                    rotateSpeed *= 0.8F;
                }
            } else {
                if (isControlledByLocalInstance()) setDeltaMovement(vx() * 0.9, vy() * 0.9, vz() * 0.9);
                rotateSpeed *= 0.99F;
            }
            double vx = vx(), vz = vz();
            yBodyRot += (-((float) Mth.atan2(vx, vz)) * (180.0F / (float) Math.PI) - yBodyRot) * 0.1F;
            setYRot(yBodyRot);
            xBodyRot += (-((float) Mth.atan2(Math.sqrt(vx * vx + vz * vz), vy())) * (180.0F / (float) Math.PI) - xBodyRot) * 0.1F;
        } else {
            double vy = vy();
            if (hasEffect(MobEffect.LEVITATION)) vy = 0.05 * (getEffect(MobEffect.LEVITATION).amplifier() + 1);
            else vy -= isNoGravity() ? 0.0 : defaultGravity();
            setDeltaMovement(0.0, vy * 0.98F, 0.0);
            xBodyRot += (-90.0F - xBodyRot) * 0.02F;
        }
    }

    @Override
    protected boolean hurtByBody(Damage source, float amount, Targetable attacker) {
        if (super.hurtByBody(source, amount, attacker) && getLastHurtByMob() != null) {
            spawnInk();
            return true;
        }
        return false;
    }

    private void spawnInk() {
        playSound(getSquirtSound(), getSoundVolume(), getVoicePitch());
        double[] at = rotateVector(0.0, -1.0, 0.0);
        for (int i = 0; i < 30; i++) {
            double[] d = rotateVector(random.nextFloat() * 0.6 - 0.3, -1.0, random.nextFloat() * 0.6 - 0.3);
            double s = (isBaby() ? 0.1F : 0.3F) + random.nextFloat() * 2.0F;
            level.sendParticles(org.domi.furnace.server.net.protocol.play.ParticleOptions.simple(inkParticle()),
                    at[0] + x(), at[1] + y() + 0.5, at[2] + z(), 0, d[0] * s, d[1] * s, d[2] * s, 0.1F);
        }
    }

    /** 바닐라 getInkParticle. */
    protected String inkParticle() { return "squid_ink"; }

    /** 바닐라 rotateVector: 지난 틱의 몸통 기울기(x 축)와 몸통 방향(y 축)만큼 돌린다. */
    private double[] rotateVector(double x, double y, double z) {
        float a = xBodyRotO * (float) (Math.PI / 180.0), b = -yBodyRotO * (float) (Math.PI / 180.0);
        float ca = Mth.cos(a), sa = Mth.sin(a), cb = Mth.cos(b), sb = Mth.sin(b);
        double y1 = y * ca + z * sa, z1 = z * ca - y * sa;
        return new double[] {x * cb + z1 * sb, y1, z1 * cb - x * sb};
    }

    @Override
    protected void travel(float inX, float inY, float inZ) {
        if (isControlledByLocalInstance()) move(MOVER_SELF, vx(), vy(), vz());
    }

    public void setMovementVector(double x, double y, double z) {
        this.tx = x;
        this.ty = y;
        this.tz = z;
    }

    public boolean hasMovementVector() { return tx * tx + ty * ty + tz * tz > 1.0E-5F; }

    static final class SquidRandomMovementGoal extends Goal {
        private final Squid squid;

        SquidRandomMovementGoal(Squid squid) { this.squid = squid; }

        @Override public boolean canUse() { return true; }

        @Override
        public void tick() {
            int i = squid.getNoActionTime();
            if (i > 100) {
                squid.setMovementVector(0.0, 0.0, 0.0);
            } else if (squid.random.nextInt(reducedTickDelay(50)) == 0 || !squid.isInWater() || !squid.hasMovementVector()) {
                float f = squid.random.nextFloat() * (float) (Math.PI * 2);
                float x = Mth.cos(f) * 0.2F;
                float y = -0.1F + squid.random.nextFloat() * 0.2F;
                float z = Mth.sin(f) * 0.2F;
                squid.setMovementVector(x, y, z);
            }
        }
    }

    final class SquidFleeGoal extends Goal {
        private int fleeTicks;

        @Override
        public boolean canUse() {
            Targetable last = getLastHurtByMob();
            if (!isInWater() || last == null) return false;
            double dx = x() - last.x(), dy = y() - last.y(), dz = z() - last.z();
            return dx * dx + dy * dy + dz * dz < 100.0;
        }

        @Override public void start() { fleeTicks = 0; }

        @Override public boolean requiresUpdateEveryTick() { return true; }

        @Override
        public void tick() {
            fleeTicks++;
            Targetable last = getLastHurtByMob();
            if (last != null) {
                double vx = x() - last.x(), vy = y() - last.y(), vz = z() - last.z();
                Pos p = new Pos((int) Math.floor(x() + vx), (int) Math.floor(y() + vy), (int) Math.floor(z() + vz));
                int state = level.getBlockState(p);
                int fluid = level.getFluidState(p);
                if (Fluids.isWater(fluid) || B.isAir(state)) {
                    double d = Math.sqrt(vx * vx + vy * vy + vz * vz);
                    if (d > 0.0) {
                        // 바닐라는 vec.normalize() 결과를 버린다 — 정규화하지 않고 그대로 배율만 곱한다
                        double s = 3.0;
                        if (d > 5.0) s -= (d - 5.0) / 5.0;
                        if (s > 0.0) {
                            vx *= s;
                            vy *= s;
                            vz *= s;
                        }
                    }
                    if (B.isAir(state)) vy = 0.0;
                    setMovementVector(vx / 20.0, vy / 20.0, vz / 20.0);
                }
            }
        }
    }

    /** getMovementEmission = EVENTS: 게임 이벤트만 내고 걸음·헤엄 소리는 이동으로 내지 않는다. */
    @Override
    protected MovementEmission getMovementEmission() { return MovementEmission.EVENTS; }
}
