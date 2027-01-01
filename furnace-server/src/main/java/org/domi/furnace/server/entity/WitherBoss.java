// 바닐라 WitherBoss: 위더. 소환 직후 220틱 동안 무적으로 커지다 폭발(7)하고, 이후 머리 셋(가운데는 주 대상, 양옆은 근처의 다른 대상)에서 위더 해골을 쏜다.
// 체력이 절반 이하면 화살·해골에 면역이고 블록을 부수며 돌진한다. 죽으면 네더 스타를 남긴다. 보스 바는 보는 플레이어에게 보낸다.
// TODO: 소환 틀(WitherSkullBlock.checkSpawn), 블록을 못 부수는 머리 회전 애니메이션은 클라이언트가 계산한다.
package org.domi.furnace.server.entity;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.attribute.AttributeMap;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.effect.MobEffectInstance;
import org.domi.furnace.server.entity.ai.Goal;
import org.domi.furnace.server.entity.ai.control.FlyingMoveControl;
import org.domi.furnace.server.entity.ai.goal.*;
import org.domi.furnace.server.entity.ai.navigation.FlyingPathNavigation;
import org.domi.furnace.server.entity.ai.navigation.PathNavigation;
import org.domi.furnace.server.entity.ai.targeting.TargetingConditions;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.boss.wither.WitherBoss")
public class WitherBoss extends Monster implements RangedAttackMob {
    public static final int DATA_TARGET_A = EntityDataIds.WitherBoss_DATA_TARGET_A, DATA_TARGET_B = EntityDataIds.WitherBoss_DATA_TARGET_B, DATA_TARGET_C = EntityDataIds.WitherBoss_DATA_TARGET_C, DATA_ID_INV = EntityDataIds.WitherBoss_DATA_ID_INV;
    private static final int[] TARGET_IDS = {DATA_TARGET_A, DATA_TARGET_B, DATA_TARGET_C};
    private static final int INVULNERABLE_TICKS = 220;
    private static final java.util.function.Predicate<Targetable> LIVING_SELECTOR =
            t -> !(t instanceof Entity e && e.type().is("minecraft:wither_friends")) && !(t instanceof ArmorStand) && t.canBeSeenAsEnemy();   // ArmorStand.attackable 은 거짓
    private static final TargetingConditions TARGETING_CONDITIONS = TargetingConditions.forCombat().range(20.0).selector(LIVING_SELECTOR);

    private final int[] nextHeadUpdate = new int[2];
    private final int[] idleHeadUpdates = new int[2];
    private int destroyBlocksTick;
    /** 옆 머리 둘의 각도(클라이언트는 스스로 계산한다 — 서버 값은 getHeadXRot·getHeadYRot 를 읽는 플러그인 몫). */
    private final float[] xRotHeads = new float[2], yRotHeads = new float[2], xRotOHeads = new float[2], yRotOHeads = new float[2];
    /** bossEvent: 보라·통짜 막대, 화면 어둡게(이름은 만들 때의 getDisplayName). */
    private final org.domi.furnace.server.bossbar.ServerBossEvent bossEvent;

    public WitherBoss(ChunkLevel level, int id) {
        super(EntityType.WITHER, level, id);
        bossEvent = new org.domi.furnace.server.bossbar.ServerBossEvent(displayName(), 5, 0);   // PURPLE, PROGRESS
        bossEvent.setFlags(org.domi.furnace.server.bossbar.ServerBossEvent.FLAG_DARKEN_SCREEN);
        moveControl = new FlyingMoveControl(this, 10, false);
        setHealth(maxHealth());
        xpReward = 50;
    }

    @Override
    protected PathNavigation createNavigation(ChunkLevel level) {
        FlyingPathNavigation nav = new FlyingPathNavigation(this, level);
        nav.setCanOpenDoors(false);
        nav.setCanFloat(true);
        nav.setCanPassDoors(true);
        return nav;
    }

