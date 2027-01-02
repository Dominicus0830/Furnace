// 바닐라 MinecartTNT: 켜진 활성화 레일·불·폭발로 도화선(80 틱), 빠르게 부딪히거나 3 넘게 떨어지면 바로 터진다.
// 세기 바탕(explosion_power, 기본 4) + 난수 × 1.5 × min(√속도², 5). 도화선이 탄 동안 자기 폭발은 레일(과 위가 레일인 칸)을 부수지 않는다.
// 불붙은 화살에 맞으면(hurt 의 직접 원인) 화살 속도²로 바로 터지고, 폭발 피해의 원인은 화살을 쏜 쪽이다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.vehicle.MinecartTNT")
public class MinecartTNT extends AbstractMinecart {

    private static final float DEFAULT_EXPLOSION_POWER_BASE = 4.0F;

    private int fuse = -1;
    /** explosion_speed_factor: 속도에 따라 더해지는 세기의 배율(0~128, 1.21.4). */
    public float explosionSpeedFactor = 1.0F;
    /** explosion_power: 폭발 세기의 바탕(0~128). */
    public float explosionPowerBase = DEFAULT_EXPLOSION_POWER_BASE;
    /** Paper isIncendiary: 터질 때 불을 붙이는가(저장하지 않는다). */
    public boolean isIncendiary;

    public MinecartTNT(ChunkLevel level, int id) { super(EntityType.TNT_MINECART, level, id); }

    @Override public Type getMinecartType() { return Type.TNT; }

    @Override protected String dropItem() { return "minecraft:tnt_minecart"; }

    @Override public int getDefaultDisplayBlockState() { return B.defaultState("tnt"); }

    public int getFuse() { return fuse; }

    public boolean isPrimed() { return fuse > -1; }

    /** API 쓰기: 남은 심지를 그대로 정한다(Paper CraftMinecartTNT.setFuseTicks). */
    public void setFuse(int v) { fuse = v; }

    /** API 폭발(Paper CraftMinecartTNT.explode(power)). */
    public void explodeByApi(double power) { explode(power); }

    @Override
    public void tick() {
        super.tick();
        if (fuse > 0) {
            if (y() > level.game().i(org.domi.furnace.server.config.game.GameKeys.TNT_HEIGHT)) {   // Paper fixes.tnt-entity-height-nerf
                discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN);
                return;
            }
            fuse--;
            // addParticle(SMOKE)
        } else if (fuse == 0) {
            explode(vx() * vx() + vz() * vz());
        }
        if (horizontalCollision) {
            double d = vx() * vx() + vz() * vz();
            if (d >= 0.01F) explode(d);
        }
    }

    /** destroy(source): 불·폭발이 아니고 느리면 수레 아이템, 아니면 (아직 안 탔으면) 도화선 + 난수 0~38 틱. */
    @Override
    protected void destroy(Damage source, Targetable attacker) {
        double d = vx() * vx() + vz() * vz();
        if (!ignitesTnt(source) && !(d >= 0.01F)) {
            destroyAsItem(dropItem());
        } else if (fuse < 0) {
            primeFuse();
            fuse = random.nextInt(20) + random.nextInt(20);
        }
    }

    @Override
    protected boolean shouldSourceDestroy(Damage source) { return ignitesTnt(source); }

    /** damageSourceIgnitesTnt: is_fire 또는 is_explosion. */
    private static boolean ignitesTnt(Damage source) { return source.fire() || source.explosion(); }

    /** hurt: 불붙은 투사체가 직접 원인이면 먼저 그 속도²로 터진 뒤 평소 피해(이미 지워졌으면 그대로 true). */
    @Override
    protected boolean hurtByViaBody(Damage source, float amount, Targetable attacker, Entity direct) {
        if (direct instanceof Projectile pr && pr.isOnFire()) {
            explode(attacker, pr.vx() * pr.vx() + pr.vy() * pr.vy() + pr.vz() * pr.vz());
        }
        return hurtBy(source, amount, attacker);
    }

    /** explode(power): 세기 바탕 + 난수 × 1.5 × min(√power, 5) 의 TNT 폭발 뒤 지운다. */
    protected void explode(double power) { explode(null, power); }

    /** explode(damageSource, power): causing 이 폭발 피해의 원인(없으면 이 수레). */
    protected void explode(Targetable causing, double power) {
        double d = Math.sqrt(power);
        if (d > 5.0) d = 5.0;
        var prime = level.gameEvents().explosionPrime(this, (float) (explosionPowerBase + explosionSpeedFactor * random.nextDouble() * 1.5 * d), isIncendiary);
        if (prime == null) {   // Paper: 취소하면 불이 꺼지고 수레는 남는다
            fuse = -1;
            return;
        }
        if (causing != null) level.explode(this, causing, x(), y(), z(), prime.radius(), prime.fire(), level.destroyType("TNT"));
        else level.explode(this, x(), y(), z(), prime.radius(), prime.fire(), level.destroyType("TNT"));
        discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.EXPLODE);
    }

    /** causeFallDamage: 3 이상 떨어지면 (거리/10)² 세기로 터진다. */
    @Override
    public boolean causeFallDamage(double distance, float multiplier, Damage source) {
        if (distance >= 3.0) {
            double d = distance / 10.0;
            explode(d * d);
        }
        return super.causeFallDamage(distance, multiplier, source);
    }

    @Override
    public void activateMinecart(int x, int y, int z, boolean powered) {
        if (powered && fuse < 0) primeFuse();
    }

    /** primeFuse: 80 틱, 엔티티 이벤트 10, 소리. */
    public void primeFuse() {
        fuse = 80;
        broadcastEntityEvent((byte) 10);
        if (!isSilent()) level.playSound(null, x(), y(), z(), "minecraft:entity.tnt.primed", "blocks", 1.0F, 1.0F);
    }

    @Override
    public float blockExplosionResistance(ChunkLevel level, Pos pos, int state, float resistance) {
        return !isPrimed() || !B.isTag(state, "minecraft:rails") && !B.isTag(level.getBlockState(pos.above()), "minecraft:rails") ? resistance : 0.0F;
    }

    @Override
    public boolean shouldBlockExplode(ChunkLevel level, Pos pos, int state, float power) {
        return !isPrimed() || !B.isTag(state, "minecraft:rails") && !B.isTag(level.getBlockState(pos.above()), "minecraft:rails");
    }

    @Override public boolean plainBlockExplosion() { return !isPrimed(); }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("fuse", fuse);
        if (explosionPowerBase != DEFAULT_EXPLOSION_POWER_BASE) tag.putFloat("explosion_power", explosionPowerBase);
        if (explosionSpeedFactor != 1.0F) tag.putFloat("explosion_speed_factor", explosionSpeedFactor);
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        if (tag.containsNumber("fuse")) fuse = tag.getIntOr0("fuse");
        if (tag.containsNumber("explosion_power")) explosionPowerBase = Math.clamp(tag.getFloat("explosion_power"), 0.0F, 128.0F);
        if (tag.containsNumber("explosion_speed_factor")) explosionSpeedFactor = Math.clamp(tag.getFloat("explosion_speed_factor"), 0.0F, 128.0F);
    }
}