    @Override
    protected void createAttributes(AttributeMap map) {
        super.createAttributes(map);
        map.add(Attribute.MAX_HEALTH, 300.0).add(Attribute.MOVEMENT_SPEED, 0.6F).add(Attribute.FLYING_SPEED, 0.6F)
                .add(Attribute.FOLLOW_RANGE, 40.0).add(Attribute.ARMOR, 4.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new WitherDoNothingGoal());
        goalSelector.addGoal(2, new RangedAttackGoal(this, 1.0, 40, 20.0F));
        goalSelector.addGoal(5, new WaterAvoidingRandomFlyingGoal(this, 1.0));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, 8.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal(this, LivingEntity.class, 0, false, false, LIVING_SELECTOR));
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        for (int id : TARGET_IDS) entityData.define(id, SetEntityData.SERIALIZER_INT, 0);
        entityData.define(DATA_ID_INV, SetEntityData.SERIALIZER_INT, 0);
    }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Invul", getInvulnerableTicks());
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        setInvulnerableTicks(tag.getIntOr0("Invul"));
    }

    @Override public String getAmbientSound() { return "entity.wither.ambient"; }

    @Override protected String getHurtSound(Damage source) { return "entity.wither.hurt"; }

    @Override protected String getDeathSound() { return "entity.wither.death"; }

    /** Paper WitherBoss.canPortal(기본 거짓): API setCanTravelThroughPortals. */
    private boolean canPortal;

    public void setCanTravelThroughPortals(boolean v) { canPortal = v; }

    @Override public boolean canUsePortal(boolean allowPassengers) { return canPortal; }

    public int getInvulnerableTicks() { return (Integer) entityData.get(DATA_ID_INV); }

    public void setInvulnerableTicks(int t) { entityData.set(DATA_ID_INV, t); }

    public int getAlternativeTarget(int head) { return (Integer) entityData.get(TARGET_IDS[head]); }

    public void setAlternativeTarget(int head, int id) { entityData.set(TARGET_IDS[head], id); }

    /** 체력이 절반 이하인가(isPowered). */
    public boolean isPowered() { return health() <= maxHealth() / 2.0F; }

    /** makeInvulnerable: 소환 직후 상태. */
    public void makeInvulnerable() {
        setInvulnerableTicks(INVULNERABLE_TICKS);
        broadcastBossProgress(0.0F);
        setHealth(maxHealth() / 3.0F);
    }

    // ------------------------------------------------------------------ 보스 바

    public org.domi.furnace.server.bossbar.ServerBossEvent bossEvent() { return bossEvent; }

    /** WitherBoss.setCustomName·readAdditionalSaveData: 보스 바 이름도 바꾼다. */
    @Override
    protected void onCustomNameChanged() { bossEvent.setName(displayName()); }

    @Override
    public void onStartSeenBy(Player p) { bossEvent.addPlayer(p); }

    @Override
    public void onStopSeenBy(Player p) { bossEvent.removePlayer(p); }

    private void broadcastBossProgress(float progress) { bossEvent.setProgress(progress); }

    // ------------------------------------------------------------------ 움직임·AI

    /** aiStep 의 옆 머리 돌리기: 그 머리의 표적을 틱마다 위아래 40도·좌우 10도까지 따라가고, 표적이 없으면 몸 방향으로 돌아온다. */
    private void turnHeads() {
        for (int i = 0; i < 2; i++) {
            yRotOHeads[i] = yRotHeads[i];
            xRotOHeads[i] = xRotHeads[i];
        }
        for (int i = 0; i < 2; i++) {
            int id = getAlternativeTarget(i + 1);
            Targetable t = id > 0 ? byId(id) : null;
            if (t == null) {
                yRotHeads[i] = rotlerp(yRotHeads[i], yBodyRot, 10.0F);
                continue;
            }
            double dx = t.x() - headX(i + 1), dy = t.eyeY() - headY(i + 1), dz = t.z() - headZ(i + 1);
            double flat = Math.sqrt(dx * dx + dz * dz);
            float yaw = (float) (org.domi.furnace.server.entity.ai.control.Mth.atan2(dz, dx) * (180.0F / (float) Math.PI)) - 90.0F;
            float pitch = (float) -(org.domi.furnace.server.entity.ai.control.Mth.atan2(dy, flat) * (180.0F / (float) Math.PI));
            xRotHeads[i] = rotlerp(xRotHeads[i], pitch, 40.0F);
            yRotHeads[i] = rotlerp(yRotHeads[i], yaw, 10.0F);
        }
    }

    private static float rotlerp(float from, float to, float max) {
        return from + Math.clamp(org.domi.furnace.server.entity.ai.control.Mth.wrapDegrees(to - from), -max, max);
    }

    private double headX(int i) {
        if (i <= 0) return x();
        float a = (yBodyRot + 180 * (i - 1)) * (float) (Math.PI / 180.0);
        return x() + org.domi.furnace.server.entity.ai.control.Mth.cos(a) * 1.3 * scale();
    }

    private double headY(int i) { return y() + (i <= 0 ? 3.0F : 2.2F) * scale(); }

    /** 바닐라 getScale: 크기 속성(머리 자리가 함께 커진다). */
    private float scale() { return (float) attributeValue(Attribute.SCALE); }

    private double headZ(int i) {
        if (i <= 0) return z();
        float a = (yBodyRot + 180 * (i - 1)) * (float) (Math.PI / 180.0);
        return z() + org.domi.furnace.server.entity.ai.control.Mth.sin(a) * 1.3 * scale();
    }

    @Override
    protected void aiStep() {
        double mx = vx(), my = vy() * 0.6, mz = vz();
        if (getAlternativeTarget(0) > 0) {
            Targetable t = byId(getAlternativeTarget(0));
            if (t != null) {
                if (y() < t.y() || !isPowered() && y() < t.y() + 5.0) {
                    my = Math.max(0.0, my);
                    my += 0.3 - my * 0.6F;
                }
                double dx = t.x() - x(), dz = t.z() - z();
                if (dx * dx + dz * dz > 9.0) {
                    double len = Math.sqrt(dx * dx + dz * dz);
                    mx += dx / len * 0.3 - mx * 0.6;
                    mz += dz / len * 0.3 - mz * 0.6;
                }
            }
        }
        setDeltaMovement(mx, my, mz);
        if (mx * mx + my * my + mz * mz > 0.05) setYRot((float) (org.domi.furnace.server.entity.ai.control.Mth.atan2(mz, mx) * (180.0F / (float) Math.PI)) - 90.0F);
        super.aiStep();
        turnHeads();
        // 머리 위치 입자는 클라이언트 몫이지만 엔티티 난수는 같은 수만큼 쓴다(가우시안 3 + 조건부)
        boolean powered = isPowered();
        for (int i = 0; i < 3; i++) {
            random.nextGaussian();
            random.nextGaussian();
            random.nextGaussian();
            if (powered && level.random().nextInt(4) == 0) {
                random.nextGaussian();
                random.nextGaussian();
                random.nextGaussian();
            }
        }
        if (getInvulnerableTicks() > 0) {
            for (int i = 0; i < 3; i++) {
                random.nextGaussian();
                random.nextFloat();
                random.nextGaussian();
            }
        }
    }

    @Override
    protected void customServerAiStep() {
        if (getInvulnerableTicks() > 0) {
            int i = getInvulnerableTicks() - 1;
            broadcastBossProgress(1.0F - i / 220.0F);
            if (i <= 0) {
                var prime = level.gameEvents().explosionPrime(this, 7.0F, false);   // Paper: 취소해도 소리·탄생은 그대로
                if (prime != null) level.explode(this, x(), y() + bbHeight() * 0.85F, z(), prime.radius(), prime.fire(), level.destroyType("MOB"));
                if (!isSilent()) level.globalLevelEvent(1023, blockPosition(), 0);
            }
            setInvulnerableTicks(i);
            if (tickCount % 10 == 0) heal(10.0F, org.domi.furnace.api.event.entity.EntityRegainHealthEvent.RegainReason.WITHER_SPAWN);
        } else {
            super.customServerAiStep();
            for (int i = 1; i < 3; i++) {
                if (tickCount >= nextHeadUpdate[i - 1]) {
                    nextHeadUpdate[i - 1] = tickCount + 10 + random.nextInt(10);
                    int diff = level.difficulty();
                    if ((diff == 2 || diff == 3) && idleHeadUpdates[i - 1]++ > 15) {
                        double tx = nextDouble(x() - 10.0, x() + 10.0), ty = nextDouble(y() - 5.0, y() + 5.0), tz = nextDouble(z() - 10.0, z() + 10.0);
                        performRangedAttack(i + 1, tx, ty, tz, true);
                        idleHeadUpdates[i - 1] = 0;
                    }
                    int id = getAlternativeTarget(i);
                    if (id > 0) {
                        Targetable t = byId(id);
                        if (t != null && canAttackType(t) && t.isAlive() && distSqr(t) <= 900.0 && hasLineOfSight(t)) {
                            performRangedAttack(i + 1, t);
                            nextHeadUpdate[i - 1] = tickCount + 40 + random.nextInt(20);
                            idleHeadUpdates[i - 1] = 0;
                        } else {
                            setAlternativeTarget(i, 0);
                        }
                    } else {
                        List<Targetable> list = new ArrayList<>();
                        AABB box = boundingBox().inflate(20.0, 8.0, 20.0);
                        for (Entity e : level.getEntitiesOfType(LivingEntity.class, box, en -> en != this)) {
                            if (TARGETING_CONDITIONS.test(this, (LivingEntity) e)) list.add((LivingEntity) e);
                        }
                        level.forEachPlayerIn(box, p -> { if (TARGETING_CONDITIONS.test(this, p)) list.add(p); });
                        if (!list.isEmpty()) setAlternativeTarget(i, list.get(random.nextInt(list.size())).id());
                    }
                }
            }
            Targetable target = getTarget();
            setAlternativeTarget(0, target != null ? target.id() : 0);
            if (destroyBlocksTick > 0) {
                destroyBlocksTick--;
                if (destroyBlocksTick == 0 && level.gameRule("mobGriefing")) {
                    boolean any = false;
                    int j = (int) Math.floor(bbWidth() / 2.0F + 1.0F), k = (int) Math.floor(bbHeight());
                    int bx = (int) Math.floor(x()), by = (int) Math.floor(y()), bz = (int) Math.floor(z());
                    for (int px = bx - j; px <= bx + j; px++) {
                        for (int py = by; py <= by + k; py++) {
                            for (int pz = bz - j; pz <= bz + j; pz++) {
                                Pos pos = new Pos(px, py, pz);
                                int s = level.getBlockState(pos);
                                // CraftBukkit(+Paper 새 상태): EntityChangeBlockEvent 를 막은 칸은 건너뛴다
                                if (canDestroy(s) && org.domi.furnace.server.block.B.entityChange(level, this, pos, org.domi.furnace.server.block.B.fluidLeftover(s))) {
                                    any = level.destroyBlock(pos, true) || any;
                                }
                            }
                        }
                    }
                    if (any) level.levelEvent(null, 1022, blockPosition(), 0);
                }
            }
            if (tickCount % 20 == 0) heal(1.0F, org.domi.furnace.api.event.entity.EntityRegainHealthEvent.RegainReason.REGEN);
            broadcastBossProgress(health() / maxHealth());
        }
    }

    public static boolean canDestroy(int state) { return !B.isAir(state) && !B.isTag(state, "minecraft:wither_immune"); }

    private double distSqr(Targetable t) {
        double dx = t.x() - x(), dy = t.y() - y(), dz = t.z() - z();
        return dx * dx + dy * dy + dz * dz;
    }

    private Targetable byId(int id) {
        Entity e = level.entities().get(id);
        if (e instanceof Targetable t) return t;
        Targetable[] found = {null};
        level.forEachPlayer(p -> { if (p.id() == id) found[0] = p; });
        return found[0];
    }

    // ------------------------------------------------------------------ 공격

    @Override
    public void performRangedAttack(Targetable target, float power) { performRangedAttack(0, target); }

    /** Mth.nextDouble(random, min, max). */
    private double nextDouble(double min, double max) { return random.nextDouble() * (max - min) + min; }

    private void performRangedAttack(int head, Targetable target) {
        performRangedAttack(head, target.x(), target.y() + EntityTarget.eyeHeight(target) * 0.5, target.z(), head == 0 && random.nextFloat() < 0.001F);
    }

    private void performRangedAttack(int head, double tx, double ty, double tz, boolean dangerous) {
        if (!isSilent()) level.levelEvent(null, 1024, blockPosition(), 0);
        double hx = headX(head), hy = headY(head), hz = headZ(head);
        WitherSkull skull = new WitherSkull(level, level.nextEntityId());
        skull.launchFrom(this, tx - hx, ty - hy, tz - hz);
        skull.setOwner(this);
        if (dangerous) skull.setDangerous(true);
        skull.setPos(hx, hy, hz);
        level.addFreshEntity(skull);
    }

    // ------------------------------------------------------------------ 피해·죽음

    @Override
    protected boolean hurtByBody(Damage source, float amount, Targetable attacker) {
        if (isInvulnerableTo(source, attacker)) return false;
        if (source.type().equals("drown") || attacker instanceof WitherBoss) return false;
        if (getInvulnerableTicks() > 0 && !source.bypassesInvulnerability()) return false;
        if (isPowered()) {
            Entity direct = directCause();
            if (direct instanceof AbstractArrow || direct instanceof WindCharge) return false;   // 화살·삼지창과 플레이어 돌풍구(브리즈 것은 아님)
        }
        if (attacker instanceof Entity e && e.type().is("minecraft:wither_friends")) return false;
        if (destroyBlocksTick <= 0) destroyBlocksTick = 20;
        for (int i = 0; i < idleHeadUpdates.length; i++) idleHeadUpdates[i] += 3;
        return super.hurtByBody(source, amount, attacker);
    }

    @Override
    protected void dropCustomDeathLoot(Damage source, boolean byPlayer) {
        super.dropCustomDeathLoot(source, byPlayer);
        ItemEntity star = spawnAtLocation(new ItemStack(org.domi.furnace.server.item.ItemContext.id("minecraft:item", "minecraft:nether_star"), 1));
        if (star != null) star.setExtendedLifetime();
    }

    /** WitherBoss.checkDespawn: 평화로움이면 사라지고, 아니면 무행동 시간만 0 으로(거리로 사라지지 않는다). */
    @Override
    public void checkDespawn() {
        if (level.difficulty() == 0 && shouldDespawnInPeaceful()) discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN);
        else noActionTime = 0;
    }

    @Override public boolean removeWhenFarAway(double distSqr) { return false; }

    @Override
    public boolean canBeAffected(MobEffectInstance i) {
        return (i.effect() != MobEffect.WITHER || !level.game().bool(org.domi.furnace.server.config.game.GameKeys.WITHER_WITHER_IMMUNE)) && super.canBeAffected(i);
    }

    @Override public boolean fireImmune() { return true; }

    private final class WitherDoNothingGoal extends Goal {
        WitherDoNothingGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP, Flag.LOOK)); }

        @Override public boolean canUse() { return getInvulnerableTicks() > 0; }
    }

    @Override public boolean canRide(Rider vehicle) { return false; }

    /** 효과를 받지 않는다. */
    @Override
    public boolean addEffect(org.domi.furnace.server.effect.MobEffectInstance incoming, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause cause, boolean fireEvent) { return false; }

    @Override public void makeStuckInBlock(double mx, double my, double mz) {}
}
