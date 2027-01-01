// API EntityState: 서버 엔티티를 직접 잡고 소유 region 스레드에서만 다룬다(MobAiImpl 과 같은 얇은 포장 — 필요할 때마다 만든다).
// 호출마다 소유 스레드인지 확인한다. 옛 동기 작업의 빌림 구간이면 그 엔티티의 region 을 빌린다(RegionBorrow.claimEntity).
// 쓰기는 바닐라 setter 그대로라 데이터 동기화 값이 바뀌면 추적기가 다음 갱신에 보는 플레이어에게 보낸다.
package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.domi.furnace.api.concurrent.ThreadOwnershipException;
import org.domi.furnace.api.entity.MobEffect;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.effect.MobEffectInstance;
import org.domi.furnace.server.entity.ArmorStand;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.LivingEntity;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.Rider;
import org.domi.furnace.server.world.ChunkPos;
import org.domi.furnace.server.world.Region;
import org.domi.furnace.server.world.World;

class EntityStateImpl implements org.domi.furnace.api.entity.EntityState {

    final PluginHost host;
    final Entity e;

    EntityStateImpl(PluginHost host, Entity e) {
        this.host = host;
        this.e = e;
    }

    /** 종류에 맞는 손잡이. */
    static EntityStateImpl of(PluginHost host, Entity e) {
        if (e instanceof ArmorStand a) return new Stand(host, a);
        if (e instanceof org.domi.furnace.server.entity.Mob m) return new MobImpl(host, m);
        if (e instanceof LivingEntity le) return new Living(host, le);
        if (e instanceof org.domi.furnace.server.entity.AbstractHurtingProjectile p) return new Hurting(host, p);
        if (e instanceof org.domi.furnace.server.entity.Projectile p) return new Proj(host, p);
        if (e instanceof org.domi.furnace.server.entity.PrimedTnt t) return new Tnt(host, t);
        if (e instanceof org.domi.furnace.server.entity.ExperienceOrb o) return new Orb(host, o);
        if (e instanceof org.domi.furnace.server.entity.AreaEffectCloud c) return new Cloud(host, c);
        if (e instanceof org.domi.furnace.server.entity.EvokerFangs f) return new Fangs(host, f);
        if (e instanceof org.domi.furnace.server.entity.LightningBolt b) return new Bolt(host, b);
        if (e instanceof org.domi.furnace.server.entity.ItemEntity || e instanceof org.domi.furnace.server.entity.FallingBlockEntity || e instanceof org.domi.furnace.server.entity.EndCrystal || e instanceof org.domi.furnace.server.entity.EyeOfEnder || e instanceof org.domi.furnace.server.entity.HangingEntity || e instanceof org.domi.furnace.server.entity.OminousItemSpawner) return new Obj(host, e);
        if (e instanceof org.domi.furnace.server.entity.Display || e instanceof org.domi.furnace.server.entity.Interaction) return new Disp(host, e);
        if (e instanceof org.domi.furnace.server.entity.Boat || e instanceof org.domi.furnace.server.entity.AbstractMinecart) return new Vehicle(host, e);
        return new EntityStateImpl(host, e);
    }

    final void check() {
        if (!org.domi.furnace.server.world.RegionBorrow.claimEntity(e) && !e.level().isOwnerThread()) {
            throw new ThreadOwnershipException("EntityState(" + e.uuid() + ") can only be used from the region thread that owns the entity (current thread: "
                    + Thread.currentThread().getName() + ") - use Entity.editState");
        }
    }

    /** 쓰기: 사라진 엔티티는 건드리지 않는다. */
    final boolean writable() {
        check();
        return !e.isRemoved();
    }

    @Override
    public UUID uniqueId() { return e.uuid(); }

    @Override
    public String type() { return Causes.typeKey(e); }

    @Override
    public boolean isValid() {
        check();
        return !e.isRemoved() && !e.spawnPending;
    }

    @Override
    public boolean isSpawning() {
        check();
        return e.spawnPending && !e.isRemoved();
    }

    @Override
    public void remove() {
        if (!writable()) return;
        e.pluginRemoved = true;
        e.discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.PLUGIN);
    }

    @Override
    public org.domi.furnace.api.world.Location location() {
        check();
        return new org.domi.furnace.api.world.Location(e.dimensionKey(), e.x(), e.y(), e.z(), e.yRot(), e.xRot());
    }

    @Override
    public float headYaw() {
        check();
        return e instanceof org.domi.furnace.server.entity.LivingEntity le ? le.yHeadRot() : e.yRot();
    }

    @Override
    public Text customName() {
        check();
        return e.hasCustomName() ? e.getCustomName() : null;
    }

    @Override
    public void setCustomName(Text name) {
        if (writable()) e.setCustomName(name);
    }

    @Override
    public org.domi.furnace.api.world.Aabb boundingBox() {
        check();
        return ApiBoxes.of(e.boundingBox());
    }

    @Override
    public boolean isCustomNameVisible() {
        check();
        return e.isCustomNameVisible();
    }

    @Override
    public void setCustomNameVisible(boolean visible) {
        if (writable()) e.setCustomNameVisible(visible);
    }

    @Override
    public boolean isSilent() {
        check();
        return e.isSilent();
    }

    @Override
    public void setSilent(boolean silent) {
        if (writable()) e.setSilent(silent);
    }

    @Override
    public boolean isNoGravity() {
        check();
        return e.isNoGravity();
    }

    @Override
    public void setNoGravity(boolean noGravity) {
        if (writable()) e.setNoGravity(noGravity);
    }

    @Override
    public boolean isInvulnerable() {
        check();
        return e.isInvulnerable();
    }

    @Override
    public void setInvulnerable(boolean invulnerable) {
        if (writable()) e.setInvulnerable(invulnerable);
    }

    @Override
    public boolean hasGlowingTag() {
        check();
        return e.hasGlowingTag();
    }

    @Override
    public void setGlowingTag(boolean glowing) {
        if (writable()) e.setGlowingTag(glowing);
    }

    @Override
    public void playEntityEvent(byte event) { if (writable()) e.broadcastEntityEvent(event); }

    @Override
    public boolean collidesAt(double x, double y, double z) {
        check();
        double hw = e.bbWidth() / 2.0;   // EntityDimensions.makeBoundingBox
        return e.level() != null && !e.level().noCollision(e, new org.domi.furnace.server.entity.AABB(x - hw, y, z - hw, x + hw, y + e.bbHeight(), z + hw));
    }

    @Override
    public boolean collidesIn(org.domi.furnace.api.world.Aabb b) {
        check();
        return e.level() != null && !e.level().noCollision(e, new org.domi.furnace.server.entity.AABB(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()));
    }

    @Override
    public String swimSound() { check(); return e.swimSounds()[0]; }

    @Override
    public String swimSplashSound() { check(); return e.swimSounds()[1]; }

    @Override
    public String swimHighSpeedSplashSound() { check(); return e.swimSounds()[2]; }

    @Override
    public org.domi.furnace.api.text.Text teamDisplayName() { check(); return e.displayName(); }

    /** 바닐라 LivingEntity.take: 지워지지 않은 아이템·화살·경험치 구슬만. */
    @Override
    public void playTakenBy(int takerId, int amount) {
        if (!writable() || e.tracker == null) return;
        if (e instanceof org.domi.furnace.server.entity.ItemEntity || e instanceof org.domi.furnace.server.entity.AbstractArrow
                || e instanceof org.domi.furnace.server.entity.ExperienceOrb)
            e.tracker.broadcast(new org.domi.furnace.server.net.protocol.play.TakeItemEntity(e.id(), takerId, amount));
    }

    @Override
    public boolean isInvisible() {
        check();
        return e.isInvisible();
    }

    @Override
    public boolean noPhysics() {
        check();
        return e.noPhysics;
    }

    @Override
    public void setNoPhysics(boolean noPhysics) {
        if (writable()) e.noPhysics = noPhysics;
    }

    @Override
    public boolean alwaysTickActive() {
        check();
        return e.pluginAlwaysActive;
    }

    @Override
    public void setAlwaysTickActive(boolean alwaysActive) {
        if (writable()) e.pluginAlwaysActive = alwaysActive;
    }

    @Override
    public int trackingRange() {
        check();
        return e.pluginTrackingRange;
    }

    @Override
    public void setTrackingRange(int blocks) {
        if (blocks < -1) throw new IllegalArgumentException("tracking range: " + blocks);
        if (writable()) e.level().setTrackingRange(e, blocks);
    }

    @Override
    public int trackingInterval() {
        check();
        return e.pluginTrackingInterval;
    }

    @Override
    public void setTrackingInterval(int ticks) {
        if (ticks < 0) throw new IllegalArgumentException("tracking interval: " + ticks);
        if (writable()) e.level().setTrackingInterval(e, ticks);
    }

    @Override
    public org.domi.furnace.api.entity.Pose pose() {
        check();
        return org.domi.furnace.api.entity.Pose.byId(e.getPose());
    }

    @Override
    public void setPose(org.domi.furnace.api.entity.Pose pose, boolean fixed) {
        if (!writable()) return;
        // Paper CraftEntity#setPose(pose, fixed)
        e.fixedPose = false;
        e.setPose(pose == null ? org.domi.furnace.api.entity.Pose.STANDING.id() : pose.id());
        e.fixedPose = fixed;
    }

    @Override
    public boolean fixedPose() {
        check();
        return e.fixedPose;
    }

    // ------------------------------------------------------------------ 탑승

    static org.domi.furnace.api.entity.Entity handle(PluginHost host, Rider r) {
        return r instanceof Player p ? host.player(p) : EntityHandle.of(host, (Entity) r);
    }

    @Override
    public List<org.domi.furnace.api.entity.Entity> passengers() {
        check();
        List<org.domi.furnace.api.entity.Entity> out = new ArrayList<>();
        for (Rider r : e.passengers()) out.add(handle(host, r));
        return out;
    }

    @Override
    public Optional<org.domi.furnace.api.entity.Entity> vehicle() {
        check();
        Rider v = e.vehicle();
        return v == null ? Optional.empty() : Optional.of(handle(host, v));
    }

    /**
     * API 핸들 → 지금 살아 있는 서버 승객(사라졌으면 null). 이 스레드가 승객을 가진 region 의 주인이어야 한다 — 빌림 구간(전역 스레드의 옛 동기 작업·틱 중인
     * region)이면 다른 region 이라도 빌려서 된다(태운 뒤 탈것의 region 으로 옮겨진다).
     */
    static Rider rider(PluginHost host, org.domi.furnace.api.entity.Entity h) {
        java.util.Objects.requireNonNull(h, "passenger");
        if (h instanceof PlayerHandle ph) {
            Player p = ph.handle();
            if (p.isDisconnected()) return null;
            if (!ownsPlayer(host, p)) throw new ThreadOwnershipException("passenger " + p.name() + " must be in the same region as this entity");
            return p;
        }
        if (h instanceof EntityHandle eh) {
            if (!(eh.tasks().owner() instanceof Entity pe) || pe.isRemoved()) return null;
            if (!org.domi.furnace.server.world.RegionBorrow.claimEntity(pe) && !pe.level().isOwnerThread()) {
                throw new ThreadOwnershipException("passenger " + pe.uuid() + " must be in the same region as this entity");
            }
            return pe;
        }
        throw ChunkInternalsImpl.ForeignEntity.reject(h, "not an entity handle created by Furnace");
    }

    /** 이 스레드가 p 를 가진 region 의 주인인가(빌림 구간이면 빌려서라도). 아직 region 틱을 받지 않은(접속 이벤트 안) 플레이어는 선 자리의 region 으로 본다. */
    static boolean ownsPlayer(PluginHost host, Player p) {
        if (org.domi.furnace.server.world.RegionBorrow.claim(() -> p.ownerRegion) && p.isOnOwnerThread()) return true;
        World w = host.core().world(p.dimensionKey());
        ChunkPos cp = ChunkPos.ofBlock(p.x(), p.z());
        Region r = w == null ? null : w.regionizer().ownerOf(cp.x(), cp.z());
        return r != null && r.isOwnerThread();
    }

    @Override
    public boolean addPassenger(org.domi.furnace.api.entity.Entity passenger) {
        if (!writable()) return false;
        Rider r = rider(host, passenger);
        if (r == null || r == e) return false;
        return r.startRiding(e, true);
    }

    @Override
    public boolean removePassenger(org.domi.furnace.api.entity.Entity passenger) {
        if (!writable()) return false;
        Rider r = rider(host, passenger);
        if (r == null || r.vehicle() != e) return false;
        org.domi.furnace.server.entity.Entity.dismount(r, org.domi.furnace.api.event.entity.DismountReason.PLUGIN);
        return true;
    }

    @Override
    public boolean ejectPassengers() {
        if (!writable() || !e.isVehicle()) return false;
        e.ejectPassengers(org.domi.furnace.api.event.entity.DismountReason.PLUGIN);
        return true;
    }

    @Override
    public boolean leaveVehicle() {
        if (!writable() || e.vehicle() == null) return false;
        org.domi.furnace.server.entity.Entity.dismount(e, org.domi.furnace.api.event.entity.DismountReason.PLUGIN);
        return true;
    }

    /** 살아 있는 엔티티: 상태 효과·밀림. */
    @Override
    public int fireTicks() {
        check();
        return e.remainingFireTicks();
    }

    @Override
    public void setFireTicks(int ticks) {
        if (writable()) e.setRemainingFireTicks(ticks);
    }

    @Override
    public java.util.Set<String> tags() {
        check();
        return new java.util.LinkedHashSet<>(e.getTags());   // HashSet 순서 그대로
    }

    @Override
    public boolean addTag(String tag) { return writable() && e.addTag(tag); }

    @Override
    public boolean removeTag(String tag) { return writable() && e.removeTag(tag); }

    // ------------------------------------------------------------------ 바닐라·Paper 엔티티 값

    @Override
    public boolean onGround() { check(); return e.onGround(); }

    @Override
    public boolean inWater() { check(); return e.isInWater(); }

    @Override
    public boolean inRain() { check(); return e.isInRain(); }

    @Override
    public boolean inBubbleColumn() { check(); return e.isInBubbleColumn(); }

    @Override
    public boolean inLava() { check(); return e.isInLava(); }

    @Override
    public boolean underWater() { check(); return e.isUnderWater(); }

    @Override
    public boolean inPowderSnow() { check(); return e.isInPowderSnow() || e.wasInPowderSnow(); }

    @Override
    public int ticksLived() { check(); return e.tickCount; }

    @Override
    public void setTicksLived(int ticks) { if (writable()) e.tickCount = ticks; }

    @Override
    public float fallDistance() { check(); return e.fallDistance; }

    @Override
    public void setFallDistance(float distance) { if (writable()) e.fallDistance = distance; }

    @Override
    public int portalCooldown() { check(); return e.portalCooldown; }

    @Override
    public void setPortalCooldown(int ticks) { if (writable()) e.portalCooldown = ticks; }

    @Override
    public int ticksFrozen() { check(); return e.getTicksFrozen(); }

    @Override
    public void setTicksFrozen(int ticks) { if (writable()) e.setTicksFrozen(ticks); }

    @Override
    public String entitySpawnReason() { check(); return e.spawnReason(); }

    @Override
    public double[] spawnOrigin() { check(); return e.spawnOrigin(); }

    @Override
    public java.util.UUID spawnOriginWorld() { check(); return e.spawnOriginWorld(); }

    @Override
    public boolean freezeLocked() { check(); return e.freezeLocked; }

    @Override
    public void setFreezeLocked(boolean locked) { if (writable()) e.freezeLocked = locked; }

    /** 바닐라 Entity.getFireImmuneTicks = 1(플레이어만 20). */
    @Override
    public int fireImmuneTicks() { check(); return 1; }

    @Override
    public boolean visualFire() { check(); return e.hasVisualFire(); }

    @Override
    public void setVisualFire(boolean fire) { if (writable()) e.setHasVisualFire(fire); }

    @Override
    public void setInvisible(boolean invisible) { if (writable()) e.setInvisibleFixed(invisible); }

    @Override
    public boolean persistent() { check(); return e.persist; }

    @Override
    public void setPersistent(boolean persistent) { if (writable()) e.persist = persistent; }

    @Override
    public float bbWidth() { check(); return e.bbWidth(); }

    @Override
    public float bbHeight() { check(); return e.bbHeight(); }

    /** Paper setRotation: setYRot·setXRot, 지난 방향도 같게, 머리 방향(생물만 — 바닐라 Entity.setYHeadRot 은 빈 몸통). */
    @Override
    public void setRotation(float yaw, float pitch) {
        if (!writable()) return;
        e.setYRot(yaw);
        e.setXRot(pitch);
        e.yRotO = yaw;
        e.xRotO = pitch;
        if (e instanceof LivingEntity le) le.setYHeadRot(yaw);
    }

    /** 바닐라 getMotionDirection: 수레는 자기 규칙, 걸린 엔티티는 붙은 방향(getDirection 재정의), 나머지는 몸 방향. */
    @Override
    public int motionDirection() {
        check();
        if (e instanceof org.domi.furnace.server.entity.AbstractMinecart m) return m.getMotionDirection();
        if (e instanceof org.domi.furnace.server.entity.HangingEntity h) return h.direction();
        return org.domi.furnace.server.block.Dir.fromYRot(e.yRot());
    }

    @Override
    public void setSneaking(boolean sneaking) { if (writable()) e.setShiftKeyDown(sneaking); }

    @Override
    public boolean sneaking() { check(); return e.isShiftKeyDown(); }

    @Override
    public boolean ignoresPistonPush() { check(); return e.ignoresPistonPush(); }

    static class Living extends EntityStateImpl implements org.domi.furnace.api.entity.LivingEntityState {

        final LivingEntity le;

        Living(PluginHost host, LivingEntity le) {
            super(host, le);
            this.le = le;
        }

        // ---- 바닐라·Paper 생물 값

        @Override
        public int air() { check(); return le.getAirSupply(); }

        @Override
        public void setAir(int ticks) { if (writable()) le.setAirSupply(ticks); }

        @Override
        public void knockback(double strength, double x, double z) { if (writable()) le.knockback(strength, x, z); }

        @Override
        public int maxAir() { check(); return le.maxAirSupplyNow(); }

        @Override
        public void setMaxAir(int ticks) { if (writable()) le.maxAirTicks = ticks; }

        @Override
        public int noDamageTicks() { check(); return le.invulnerableTime; }

        @Override
        public void setNoDamageTicks(int ticks) { if (writable()) le.invulnerableTime = ticks; }

        @Override
        public int maxNoDamageTicks() { check(); return le.invulnerableDuration; }

        @Override
        public void setMaxNoDamageTicks(int ticks) { if (writable()) le.invulnerableDuration = ticks; }

        @Override
        public float lastDamage() { check(); return le.lastHurt(); }

        @Override
        public void setLastDamage(float damage) { if (writable()) le.setLastHurt(damage); }

        @Override
        public java.util.Optional<java.util.UUID> killer() {
            check();
            var p = le.lastHurtByPlayer();
            return p == null ? java.util.Optional.empty() : java.util.Optional.of(p.uuid());
        }

        @Override
        public void setKiller(java.util.UUID player) {
            if (!writable()) return;
            le.setKillerPlayer(player == null ? null : host.core().playerByUuid(player));
        }

        @Override
        public boolean gliding() { check(); return le.isFallFlyingFlag(); }

        @Override
        public void setGliding(boolean gliding) { if (writable()) le.setFallFlyingFlag(gliding); }

        @Override
        public boolean swimming() { check(); return le.isSwimming(); }

        @Override
        public void setSwimming(boolean swimming) { if (writable()) le.setSwimming(swimming); }

        @Override
        public boolean usingItem() { check(); return le.isUsingItem(); }

        @Override
        public boolean blocking() { check(); return le.isBlocking(); }

        @Override
        public boolean sleeping() { check(); return le.isSleeping(); }

        @Override
        public boolean climbing() { check(); return le.onClimbable(); }

        @Override
        public boolean jumping() { check(); return le.isJumping(); }

        /** Paper: 점프 입력을 정하고, 몹이고 참이면 점프 조종도 켠다. */
        @Override
        public void setJumping(boolean jumping) {
            if (!writable()) return;
            le.setJumping(jumping);
            if (jumping && le instanceof org.domi.furnace.server.entity.Mob m) m.getJumpControl().jump();
        }

        @Override
        public boolean canPickupItems() { check(); return le instanceof org.domi.furnace.server.entity.Mob m ? m.canPickUpLoot() : le.bukkitPickUpLoot; }

        @Override
        public void setCanPickupItems(boolean pickup) {
            if (!writable()) return;
            if (le instanceof org.domi.furnace.server.entity.Mob m) m.setCanPickUpLoot(pickup);
            else le.bukkitPickUpLoot = pickup;
        }

        @Override
        public boolean canBreatheUnderwater() { check(); return le.canBreatheUnderwater(); }

        @Override public int frictionState() { check(); return le.frictionState; }

        @Override public void setFrictionState(int state) { if (writable()) le.frictionState = state; }

        @Override
        public int shieldBlockingDelay() { check(); return le.shieldBlockingDelay; }

        @Override
        public void setShieldBlockingDelay(int ticks) { if (writable()) le.shieldBlockingDelay = ticks; }

        @Override public int noActionTime() { check(); return le.getNoActionTime(); }

        @Override public void setNoActionTime(int ticks) { if (writable()) le.setNoActionTime(ticks); }

        @Override public float bodyYaw() { check(); return le.yBodyRot(); }

        @Override public void setBodyYaw(float yaw) { if (writable()) le.setYBodyRot(yaw); }

        @Override public float forwardsMovement() { check(); return le.getZza(); }

        @Override public float sidewaysMovement() { check(); return le.getXxa(); }

        @Override public float upwardsMovement() { check(); return le.getYya(); }

        @Override public boolean riptiding() { check(); return le.isAutoSpinAttackFlag(); }

        @Override public void setRiptiding(boolean riptiding) { if (writable()) le.setAutoSpinAttackFlag(riptiding); }

        @Override public int usingHand() { check(); return le.usedHandOrNone(); }

        @Override public int useItemRemaining() { check(); return le.useItemRemaining; }

        @Override public void setUseItemRemaining(int ticks) { if (writable()) le.useItemRemaining = ticks; }

        @Override public int useItemDuration() { check(); return le.useItemDuration(); }

        @Override public void startUsingItem(int hand) { if (writable()) le.startUsingItem(hand); }

        @Override public void stopUsingItem() { if (writable()) le.stopUsingItem(); }

        @Override public void completeUsingItem() { if (writable()) le.completeUsingActiveItem(); }

        @Override public int arrowCount() { check(); return le.getArrowCount(); }

        @Override public void setArrowCount(int count) { if (writable()) le.setArrowCount(count); }

        @Override public void changeArrowCount(int count) { if (writable()) le.changeArrowCount(count); }

        @Override public int removeArrowTime() { check(); return le.removeArrowTime; }

        @Override public void setRemoveArrowTime(int ticks) { if (writable()) le.removeArrowTime = ticks; }

        @Override public int stingerCount() { check(); return le.getStingerCount(); }

        @Override public void setStingerCount(int count) { if (writable()) le.setStingerCount(count); }

        @Override public int removeStingerTime() { check(); return le.removeStingerTime; }

        @Override public void setRemoveStingerTime(int ticks) { if (writable()) le.removeStingerTime = ticks; }

        @Override
        public void hurt(String type, float amount, java.util.UUID attacker) {
            var level = le.level();
            if (!writable() || level == null) return;   // 월드 밖 생물은 피해 처리(죽음·이벤트)를 할 월드가 없다
            var by = attacker == null ? null : level.getTargetableByUuid(attacker);
            le.hurtBy(ApiDamage.of(type, by), amount, by);
        }

        @Override
        public void hurtSource(String type, float amount, java.util.UUID causing, java.util.UUID direct, double[] position) {
            var level = le.level();
            if (!writable() || level == null) return;
            le.hurtBySource(ApiDamage.source(level, type, causing, direct, position), amount);
        }

        @Override public void heal(float amount, org.domi.furnace.api.event.entity.EntityRegainHealthEvent.RegainReason reason) { if (writable()) le.heal(amount, reason); }

        @Override public float absorption() { check(); return le.getAbsorptionAmount(); }

        @Override public void setAbsorption(float amount) { if (writable()) le.setAbsorptionAmount(amount); }

        @Override public void swing(boolean offHand) { if (writable()) le.swing(offHand ? 1 : 0); }

        @Override public void damageEquipment(String slot, int amount) {
            if (writable() && le.level() != null) org.domi.furnace.server.entity.EnchantEffects.damageSlotByApi(le.level(), le, slot, amount);
        }

        @Override public org.domi.furnace.api.item.ItemStack damageItemStack(org.domi.furnace.api.item.ItemStack stack, int amount) {
            if (!writable()) return stack;
            var out = org.domi.furnace.server.entity.EnchantEffects.damageStackByApi(le.level(), le, ApiConvert.item(stack), amount);
            return ApiConvert.item(out, host.core().world().itemRegistry());
        }

        @Override public void playHurtAnimation(float yaw) { if (writable()) le.broadcastHurtAnimation(yaw); }

        @Override public java.util.Set<java.util.UUID> collisionExemptions() { check(); return le.collisionExemptions(); }

        @Override public boolean setCollisionExempt(java.util.UUID other, boolean exempt) { return writable() && le.setCollisionExempt(other, exempt); }

        /** Paper: 플레이어가 아닌 생물은 doHurtTarget(Mob 만 때린다 — 바닐라 LivingEntity.doHurtTarget 은 false). */
        @Override
        public void attack(java.util.UUID target) {
            if (!writable() || !(le instanceof org.domi.furnace.server.entity.Mob m) || le.level() == null) return;
            var t = le.level().getTargetableByUuid(target);
            if (t != null) m.doHurtTarget(t);
        }

        static org.domi.furnace.server.effect.MobEffect effectType(String key) {
            String k = key.indexOf(':') < 0 ? "minecraft:" + key : key;
            var t = org.domi.furnace.server.effect.MobEffect.byName(k);
            if (t == null) throw new IllegalArgumentException("unknown effect: " + key);
            return t;
        }

        static MobEffectInstance toServer(MobEffect effect) {
            return new MobEffectInstance(effectType(effect.type()), effect.duration(), effect.amplifier(), effect.ambient(), effect.particles(), effect.icon());
        }

        static MobEffect toApi(MobEffectInstance i) {
            return new MobEffect(i.effect().name(), i.duration(), i.amplifier(), i.ambient(), i.visible(), i.showIcon());
        }

        @Override
        public float health() {
            check();
            return le.health();
        }

        @Override
        public float maxHealth() {
            check();
            return le.maxHealth();
        }

        @Override
        public boolean tamed() {
            check();
            return le instanceof org.domi.furnace.server.entity.TamableAnimal t ? t.isTame()
                    : le instanceof org.domi.furnace.server.entity.AbstractHorse h && h.isTamed();
        }

        @Override
        public void setHealth(float health) {
            if (!writable()) return;
            if (health <= 0f) le.dieFromApi();
            else le.setHealth(Math.min(health, le.maxHealth()));
        }

        @Override
        public List<MobEffect> effects() {
            check();
            List<MobEffect> out = new ArrayList<>();
            for (var i : le.getActiveEffects()) out.add(toApi(i));
            return out;
        }

        @Override
        public Optional<MobEffect> effect(String type) {
            check();
            var i = le.getEffect(effectType(type));
            return i == null ? Optional.empty() : Optional.of(toApi(i));
        }

        @Override
        public boolean addEffect(MobEffect effect) { return addEffect(effect, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.PLUGIN); }

        @Override
        public boolean addEffect(MobEffect effect, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause cause) {
            java.util.Objects.requireNonNull(effect, "effect");
            var t = effectType(effect.type());
            if (!writable()) return false;
            return le.addEffect(new MobEffectInstance(t, effect.duration(), effect.amplifier(), effect.ambient(), effect.particles(), effect.icon()),
                    java.util.Objects.requireNonNull(cause, "cause"));
        }

        @Override
        public boolean removeEffect(String type) { return removeEffect(type, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.PLUGIN); }

        @Override
        public boolean removeEffect(String type, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause cause) {
            var t = effectType(type);
            if (!writable()) return false;
            return le.removeEffect(t, java.util.Objects.requireNonNull(cause, "cause"));
        }

        @Override
        public int clearEffects() { return clearEffects(org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.PLUGIN); }

        @Override
        public int clearEffects(org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause cause) {
            if (!writable()) return 0;
            return le.removeAllEffects(java.util.Objects.requireNonNull(cause, "cause"));
        }

        @Override
        public Optional<org.domi.furnace.api.entity.attribute.AttributeInstance> attribute(org.domi.furnace.api.entity.attribute.Attribute attribute) {
            java.util.Objects.requireNonNull(attribute, "attribute");
            check();
            var i = le.attributes().get(AttributeApi.server(attribute));
            return i == null ? Optional.empty() : Optional.of(new AttributeApi.Live(i, this::check));
        }

        @Override
        public List<org.domi.furnace.api.entity.attribute.Attribute> attributes() {
            check();
            return AttributeApi.keys(le.attributes().snapshot());
        }

        @Override
        public boolean registerAttribute(org.domi.furnace.api.entity.attribute.Attribute attribute) {
            var a = AttributeApi.server(java.util.Objects.requireNonNull(attribute, "attribute"));
            if (!writable() || le.attributes().has(a)) return false;
            le.attributes().register(a);
            return true;
        }

        @Override
        public boolean isCollidable() {
            check();
            return le.collides;
        }

        @Override
        public boolean removeWhenFarAway() {
            check();
            return le instanceof org.domi.furnace.server.entity.Mob m && !m.isPersistenceRequired();
        }

        @Override
        public void setRemoveWhenFarAway(boolean remove) {
            if (writable() && le instanceof org.domi.furnace.server.entity.Mob m) m.setPersistenceRequired(!remove);
        }

        private static org.domi.furnace.server.entity.EquipmentSlot slot(String name) {
            for (var s : org.domi.furnace.server.entity.EquipmentSlot.values()) if (s.slotName().equals(name)) return s;
            throw new IllegalArgumentException("unknown equipment slot: " + name);
        }

        @Override
        public String hurtSound() {
            check();
            return le.hurtSoundOfGeneric();
        }

        @Override
        public String deathSound() {
            check();
            return le.deathSoundName();
        }

        @Override
        public String fallSound(boolean big) {
            check();
            return le.fallSounds()[big ? 1 : 0];
        }

        @Override
        public boolean canUseSlot(String slot) {
            check();
            return org.domi.furnace.server.entity.DispenserEquip.canUseSlot(le, slot(slot));
        }

        @Override
        public org.domi.furnace.api.item.ItemStack equipment(String slot) {
            check();
            return ApiConvert.item(le.getItemBySlot(slot(slot)), host.core().world().itemRegistry());
        }

        @Override
        public void setEquipment(String slot, org.domi.furnace.api.item.ItemStack stack, boolean silent) {
            var s = slot(slot);
            var item = stack == null ? org.domi.furnace.server.entity.ItemStack.EMPTY : ApiConvert.item(stack, host.core().world().itemRegistry());
            if (!writable()) return;
            if (silent) le.updateItemSlot(s, item);   // Paper onEquipItem(…, silent): 조용하면 장착 소리·게임 이벤트 모두 없음
            else le.setItemSlot(s, item);
        }

        @Override
        public float equipmentDropChance(String slot) {
            check();
            return le instanceof org.domi.furnace.server.entity.Mob m ? m.getEquipmentDropChance(slot(slot)) : 1.0F;
        }

        @Override
        public void setEquipmentDropChance(String slot, float chance) {
            if (!(le instanceof org.domi.furnace.server.entity.Mob m)) throw new IllegalArgumentException("Cannot set drop chance for non-Mob entity");
            var s = slot(slot);
            if (writable()) m.setDropChance(s, chance);
        }

        @Override
        public void setCollidable(boolean collidable) {
            if (writable()) le.collides = collidable;
        }
    }

    /** 갑옷 거치대. */
    static class Proj extends EntityStateImpl implements org.domi.furnace.api.entity.ProjectileState {

        private final org.domi.furnace.server.entity.Projectile p;

        Proj(PluginHost host, org.domi.furnace.server.entity.Projectile p) {
            super(host, p);
            this.p = p;
        }

        @Override
        public boolean canHitEntity(org.domi.furnace.api.entity.Entity target) {
            check();
            Rider r = rider(host, target);
            return r != null && p.canHitEntity(r);
        }

        @Override
        public void hitEntity(org.domi.furnace.api.entity.Entity target, double x, double y, double z) {
            check();
            Rider r = rider(host, target);
            if (r == null) throw new IllegalStateException("the target entity is gone");
            p.hitBy(org.domi.furnace.server.entity.Projectile.asTarget(r), x, y, z);
        }

        private org.domi.furnace.server.entity.WitherSkull skull() {
            if (!(p instanceof org.domi.furnace.server.entity.WitherSkull x)) throw new IllegalStateException(p.type().name() + " is not a WitherSkull");
            return x;
        }

        private org.domi.furnace.server.entity.SpectralArrow spectral() {
            if (!(p instanceof org.domi.furnace.server.entity.SpectralArrow x)) throw new IllegalStateException(p.type().name() + " is not a SpectralArrow");
            return x;
        }

        @Override public boolean witherSkullCharged() { check(); return skull().isDangerous(); }

        @Override public void setWitherSkullCharged(boolean value) { if (writable()) skull().setDangerous(value); }

        @Override public int spectralArrowGlowingTicks() { check(); return spectral().glowingTicks(); }

        @Override public void setSpectralArrowGlowingTicks(int value) { if (writable()) spectral().setGlowingTicks(value); }

        private org.domi.furnace.server.entity.AbstractArrow arrow() {
            if (!(p instanceof org.domi.furnace.server.entity.AbstractArrow x)) throw new IllegalStateException(p.type().name() + " is not an arrow");
            return x;
        }

        private org.domi.furnace.server.entity.Arrow potionArrow() {
            if (!(p instanceof org.domi.furnace.server.entity.Arrow x)) throw new IllegalStateException(p.type().name() + " is not an Arrow");
            return x;
        }

        private org.domi.furnace.server.entity.ThrownTrident trident() {
            if (!(p instanceof org.domi.furnace.server.entity.ThrownTrident x)) throw new IllegalStateException(p.type().name() + " is not a Trident");
            return x;
        }

        @Override public boolean arrowCritical() { check(); return arrow().isCritArrow(); }

        @Override public void setArrowCritical(boolean v) { if (writable()) arrow().setCritArrow(v); }

        @Override public int arrowPierceLevel() { check(); return arrow().getPierceLevel(); }

        @Override public void setArrowPierceLevel(int v) { if (writable()) arrow().setPierceLevel((byte) v); }

        @Override public double arrowBaseDamage() { check(); return arrow().getBaseDamage(); }

        @Override public void setArrowBaseDamage(double v) { if (writable()) arrow().setBaseDamage(v); }

        @Override public boolean arrowInBlock() { check(); return arrow().inGround(); }

        @Override public int arrowLife() { check(); return arrow().life(); }

        @Override public void setArrowLife(int v) { if (writable()) arrow().setLife(v); }

        @Override public int arrowPickup() { check(); return arrow().pickup.ordinal(); }

        @Override public void setArrowPickup(int ordinal) { if (writable()) arrow().pickup = org.domi.furnace.server.entity.AbstractArrow.Pickup.values()[ordinal]; }

        @Override public String arrowHitSound() { check(); return arrow().soundEvent(); }

        @Override public void setArrowHitSound(String key) { if (writable()) arrow().setSoundEvent(key); }

        @Override public org.domi.furnace.api.item.ItemStack arrowPickupItem() { check(); return ApiConvert.item(arrow().pickupItemStack(), host.core().world().itemRegistry()); }

        @Override
        public boolean replaceArrowPickupItem(org.domi.furnace.api.item.ItemStack expect, org.domi.furnace.api.item.ItemStack next) {
            check();
            var reg = host.core().world().itemRegistry();
            if (!ApiConvert.item(arrow().pickupItemStack(), reg).equals(expect)) return false;
            if (writable()) arrow().setPickupItemStack(next == null ? org.domi.furnace.server.entity.ItemStack.EMPTY : ApiConvert.item(next, reg));
            return true;
        }

        @Override public void setArrowPickupItem(org.domi.furnace.api.item.ItemStack stack) { if (writable()) arrow().setPickupItemStack((stack == null ? org.domi.furnace.server.entity.ItemStack.EMPTY : ApiConvert.item(stack, host.core().world().itemRegistry()))); }

        @Override
        public org.domi.furnace.api.item.ItemStack arrowWeapon() {
            check();
            var w = arrow().getWeaponItem();
            return w == null ? null : ApiConvert.item(w, host.core().world().itemRegistry());
        }

        @Override public void setArrowWeapon(org.domi.furnace.api.item.ItemStack stack) { if (writable()) arrow().setFiredFromWeapon((stack == null ? org.domi.furnace.server.entity.ItemStack.EMPTY : ApiConvert.item(stack, host.core().world().itemRegistry()))); }

        @Override public boolean arrowShotFromCrossbow() { check(); return arrow().isShotFromCrossbow(); }

        @Override
        public java.util.List<org.domi.furnace.api.entity.MobEffect> arrowCustomEffects() {
            check();
            java.util.List<org.domi.furnace.api.entity.MobEffect> out = new java.util.ArrayList<>();
            for (var i : potionArrow().customEffects()) out.add(Living.toApi(i));
            return out;
        }

        @Override
        public void setArrowCustomEffects(java.util.List<org.domi.furnace.api.entity.MobEffect> effects) {
            if (!writable()) return;
            java.util.List<org.domi.furnace.server.effect.MobEffectInstance> list = new java.util.ArrayList<>();
            for (var m : effects) {
                var t = org.domi.furnace.server.effect.MobEffect.byName(m.type());
                if (t == null) throw new IllegalArgumentException("unknown effect: " + m.type());
                list.add(new org.domi.furnace.server.effect.MobEffectInstance(t, m.duration(), m.amplifier(), m.ambient(), m.particles(), m.icon()));
            }
            var a = potionArrow();
            a.setPotionContents(a.potion(), list, a.customColor());
        }

        @Override public String arrowBasePotion() { check(); return potionArrow().potion(); }

        @Override
        public void setArrowBasePotion(String potion) {
            if (!writable()) return;
            String k = potion == null ? null : potion.indexOf(':') < 0 ? "minecraft:" + potion : potion;
            if (k != null && !org.domi.furnace.server.effect.Potions.exists(k)) throw new IllegalArgumentException("unknown potion: " + potion);
            var a = potionArrow();
            a.setPotionContents(k, a.customEffects(), a.customColor());
        }

        @Override public Integer arrowCustomColor() { check(); return potionArrow().customColor(); }

        @Override
        public void setArrowCustomColor(Integer rgb) {
            if (!writable()) return;
            var a = potionArrow();
            a.setPotionContents(a.potion(), a.customEffects(), rgb);
        }

        @Override public int arrowColor() { check(); return potionArrow().color(); }

        @Override public int tridentLoyalty() { check(); return trident().getLoyalty(); }

        @Override public void setTridentLoyalty(int v) { if (writable()) trident().setLoyalty((byte) v); }

        @Override public boolean tridentFoil() { check(); return trident().isFoil(); }

        @Override public void setTridentFoil(boolean v) { if (writable()) trident().setFoil(v); }

        @Override public boolean tridentDealtDamage() { check(); return trident().dealtDamage(); }

        @Override public void setTridentDealtDamage(boolean v) { if (writable()) trident().setDealtDamage(v); }

        @Override public java.util.UUID projectileOwner() { check(); return p.ownerUuid(); }

        @Override
        public org.domi.furnace.api.world.BlockPos projectileDispenser() {
            check();
            var at = p.dispenserSource();
            return at == null ? null : new org.domi.furnace.api.world.BlockPos(at.x(), at.y(), at.z());
        }

        @Override
        public void setProjectileDispenser(org.domi.furnace.api.world.BlockPos at) {
            if (writable()) p.setDispenserSource(at == null ? null : new org.domi.furnace.server.block.Pos(at.x(), at.y(), at.z()));
        }

        @Override
        public void setProjectileOwner(java.util.UUID owner) {
            if (!writable() || owner == null) return;
            if (p.level().getTargetableByUuid(owner) instanceof org.domi.furnace.server.entity.Targetable t) p.setOwner(t);
        }

        @Override
        public void setArrowOwner(java.util.UUID owner, boolean resetPickup) {
            if (!writable() || owner == null) return;
            if (p.level().getTargetableByUuid(owner) instanceof org.domi.furnace.server.entity.Targetable t) arrow().setOwner(t, resetPickup);
        }

        @Override public boolean projectileLeftOwner() { check(); return p.leftOwner; }

        @Override public void setProjectileLeftOwner(boolean v) { if (writable()) p.leftOwner = v; }

        @Override public boolean projectileHasBeenShot() { check(); return p.hasBeenShot; }

        @Override public void setProjectileHasBeenShot(boolean v) { if (writable()) p.hasBeenShot = v; }

        private org.domi.furnace.server.entity.ThrowableProjectile throwable() {
            if (!(p instanceof org.domi.furnace.server.entity.ThrowableProjectile x)) throw new IllegalStateException(p.type().name() + " is not a throwable projectile");
            return x;
        }

        @Override public org.domi.furnace.api.item.ItemStack throwableItem() { check(); return ApiConvert.item(throwable().getItem(), host.core().world().itemRegistry()); }

        @Override public void setThrowableItem(org.domi.furnace.api.item.ItemStack stack) { if (writable()) throwable().setItem(stack == null ? org.domi.furnace.server.entity.ItemStack.EMPTY : ApiConvert.item(stack, host.core().world().itemRegistry())); }

        @Override
        public java.util.List<org.domi.furnace.api.entity.MobEffect> thrownPotionEffects() {
            check();
            java.util.List<org.domi.furnace.api.entity.MobEffect> out = new java.util.ArrayList<>();
            for (var i : org.domi.furnace.server.entity.Consuming.potionEffects(throwable().getItem())) out.add(Living.toApi(i));
            return out;
        }

        @Override
        public void thrownPotionSplash() {
            if (!writable()) return;
            if (!(p instanceof org.domi.furnace.server.entity.ThrownPotion x)) throw new IllegalStateException(p.type().name() + " is not a ThrownPotion");
            x.splashNow();
        }

        private org.domi.furnace.server.entity.FishingHook hook() {
            if (!(p instanceof org.domi.furnace.server.entity.FishingHook x)) throw new IllegalStateException(p.type().name() + " is not a fishing hook");
            return x;
        }

        @Override public int hookMinWaitTime() { check(); return hook().minWaitTime(); }
        @Override public void setHookMinWaitTime(int v) { if (writable()) hook().setMinWaitTime(v); }
        @Override public int hookMaxWaitTime() { check(); return hook().maxWaitTime(); }
        @Override public void setHookMaxWaitTime(int v) { if (writable()) hook().setMaxWaitTime(v); }
        @Override public int hookMinLureTime() { check(); return hook().minLureTime(); }
        @Override public void setHookMinLureTime(int v) { if (writable()) hook().setMinLureTime(v); }
        @Override public int hookMaxLureTime() { check(); return hook().maxLureTime(); }
        @Override public void setHookMaxLureTime(int v) { if (writable()) hook().setMaxLureTime(v); }
        @Override public float hookMinLureAngle() { check(); return hook().minLureAngle(); }
        @Override public void setHookMinLureAngle(float v) { if (writable()) hook().setMinLureAngle(v); }
        @Override public float hookMaxLureAngle() { check(); return hook().maxLureAngle(); }
        @Override public void setHookMaxLureAngle(float v) { if (writable()) hook().setMaxLureAngle(v); }
        @Override public boolean hookApplyLure() { check(); return hook().applyLure(); }
        @Override public void setHookApplyLure(boolean v) { if (writable()) hook().setApplyLure(v); }
        @Override public boolean hookRainInfluenced() { check(); return hook().rainInfluenced(); }
        @Override public void setHookRainInfluenced(boolean v) { if (writable()) hook().setRainInfluenced(v); }
        @Override public boolean hookSkyInfluenced() { check(); return hook().skyInfluenced(); }
        @Override public void setHookSkyInfluenced(boolean v) { if (writable()) hook().setSkyInfluenced(v); }
        @Override public double hookBiteChance() { check(); return hook().biteChance(); }
        @Override public void setHookBiteChance(double v) { if (writable()) hook().setBiteChance(v); }
        @Override public int hookWaitTime() { check(); return hook().waitTime(); }
        @Override public void setHookWaitTime(int ticks) { if (writable()) hook().setWaitTime(ticks); }
        @Override public int hookTimeUntilBite() { check(); return hook().timeUntilHooked(); }
        @Override public void setHookTimeUntilBite(int ticks) { if (writable()) hook().setTimeUntilBite(ticks); }
        @Override public int hookState() { check(); return hook().hookStateOrdinal(); }
        @Override public boolean hookInOpenWater() { check(); return hook().isInOpenWater(); }

        @Override
        public java.util.UUID hookHookedEntity() {
            check();
            Object h = hook().hookedEntity();
            if (h instanceof org.domi.furnace.server.entity.Entity e) return e.uuid();
            if (h instanceof org.domi.furnace.server.entity.Player pl) return pl.uuid();
            return null;
        }

        @Override
        public boolean setHookHookedEntity(java.util.UUID id) {
            if (!writable()) return false;
            if (id == null) {
                hook().setHookedEntityObject(null);
                return true;
            }
            Object o = hook().level() == null ? null : hook().level().getTargetableByUuid(id);
            if (o == null) return false;
            hook().setHookedEntityObject(o);
            return true;
        }

        @Override public boolean hookPullHookedEntity() { if (!writable()) return false; return hook().pullHookedEntity(); }

        @Override public void hookResetFishingState() { if (writable()) hook().resetFishingState(); }

        private org.domi.furnace.server.entity.FireworkRocketEntity firework() {
            if (!(p instanceof org.domi.furnace.server.entity.FireworkRocketEntity x)) throw new IllegalStateException(p.type().name() + " is not a firework rocket");
            return x;
        }

        @Override public int fireworkLife() { check(); return firework().life(); }

        @Override public void setFireworkLife(int value) { if (writable()) firework().setLife(value); }

        @Override public int fireworkLifetime() { check(); return firework().lifetime(); }

        @Override public void setFireworkLifetime(int value) { if (writable()) firework().setLifetime(value); }

        @Override
        public java.util.UUID fireworkAttachedTo() {
            check();
            return BrainValues.uuidOf(firework().attachedTo());
        }

        @Override
        public boolean setFireworkAttachedTo(java.util.UUID living) {
            if (!writable()) return false;
            if (living == null) {
                firework().setAttachedTo(null);
                return true;
            }
            // Paper CraftFirework#setAttachedTo(LivingEntity): 플레이어든 다른 생물이든 — 플레이어는 서버 목록, 그 밖은 로켓 region 의 엔티티
            var found = host.core().players().stream().filter(x -> x.uuid().equals(living)).findFirst();
            if (found.isPresent()) {
                firework().setAttachedTo(found.get());
                return true;
            }
            if (!(firework().level().getTargetableByUuid(living) instanceof org.domi.furnace.server.entity.LivingEntity le)) return false;
            firework().setAttachedTo(le);
            return true;
        }

        @Override public boolean fireworkShotAtAngle() { check(); return firework().isShotAtAngle(); }

        @Override public void setFireworkShotAtAngle(boolean value) { if (writable()) firework().setShotAtAngle(value); }

        @Override public java.util.UUID fireworkSpawningEntity() { check(); return firework().spawningEntity(); }

        @Override public org.domi.furnace.api.item.ItemStack fireworkItem() { check(); return ApiConvert.item(firework().getItem(), host.core().world().itemRegistry()); }

        @Override
        public void setFireworkItem(org.domi.furnace.api.item.ItemStack stack) {
            if (!writable()) return;
            firework().setItem(stack == null ? org.domi.furnace.server.entity.FireworkRocketEntity.defaultFireworkItem() : ApiConvert.item(stack, host.core().world().itemRegistry()));
        }

        private org.domi.furnace.server.entity.AbstractHurtingProjectile hurting() {
            if (!(p instanceof org.domi.furnace.server.entity.AbstractHurtingProjectile x)) throw new IllegalStateException(p.type().name() + " is not a fireball");
            return x;
        }

        private org.domi.furnace.server.entity.Fireball sized() {
            if (!(p instanceof org.domi.furnace.server.entity.Fireball x)) throw new IllegalStateException(p.type().name() + " is not a sized fireball");
            return x;
        }

        private org.domi.furnace.server.entity.ShulkerBullet bullet() {
            if (!(p instanceof org.domi.furnace.server.entity.ShulkerBullet x)) throw new IllegalStateException(p.type().name() + " is not a ShulkerBullet");
            return x;
        }

        @Override
        public void windChargeExplode() {
            if (!writable()) return;
            if (!(p instanceof org.domi.furnace.server.entity.AbstractWindCharge w)) throw new IllegalStateException(p.type().name() + " is not a wind charge");
            w.explodeAt(w.x(), w.y(), w.z());
            w.discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.EXPLODE);
        }

        @Override
        public void fireballAssignMovement(double x, double y, double z, double speed) {
            if (!writable()) return;
            var h = hurting();
            h.assignDirectionalMovement(x, y, z, speed);
            h.markHurt();
        }

        @Override public org.domi.furnace.api.item.ItemStack fireballDisplayItem() { check(); return ApiConvert.item(sized().getItem(), host.core().world().itemRegistry()); }

        @Override public void setFireballDisplayItem(org.domi.furnace.api.item.ItemStack stack) { if (writable()) sized().setItem(stack == null ? org.domi.furnace.server.entity.ItemStack.EMPTY : ApiConvert.item(stack, host.core().world().itemRegistry())); }

        @Override public int shulkerBulletDirection() { check(); return bullet().currentMoveDirection(); }

        @Override public void setShulkerBulletDirection(int dir) { if (writable()) bullet().setCurrentMoveDirection(dir); }

        @Override public int shulkerBulletFlightSteps() { check(); return bullet().flightSteps(); }

        @Override public void setShulkerBulletFlightSteps(int steps) { if (writable()) bullet().setFlightSteps(steps); }

        @Override public double[] shulkerBulletTargetDelta() { check(); return bullet().targetDelta(); }

        @Override public void setShulkerBulletTargetDelta(double x, double y, double z) { if (writable()) bullet().setTargetDelta(x, y, z); }

        @Override
        public java.util.UUID shulkerBulletTarget() {
            check();
            var t = bullet().target();
            return t == null ? null : org.domi.furnace.server.entity.NeutralMob.uuidOf(t);
        }

        @Override
        public void setShulkerBulletTarget(java.util.UUID target) {
            if (!writable()) return;
            Object o = target == null ? null : p.level().getTargetableByUuid(target);
            bullet().setTarget(o instanceof org.domi.furnace.server.entity.Targetable x ? x : null);
        }
    }

    /** 가속 투사체(불덩이·위더 해골·바람 돌격): Paper bukkitYield·isIncendiary. */
    static final class Hurting extends Proj implements org.domi.furnace.api.entity.ExplosiveState {

        private final org.domi.furnace.server.entity.AbstractHurtingProjectile h;

        Hurting(PluginHost host, org.domi.furnace.server.entity.AbstractHurtingProjectile h) {
            super(host, h);
            this.h = h;
        }

        @Override public float yield() { check(); return h.bukkitYield; }

        @Override
        public void setYield(float yield) {
            if (!writable()) return;
            h.bukkitYield = yield;
            if (h instanceof org.domi.furnace.server.entity.LargeFireball f) f.setExplosionPower((int) yield);
        }

        @Override public boolean incendiary() { check(); return h.isIncendiary; }

        @Override public void setIncendiary(boolean incendiary) { if (writable()) h.isIncendiary = incendiary; }
    }

    /** 점화된 TNT: Paper yield·isIncendiary. */
    static final class Tnt extends EntityStateImpl implements org.domi.furnace.api.entity.ExplosiveState, org.domi.furnace.api.entity.ObjectState {

        private final org.domi.furnace.server.entity.PrimedTnt t;

        Tnt(PluginHost host, org.domi.furnace.server.entity.PrimedTnt t) {
            super(host, t);
            this.t = t;
        }

        @Override public float yield() { check(); return t.yield; }

        @Override public void setYield(float yield) { if (writable()) t.yield = yield; }

        @Override public boolean incendiary() { check(); return t.isIncendiary; }

        @Override public void setIncendiary(boolean incendiary) { if (writable()) t.isIncendiary = incendiary; }

        @Override public int tntFuse() { check(); return t.getFuse(); }

        @Override public void setTntFuse(int ticks) { if (writable()) t.setFuse(ticks); }

        @Override
        public UUID tntSource() {
            check();
            var o = t.getOwner();
            return o instanceof org.domi.furnace.server.entity.LivingEntity le ? le.uuid() : null;
        }

        @Override
        public void setTntSource(UUID source) {
            if (!writable()) return;
            Object o = source == null ? null : t.level().getTargetableByUuid(source);
            t.setOwner(o instanceof org.domi.furnace.server.entity.LivingEntity le ? le : null);
        }

        @Override public org.domi.furnace.api.world.BlockData tntBlock() { check(); return ApiConvert.block(t.getBlockState(), host.core().world().blockRegistry()); }

        @Override public void setTntBlock(org.domi.furnace.api.world.BlockData data) { if (writable()) t.setBlockState(ApiConvert.stateId(data, host.core().world().blockRegistry())); }
    }

    /** 엔드 수정. */

    /** 표시 엔티티(블록·아이템·글자)와 상호작용 엔티티(Paper CraftDisplay 계열). */
    static final class Disp extends EntityStateImpl implements org.domi.furnace.api.entity.DisplayState {

        Disp(PluginHost host, Entity e) { super(host, e); }

        private org.domi.furnace.server.entity.Display d() {
            if (e instanceof org.domi.furnace.server.entity.Display x) return x;
            throw new UnsupportedOperationException("not a display");
        }

        private org.domi.furnace.server.entity.Display.BlockDisplay bd() {
            if (e instanceof org.domi.furnace.server.entity.Display.BlockDisplay x) return x;
            throw new UnsupportedOperationException("not a block display");
        }

        private org.domi.furnace.server.entity.Display.ItemDisplay idp() {
            if (e instanceof org.domi.furnace.server.entity.Display.ItemDisplay x) return x;
            throw new UnsupportedOperationException("not an item display");
        }

        private org.domi.furnace.server.entity.Display.TextDisplay td() {
            if (e instanceof org.domi.furnace.server.entity.Display.TextDisplay x) return x;
            throw new UnsupportedOperationException("not a text display");
        }

        private org.domi.furnace.server.entity.Interaction ia() {
            if (e instanceof org.domi.furnace.server.entity.Interaction x) return x;
            throw new UnsupportedOperationException("not an interaction");
        }

        @Override public float[] displayTransformation() { check(); return d().displayTransformation(); }
        @Override public void setDisplayTransformation(float[] v) { var x = d(); if (writable()) x.setDisplayTransformation(v); }
        @Override
        public void setDisplayTransformationMatrix(float[] m) {
            var x = d();
            if (!writable()) return;
            var dec = org.domi.furnace.server.entity.DisplayTransform.fromMatrix(m);
            x.setTransformation(dec.translation(), dec.leftRotation(), dec.scale(), dec.rightRotation());
        }
        @Override public int displayBillboard() { check(); return d().displayBillboard(); }
        @Override public void setDisplayBillboard(int b) { var x = d(); if (writable()) x.setBillboard(b); }
        @Override public int displayBrightness() { check(); return d().displayBrightness(); }
        @Override public void setDisplayBrightness(int p) { var x = d(); if (writable()) x.setDisplayBrightness(p); }
        @Override public float displayViewRange() { check(); return d().displayViewRange(); }
        @Override public void setDisplayViewRange(float v) { var x = d(); if (writable()) x.setDisplayViewRange(v); }
        @Override public float displayShadowRadius() { check(); return d().displayShadowRadius(); }
        @Override public void setDisplayShadowRadius(float v) { var x = d(); if (writable()) x.setDisplayShadowRadius(v); }
        @Override public float displayShadowStrength() { check(); return d().displayShadowStrength(); }
        @Override public void setDisplayShadowStrength(float v) { var x = d(); if (writable()) x.setDisplayShadowStrength(v); }
        @Override public float displayWidth() { check(); return d().displayWidth(); }
        @Override public void setDisplayWidth(float v) { var x = d(); if (writable()) x.setDisplayWidth(v); }
        @Override public float displayHeight() { check(); return d().displayHeight(); }
        @Override public void setDisplayHeight(float v) { var x = d(); if (writable()) x.setDisplayHeight(v); }
        @Override public int displayGlow() { check(); return d().displayGlow(); }
        @Override public void setDisplayGlow(int argb) { var x = d(); if (writable()) x.setDisplayGlow(argb); }
        @Override public int displayInterpolationDelay() { check(); return d().displayStartDelta(); }
        @Override public void setDisplayInterpolationDelay(int v) { var x = d(); if (writable()) x.setDisplayStartDelta(v); }
        @Override public int displayInterpolationDuration() { check(); return d().displayInterpolationDuration(); }
        @Override public void setDisplayInterpolationDuration(int v) { var x = d(); if (writable()) x.setDisplayInterpolationDuration(v); }
        @Override public int displayTeleportDuration() { check(); return d().displayTeleportDuration(); }
        @Override public void setDisplayTeleportDuration(int v) { var x = d(); if (writable()) x.setDisplayTeleportDuration(v); }

        @Override public org.domi.furnace.api.world.BlockData blockDisplayBlock() { check(); return ApiConvert.block(bd().blockState(), host.core().world().blockRegistry()); }

        @Override
        public void setBlockDisplayBlock(org.domi.furnace.api.world.BlockData block) {
            var x = bd();
            if (writable()) x.setBlockState(ApiConvert.stateId(block, host.core().world().blockRegistry()));
        }

        @Override public org.domi.furnace.api.item.ItemStack itemDisplayItem() { check(); return ApiConvert.item(idp().getItem(), host.core().world().itemRegistry()); }

        @Override
        public void setItemDisplayItem(org.domi.furnace.api.item.ItemStack stack) {
            var x = idp();
            if (writable()) x.setItem(stack == null ? org.domi.furnace.server.entity.ItemStack.EMPTY : ApiConvert.item(stack, host.core().world().itemRegistry()));
        }

        @Override public int itemDisplayTransform() { check(); return idp().itemTransform(); }
        @Override public void setItemDisplayTransform(int mode) { var x = idp(); if (writable()) x.setItemTransform(mode); }

        @Override public org.domi.furnace.api.text.Text textDisplayText() { check(); return td().text(); }
        @Override public void setTextDisplayText(org.domi.furnace.api.text.Text text) { var x = td(); if (writable()) x.setText(text == null ? org.domi.furnace.api.text.Text.empty() : text); }
        @Override public int textDisplayLineWidth() { check(); return td().lineWidth(); }
        @Override public void setTextDisplayLineWidth(int w) { var x = td(); if (writable()) x.setLineWidth(w); }
        @Override public int textDisplayBackground() { check(); return td().background(); }
        @Override public void setTextDisplayBackground(int argb) { var x = td(); if (writable()) x.setBackground(argb); }
        @Override public byte textDisplayOpacity() { check(); return td().textOpacity(); }
        @Override public void setTextDisplayOpacity(byte o) { var x = td(); if (writable()) x.setTextOpacity(o); }
        @Override public byte textDisplayFlags() { check(); return td().flags(); }
        @Override public void setTextDisplayFlags(byte f) { var x = td(); if (writable()) x.setFlags(f); }

        @Override public float interactionWidth() { check(); return ia().width(); }
        @Override public void setInteractionWidth(float v) { var x = ia(); if (writable()) x.setWidth(v); }
        @Override public float interactionHeight() { check(); return ia().height(); }
        @Override public void setInteractionHeight(float v) { var x = ia(); if (writable()) x.setHeight(v); }
        @Override public boolean interactionResponsive() { check(); return ia().response(); }
        @Override public void setInteractionResponsive(boolean v) { var x = ia(); if (writable()) x.setResponse(v); }
        @Override public java.util.UUID interactionLastAttackPlayer() { check(); return ia().lastAttackPlayer(); }
        @Override public long interactionLastAttackTime() { check(); return ia().lastAttackTime(); }
        @Override public java.util.UUID interactionLastInteractionPlayer() { check(); return ia().lastInteractionPlayer(); }
        @Override public long interactionLastInteractionTime() { check(); return ia().lastInteractionTime(); }
    }

    static final class Obj extends EntityStateImpl implements org.domi.furnace.api.entity.ObjectState {

        Obj(PluginHost host, Entity e) { super(host, e); }

        private org.domi.furnace.server.entity.EndCrystal crystal() {
            if (e instanceof org.domi.furnace.server.entity.EndCrystal c) return c;
            throw new UnsupportedOperationException("not an end crystal");
        }

        private org.domi.furnace.server.entity.OminousItemSpawner ominous() {
            if (e instanceof org.domi.furnace.server.entity.OminousItemSpawner o) return o;
            throw new UnsupportedOperationException("not an ominous item spawner");
        }

        @Override public org.domi.furnace.api.item.ItemStack ominousItem() { check(); return ApiConvert.item(ominous().getItem(), host.core().world().itemRegistry()); }

        @Override
        public void setOminousItem(org.domi.furnace.api.item.ItemStack stack) {
            var o = ominous();
            if (writable()) o.setItem(stack == null ? org.domi.furnace.server.entity.ItemStack.EMPTY : ApiConvert.item(stack, host.core().world().itemRegistry()));
        }

        @Override public long ominousSpawnItemAfterTicks() { check(); return ominous().spawnItemAfterTicks(); }

        @Override public void setOminousSpawnItemAfterTicks(long ticks) { var o = ominous(); if (writable()) o.setSpawnItemAfterTicks(ticks); }

        private org.domi.furnace.server.entity.HangingEntity hanging() {
            if (e instanceof org.domi.furnace.server.entity.HangingEntity h) return h;
            throw new UnsupportedOperationException("not a hanging entity");
        }

        private org.domi.furnace.server.entity.ItemFrame frame() {
            if (e instanceof org.domi.furnace.server.entity.ItemFrame f) return f;
            throw new UnsupportedOperationException("not an item frame");
        }

        private org.domi.furnace.server.entity.Painting painting() {
            if (e instanceof org.domi.furnace.server.entity.Painting p) return p;
            throw new UnsupportedOperationException("not a painting");
        }

        @Override public int hangingDirection() { check(); return hanging().direction(); }

        @Override
        public boolean setHangingDirection(int direction, boolean force) {
            var h = hanging();
            return writable() && h.setDirectionByApi(direction, force);
        }

        @Override public org.domi.furnace.api.item.ItemStack frameItem() { check(); return ApiConvert.item(frame().getItem(), host.core().world().itemRegistry()); }

        @Override
        public void setFrameItem(org.domi.furnace.api.item.ItemStack stack, boolean playSound) {
            var f = frame();
            if (writable()) f.setItem(stack == null ? org.domi.furnace.server.entity.ItemStack.EMPTY : ApiConvert.item(stack, host.core().world().itemRegistry()), true, playSound);
        }

        @Override public int frameRotation() { check(); return frame().rotation(); }

        @Override public void setFrameRotation(int rotation) { var f = frame(); if (writable()) f.setRotation(rotation); }

        @Override public float frameDropChance() { check(); return frame().dropChance(); }

        @Override public void setFrameDropChance(float chance) { var f = frame(); if (writable()) f.setDropChance(chance); }

        @Override public boolean frameFixed() { check(); return frame().fixed(); }

        @Override public void setFrameFixed(boolean fixed) { var f = frame(); if (writable()) f.setFixed(fixed); }

        @Override public String paintingVariant() { check(); return painting().variant(); }

        @Override
        public boolean setPaintingVariant(String variant, boolean force) {
            var p = painting();
            return writable() && p.setVariantByApi(variant, force);
        }

        private org.domi.furnace.server.entity.ItemEntity item() {
            if (e instanceof org.domi.furnace.server.entity.ItemEntity i) return i;
            throw new UnsupportedOperationException("not an item");
        }

        @Override public org.domi.furnace.api.item.ItemStack itemStack() { check(); return ApiConvert.item(item().getItem(), host.core().world().itemRegistry()); }

        @Override
        public void setItemStack(org.domi.furnace.api.item.ItemStack stack) {
            var i = item();
            if (writable()) i.setItem(stack == null ? org.domi.furnace.server.entity.ItemStack.EMPTY : ApiConvert.item(stack, host.core().world().itemRegistry()));
        }

        @Override
        public boolean replaceItemStack(org.domi.furnace.api.item.ItemStack expect, org.domi.furnace.api.item.ItemStack next) {
            check();
            var i = item();
            var reg = host.core().world().itemRegistry();
            if (!ApiConvert.item(i.getItem(), reg).equals(expect)) return false;
            if (writable()) i.setItem(next == null ? org.domi.furnace.server.entity.ItemStack.EMPTY : ApiConvert.item(next, reg));
            return true;
        }

        @Override public int itemPickupDelay() { check(); return item().pickupDelay(); }

        @Override public void setItemPickupDelay(int ticks) { var i = item(); if (writable()) i.setPickUpDelay(Math.min(ticks, 32767)); }

        @Override public UUID itemOwner() { check(); return item().target(); }

        @Override public void setItemOwner(UUID owner) { var i = item(); if (writable()) i.setTarget(owner); }

        @Override public UUID itemThrower() { check(); return item().thrower(); }

        @Override public void setItemThrower(UUID thrower) { var i = item(); if (writable()) i.setThrower(thrower); }

        @Override public boolean itemCanMobPickup() { check(); return item().canMobPickup; }

        @Override public void setItemCanMobPickup(boolean v) { var i = item(); if (writable()) i.canMobPickup = v; }

        @Override public int itemFrictionState() { check(); return item().frictionState; }

        @Override public void setItemFrictionState(int state) { var i = item(); if (writable()) i.frictionState = state; }

        @Override public boolean itemUnlimitedLifetime() { check(); return item().age() == -32768; }

        @Override public void setItemUnlimitedLifetime(boolean v) { var i = item(); if (writable()) i.setAge(v ? -32768 : i.tickCount); }

        @Override public void setItemAge(int age) { var i = item(); if (writable()) i.setAge(age); }

        @Override public int itemHealth() { check(); return item().health(); }

        @Override public void setItemHealth(int health) { var i = item(); if (writable()) i.setHealthByApi(health); }

        private org.domi.furnace.server.entity.FallingBlockEntity falling() {
            if (e instanceof org.domi.furnace.server.entity.FallingBlockEntity f) return f;
            throw new UnsupportedOperationException("not a falling block");
        }

        @Override public org.domi.furnace.api.world.BlockData fallingBlock() { check(); return ApiConvert.block(falling().blockState(), host.core().world().blockRegistry()); }

        @Override
        public void setFallingBlock(org.domi.furnace.api.world.BlockData data) {
            var f = falling();
            if (writable()) f.setBlockStateByApi(ApiConvert.stateId(data, host.core().world().blockRegistry()));
        }

        @Override
        public org.domi.furnace.api.nbt.NbtCompound fallingTileData() {
            check();
            var d = falling().blockData();
            return d == null ? null : ApiNbt.toApi(d);
        }

        @Override
        public void setFallingTileData(org.domi.furnace.api.nbt.NbtCompound tag) {
            var f = falling();
            if (writable()) f.setBlockData(tag == null ? null : ApiNbt.toServer(tag));
        }

        @Override public boolean fallingDropItem() { check(); return falling().dropItem; }
        @Override public void setFallingDropItem(boolean v) { var f = falling(); if (writable()) f.dropItem = v; }
        @Override public boolean fallingCancelDrop() { check(); return falling().cancelDrop; }
        @Override public void setFallingCancelDrop(boolean v) { var f = falling(); if (writable()) f.cancelDrop = v; }
        @Override public boolean fallingHurtEntities() { check(); return falling().hurtEntities; }
        @Override public void setFallingHurtEntities(boolean v) { var f = falling(); if (writable()) f.hurtEntities = v; }
        @Override public float fallingDamagePerBlock() { check(); return falling().fallDamagePerDistance; }

        @Override
        public void setFallingDamagePerBlock(float damage) {
            var f = falling();
            if (!writable()) return;
            f.fallDamagePerDistance = damage;
            if (damage > 0.0) f.hurtEntities = true;
        }

        @Override public int fallingMaxDamage() { check(); return falling().fallDamageMax; }

        @Override
        public void setFallingMaxDamage(int damage) {
            var f = falling();
            if (!writable()) return;
            f.fallDamageMax = damage;
            if (damage > 0) f.hurtEntities = true;
        }

        @Override public boolean fallingAutoExpire() { check(); return falling().autoExpire; }
        @Override public void setFallingAutoExpire(boolean v) { var f = falling(); if (writable()) f.autoExpire = v; }

        private org.domi.furnace.server.entity.EyeOfEnder eye() {
            if (e instanceof org.domi.furnace.server.entity.EyeOfEnder x) return x;
            throw new UnsupportedOperationException("not an eye of ender");
        }

        @Override public int eyeDespawnTimer() { check(); return eye().life(); }

        @Override public void setEyeDespawnTimer(int ticks) { var x = eye(); if (writable()) x.setLife(ticks); }

        @Override public boolean eyeDropItem() { check(); return eye().surviveAfterDeath(); }

        @Override public void setEyeDropItem(boolean drop) { var x = eye(); if (writable()) x.setSurviveAfterDeath(drop); }

        @Override public org.domi.furnace.api.item.ItemStack eyeItem() { check(); return ApiConvert.item(eye().getItem(), host.core().world().itemRegistry()); }

        @Override
        public void setEyeItem(org.domi.furnace.api.item.ItemStack stack) {
            var x = eye();
            if (writable()) x.setItem(stack == null ? org.domi.furnace.server.entity.ItemStack.EMPTY : ApiConvert.item(stack, host.core().world().itemRegistry()));
        }

        @Override
        public double[] eyeTarget() {
            check();
            var x = eye();
            return new double[] {x.targetX(), x.targetY(), x.targetZ()};
        }

        @Override
        public void eyeSignalTo(org.domi.furnace.api.world.BlockPos pos, boolean resetLife) {
            var x = eye();
            if (writable()) x.signalTo(new org.domi.furnace.server.block.Pos(pos.x(), pos.y(), pos.z()), resetLife);
        }

        @Override public boolean crystalShowBottom() { check(); return crystal().showsBottom(); }

        @Override public void setCrystalShowBottom(boolean v) { var c = crystal(); if (writable()) c.setShowBottom(v); }

        @Override
        public org.domi.furnace.api.world.BlockPos crystalBeamTarget() {
            check();
            var p = crystal().getBeamTarget();
            return p == null ? null : new org.domi.furnace.api.world.BlockPos(p.x(), p.y(), p.z());
        }

        @Override
        public void setCrystalBeamTarget(org.domi.furnace.api.world.BlockPos pos) {
            var c = crystal();
            if (writable()) c.setBeamTarget(pos == null ? null : new org.domi.furnace.server.block.Pos(pos.x(), pos.y(), pos.z()));
        }
    }

    /** 경험치 구슬. */
    static final class Orb extends EntityStateImpl implements org.domi.furnace.api.entity.ExperienceOrbState {

        private final org.domi.furnace.server.entity.ExperienceOrb o;

        Orb(PluginHost host, org.domi.furnace.server.entity.ExperienceOrb o) {
            super(host, o);
            this.o = o;
        }

        @Override public int value() { check(); return o.value(); }

        @Override public void setValue(int value) { if (writable()) o.setValue(value); }

        @Override public int count() { check(); return o.count(); }

        @Override public void setCount(int count) { if (writable()) o.setCount(count); }

        @Override public String spawnReason() { check(); return o.spawnReason(); }

        @Override public UUID triggerEntityId() { check(); return o.triggerEntityId(); }

        @Override public UUID sourceEntityId() { check(); return o.sourceEntityId(); }
    }

    /** 효과 구름. */
    static final class Cloud extends EntityStateImpl implements org.domi.furnace.api.entity.AreaEffectCloudState {

        private final org.domi.furnace.server.entity.AreaEffectCloud c;

        Cloud(PluginHost host, org.domi.furnace.server.entity.AreaEffectCloud c) {
            super(host, c);
            this.c = c;
        }

        @Override public float radius() { check(); return c.getRadius(); }

        @Override public void setRadius(float radius) { if (writable()) c.setRadius(radius); }

        @Override public float radiusOnUse() { check(); return c.getRadiusOnUse(); }

        @Override public void setRadiusOnUse(float radius) { if (writable()) c.setRadiusOnUse(radius); }

        @Override public float radiusPerTick() { check(); return c.getRadiusPerTick(); }

        @Override public void setRadiusPerTick(float radius) { if (writable()) c.setRadiusPerTick(radius); }

        @Override public int duration() { check(); return c.getDuration(); }

        @Override public void setDuration(int ticks) { if (writable()) c.setDuration(ticks); }

        @Override public int durationOnUse() { check(); return c.getDurationOnUse(); }

        @Override public void setDurationOnUse(int ticks) { if (writable()) c.setDurationOnUse(ticks); }

        @Override public int waitTime() { check(); return c.getWaitTime(); }

        @Override public void setWaitTime(int ticks) { if (writable()) c.setWaitTime(ticks); }

        @Override public int reapplicationDelay() { check(); return c.getReapplicationDelay(); }

        @Override public void setReapplicationDelay(int ticks) { if (writable()) c.setReapplicationDelay(ticks); }

        @Override
        public java.util.List<MobEffect> customEffects() {
            check();
            java.util.List<MobEffect> out = new java.util.ArrayList<>();
            for (MobEffectInstance i : c.customEffects()) out.add(Living.toApi(i));
            return out;
        }

        @Override
        public void setCustomEffects(java.util.List<MobEffect> effects) {
            if (!writable()) return;
            java.util.List<MobEffectInstance> list = new java.util.ArrayList<>();
            for (MobEffect m : effects) {
                var t = org.domi.furnace.server.effect.MobEffect.byName(m.type());
                if (t == null) throw new IllegalArgumentException("unknown effect: " + m.type());
                list.add(new MobEffectInstance(t, m.duration(), m.amplifier(), m.ambient(), m.particles(), m.icon()));
            }
            c.setPotionContents(c.potion(), list, c.customColor());
        }

        @Override public String basePotion() { check(); return c.potion(); }

        @Override
        public void setBasePotion(String potion) {
            if (!writable()) return;
            String k = potion == null ? null : potion.indexOf(':') < 0 ? "minecraft:" + potion : potion;
            if (k != null && !org.domi.furnace.server.effect.Potions.exists(k)) throw new IllegalArgumentException("unknown potion: " + potion);
            c.setPotionContents(k, c.customEffects(), c.customColor());
        }

        @Override public Integer customColor() { check(); return c.customColor(); }

        @Override public void setCustomColor(Integer rgb) { if (writable()) c.setPotionContents(c.potion(), c.customEffects(), rgb); }

        @Override public int color() { check(); return c.contentsColor(); }

        @Override public String particleType() { check(); return c.getParticle().type(); }

        @Override
        public void setParticle(org.domi.furnace.api.world.ParticleEffect particle) {
            if (!writable()) return;
            var w = host.core().world();
            c.setParticle(ApiEffects.particle(particle, w.blockRegistry(), w.itemRegistry()));
        }

        @Override public UUID ownerId() { check(); return c.ownerUuid(); }

        @Override public void setOwnerId(UUID id) { if (writable()) c.setOwnerUuid(id); }
    }

    static final class MobImpl extends Living implements org.domi.furnace.api.entity.MobState {

        private final org.domi.furnace.server.entity.Mob m;

        MobImpl(PluginHost host, org.domi.furnace.server.entity.Mob m) {
            super(host, m);
            this.m = m;
        }

        @Override public String mobAmbientSound() { check(); return m.ambientSoundForSpawn(); }

        @Override public boolean aware() { check(); return m.aware; }

        @Override public void setAware(boolean aware) { if (writable()) m.aware = aware; }

        @Override public boolean aggressive() { check(); return m.isAggressive(); }

        @Override public void setAggressive(boolean aggressive) { if (writable()) m.setAggressive(aggressive); }

        @Override public boolean leftHanded() { check(); return m.isLeftHanded(); }

        @Override public void setLeftHanded(boolean leftHanded) { if (writable()) m.setLeftHanded(leftHanded); }

        @Override public boolean sunBurnTick() { check(); return m.sunBurnTick(); }

        @Override public int headRotSpeed() { check(); return m.getHeadRotSpeed(); }

        @Override public int maxHeadXRot() { check(); return m.getMaxHeadXRot(); }

        @Override
        public void lookAt(double x, double y, double z, float yawSpeed, float pitchSpeed) {
            if (writable()) m.getLookControl().setLookAt(x, y, z, yawSpeed, pitchSpeed);
        }

        @Override
        public boolean lookAtEntity(UUID entity, float yawSpeed, float pitchSpeed) {
            check();
            var level = m.level();
            if (level == null) return false;   // 월드 밖 몹
            var target = level.getTargetableByUuid(entity);
            if (target == null) return false;
            if (!writable()) return true;
            if (target instanceof Entity e) m.getLookControl().setLookAt(e, yawSpeed, pitchSpeed);
            else m.getLookControl().setLookAtPlayerOrEntity(target, yawSpeed, pitchSpeed);   // 플레이어: 눈 높이
            return true;
        }

        @Override public int experienceReward() { check(); return m.experienceReward(); }

        @Override public boolean ageable() { check(); return m instanceof org.domi.furnace.server.entity.AgeableMob; }

        private org.domi.furnace.server.entity.AgeableMob ageableMob() {
            if (!(m instanceof org.domi.furnace.server.entity.AgeableMob a)) throw new IllegalStateException(m.type().name() + " has no age");
            return a;
        }

        @Override public int age() { check(); return ageableMob().getAge(); }

        @Override public void setAge(int age) { if (writable()) ageableMob().setAge(age); }

        @Override public boolean ageLocked() { check(); return ageableMob().ageLocked; }

        @Override public void setAgeLocked(boolean locked) { if (writable()) ageableMob().ageLocked = locked; }

        @Override public boolean baby() { check(); return m.isBaby(); }

        private org.domi.furnace.server.entity.Animal animal() {
            if (!(m instanceof org.domi.furnace.server.entity.Animal a)) throw new IllegalStateException(m.type().name() + " is not an animal");
            return a;
        }

        @Override public int loveTicks() { check(); return animal().inLoveTime(); }

        @Override public void setLoveTicks(int ticks) { if (writable()) animal().setInLoveTime(ticks); }

        @Override public java.util.UUID loveCause() { check(); return animal().getLoveCauseUuid(); }

        @Override public void setLoveCause(java.util.UUID player) { if (writable()) animal().setLoveCauseUuid(player); }

        @Override
        public boolean breedItem(org.domi.furnace.api.item.ItemStack stack) {
            check();
            var item = stack == null ? org.domi.furnace.server.entity.ItemStack.EMPTY : ApiConvert.item(stack, host.core().world().itemRegistry());
            return animal().isFood(item);
        }

        @Override
        public java.util.UUID ownerUuid() {
            check();
            return switch (m) {
                case org.domi.furnace.server.entity.TamableAnimal t -> t.getOwnerUUID();
                case org.domi.furnace.server.entity.AbstractHorse h -> h.getOwnerUUID();
                default -> throw new IllegalStateException(m.type().name() + " cannot be tamed");
            };
        }

        @Override
        public void setOwnerUuid(java.util.UUID owner) {
            if (!writable()) return;
            switch (m) {
                case org.domi.furnace.server.entity.TamableAnimal t -> t.setOwnerUUID(owner);
                case org.domi.furnace.server.entity.AbstractHorse h -> h.setOwnerUUID(owner);
                default -> throw new IllegalStateException(m.type().name() + " cannot be tamed");
            }
        }

        @Override
        public void setTamed(boolean tamed) {
            if (!writable()) return;
            switch (m) {
                case org.domi.furnace.server.entity.TamableAnimal t -> t.setTame(tamed, false);
                case org.domi.furnace.server.entity.AbstractHorse h -> h.setTamed(tamed);
                default -> throw new IllegalStateException(m.type().name() + " cannot be tamed");
            }
        }

        @Override
        public void setBaby(boolean baby) {
            if (!writable()) return;
            switch (m) {
                case org.domi.furnace.server.entity.AgeableMob a -> a.setBaby(baby);
                case org.domi.furnace.server.entity.Zombie z -> z.setBaby(baby);
                case org.domi.furnace.server.entity.Zoglin z -> z.setBaby(baby);
                case org.domi.furnace.server.entity.Piglin p -> p.setBaby(baby);
                default -> { }   // 바닐라 Mob.setBaby 는 빈 몸통
            }
        }

        private org.domi.furnace.server.entity.Creeper creeper() {
            if (!(m instanceof org.domi.furnace.server.entity.Creeper c)) throw new IllegalStateException(m.type().name() + " is not a creeper");
            return c;
        }

        @Override public boolean creeperPowered() { check(); return creeper().isPowered(); }

        @Override
        public void setCreeperPowered(boolean powered) {
            if (!writable()) return;
            var c = creeper();
            var level = c.level();
            var cause = powered ? org.domi.furnace.api.event.entity.CreeperPowerEvent.PowerCause.SET_ON : org.domi.furnace.api.event.entity.CreeperPowerEvent.PowerCause.SET_OFF;
            if (level == null || level.gameEvents().creeperPower(c, null, cause)) c.setPowered(powered);
        }

        @Override public int creeperMaxFuse() { check(); return creeper().maxSwell(); }

        @Override public void setCreeperMaxFuse(int ticks) { if (writable()) creeper().setMaxSwell(ticks); }

        @Override public int creeperFuse() { check(); return creeper().swell(); }

        @Override public void setCreeperFuse(int ticks) { if (writable()) creeper().setSwell(ticks); }

        @Override public int creeperExplosionRadius() { check(); return creeper().explosionRadius(); }

        @Override public void setCreeperExplosionRadius(int radius) { if (writable()) creeper().setExplosionRadius(radius); }

        @Override
        public void creeperExplode() {
            if (!writable()) return;
            var c = creeper();
            if (c.level() != null && !c.isRemoved()) c.explodeCreeper();   // 월드 밖 크리퍼는 터질 곳이 없다
        }

        @Override
        public void creeperIgnite(UUID igniter) {
            if (!writable()) return;
            var c = creeper();
            if (igniter != null) {
                var level = c.level();
                Object e = level == null ? null : level.entities().get(igniter);
                c.entityIgniter = e != null ? e : level == null ? null : level.getTargetableByUuid(igniter);
            }
            c.ignite();
        }

        @Override
        public UUID creeperIgniter() { check(); return creeper().igniterUuid(); }

        @Override public boolean creeperIgnited() { check(); return creeper().isIgnited(); }

        @Override public void setCreeperIgnited(boolean ignited) { if (writable()) creeper().setIgnited(ignited); }

        private org.domi.furnace.server.entity.Zombie zombie() {
            if (!(m instanceof org.domi.furnace.server.entity.Zombie z)) throw new IllegalStateException(m.type().name() + " is not a zombie");
            return z;
        }

        @Override public boolean zombieCanBreakDoors() { check(); return zombie().canBreakDoors(); }

        @Override public void setZombieCanBreakDoors(boolean flag) { if (writable()) zombie().setCanBreakDoors(flag); }

        @Override public boolean zombieSupportsBreakingDoors() { check(); return zombie().supportsBreakingDoors(); }

        @Override public boolean zombieDrowning() { check(); return zombie().isUnderWaterConverting(); }

        @Override public int zombieConversionTime() { check(); return zombie().conversionTime(); }

        @Override public void startZombieDrowning(int ticks) { if (writable()) zombie().startUnderWaterConversion(ticks); }

        @Override public void stopZombieDrowning() { if (writable()) zombie().stopDrowning(); }

        @Override public boolean zombieBurnsInDay() { check(); return zombie().sunSensitive(); }

        @Override public void setZombieBurnsInDay(boolean burn) { if (writable()) zombie().setShouldBurnInDay(burn); }

        private org.domi.furnace.server.entity.ZombieVillager zombieVillager() {
            if (!(m instanceof org.domi.furnace.server.entity.ZombieVillager z)) throw new IllegalStateException(m.type().name() + " is not a zombie villager");
            return z;
        }

        @Override public boolean villagerCureConverting() { check(); return zombieVillager().isConverting(); }

        @Override public int villagerCureTime() { check(); return zombieVillager().villagerConversionTime(); }

        @Override
        public void setVillagerCureTime(int ticks, boolean broadcast) {
            if (!writable()) return;
            var z = zombieVillager();
            if (ticks < 0) z.stopConverting();
            else z.startConverting(null, ticks, broadcast);
        }

        @Override public UUID villagerCurePlayer() { check(); return zombieVillager().conversionStarter(); }

        @Override public void setVillagerCurePlayer(UUID player) { if (writable()) zombieVillager().setConversionStarter(player); }

        private org.domi.furnace.server.entity.NeutralMob neutral() {
            if (!(m instanceof org.domi.furnace.server.entity.NeutralMob n)) throw new IllegalStateException(m.type().name() + " is not a neutral mob");
            return n;
        }

        @Override public int angerTime() { check(); return neutral().getRemainingPersistentAngerTime(); }

        @Override public void setAngerTime(int ticks) { if (writable()) neutral().setRemainingPersistentAngerTime(ticks); }

        @Override
        public void setAngry(boolean angry) {
            if (!writable()) return;
            if (angry) neutral().startPersistentAngerTimer();
            else neutral().stopBeingAngry();
        }

        private static String mc(String k) { return k.indexOf(':') < 0 ? "minecraft:" + k : k; }

        private static String bare(String key) {
            if (!key.startsWith("minecraft:")) throw new IllegalArgumentException("unknown key " + key);
            return key.substring("minecraft:".length());
        }

        private int[] villagerData() {
            if (m instanceof org.domi.furnace.server.entity.Villager v) return v.villagerData();
            if (m instanceof org.domi.furnace.server.entity.ZombieVillager z) return z.villagerData();
            throw new IllegalStateException(m.type().name() + " has no villager data");
        }

        /** 주민 자료 바꾸기(바닐라 setVillagerData — 직업이 바뀌면 거래표를 지운다). */
        private void setVillagerData(int type, int profession, int level) {
            String t = org.domi.furnace.server.entity.Villager.TYPES.get(type), p = org.domi.furnace.server.entity.Villager.PROFESSIONS.get(profession);
            if (m instanceof org.domi.furnace.server.entity.Villager v) v.setVillagerData(t, p, level);
            else if (m instanceof org.domi.furnace.server.entity.ZombieVillager z) z.setVillagerData(t, p, level);
            else throw new IllegalStateException(m.type().name() + " has no villager data");
        }

        private static int index(java.util.List<String> names, String key) {
            int i = names.indexOf(bare(key));
            if (i < 0) throw new IllegalArgumentException("unknown key " + key);
            return i;
        }

        @Override public String villagerProfession() { check(); return mc(org.domi.furnace.server.entity.Villager.PROFESSIONS.get(villagerData()[1])); }

        @Override
        public void setVillagerProfession(String key) {
            int p = index(org.domi.furnace.server.entity.Villager.PROFESSIONS, key);
            if (!writable()) return;
            int[] d = villagerData();
            setVillagerData(d[0], p, d[2]);
        }

        @Override public String villagerType() { check(); return mc(org.domi.furnace.server.entity.Villager.TYPES.get(villagerData()[0])); }

        @Override
        public void setVillagerType(String key) {
            int t = index(org.domi.furnace.server.entity.Villager.TYPES, key);
            if (!writable()) return;
            int[] d = villagerData();
            setVillagerData(t, d[1], d[2]);
        }

        @Override public int villagerLevel() { check(); return villagerData()[2]; }

        @Override
        public void setVillagerLevel(int level) {
            if (!writable()) return;
            int[] d = villagerData();
            setVillagerData(d[0], d[1], level);
        }

        private org.domi.furnace.server.entity.Villager villager() {
            if (!(m instanceof org.domi.furnace.server.entity.Villager v)) throw new IllegalStateException(m.type().name() + " is not a villager");
            return v;
        }

        private org.domi.furnace.server.trade.Merchant merchant() {
            if (!(m instanceof org.domi.furnace.server.trade.Merchant t)) throw new IllegalStateException(m.type().name() + " is not a merchant");
            return t;
        }

        @Override
        public java.util.List<org.domi.furnace.api.entity.MerchantRecipe> merchantRecipes() {
            check();
            var items = host.core().world().itemRegistry();
            var out = new java.util.ArrayList<org.domi.furnace.api.entity.MerchantRecipe>();
            for (var o : merchant().offers()) out.add(EntityHandle.MerchantHandle.toApi(o, items));
            return out;
        }

        @Override
        public void setMerchantRecipes(java.util.List<org.domi.furnace.api.entity.MerchantRecipe> recipes) {
            var items = host.core().world().itemRegistry();
            var offers = new org.domi.furnace.server.trade.MerchantOffers();
            for (var r : recipes) offers.add(EntityHandle.MerchantHandle.toServer(r, items));
            if (!writable()) return;
            merchant();
            // 바닐라 getOffers 는 비어 있으면 거래표를 만든다(난수 소비) — 통째로 바꿀 때는 그 경로를 거치지 않는다
            if (m instanceof org.domi.furnace.server.entity.Villager v) v.setOffers(offers);
            else if (m instanceof org.domi.furnace.server.entity.WanderingTrader t) t.setOffers(offers);
        }

        @Override
        public void resetMerchantOffers() {
            if (!writable()) return;
            merchant();
            // Paper AbstractVillager.resetOffers: offers = null 로 두고 getOffers 로 다시 만든다
            if (m instanceof org.domi.furnace.server.entity.Villager v) { v.setOffers(null); v.offers(); }
            else if (m instanceof org.domi.furnace.server.entity.WanderingTrader t) { t.setOffers(null); t.offers(); }
        }

        @Override
        public java.util.UUID merchantTrader() {
            check();
            var p = merchant().tradingPlayer();
            var sp = p == null ? null : p.entityPlayer();
            return sp == null ? null : sp.uuid();
        }

        @Override public int villagerXp() { check(); return villager().villagerXp(); }

        @Override public void setVillagerXp(int xp) { if (writable()) villager().overrideXp(xp); }

        @Override
        public int collarColor() {
            check();
            if (m instanceof org.domi.furnace.server.entity.Wolf w) return w.getCollarColor().id();
            if (m instanceof org.domi.furnace.server.entity.Cat c) return c.getCollarColor().id();
            throw new IllegalStateException(m.type().name() + " has no collar");
        }

        @Override
        public void setCollarColor(int color) {
            if (!writable()) return;
            var d = org.domi.furnace.server.entity.DyeColor.byId(color);
            if (m instanceof org.domi.furnace.server.entity.Wolf w) w.setCollarColor(d);
            else if (m instanceof org.domi.furnace.server.entity.Cat c) c.setCollarColor(d);
            else throw new IllegalStateException(m.type().name() + " has no collar");
        }

        private org.domi.furnace.server.entity.Cat cat() {
            if (!(m instanceof org.domi.furnace.server.entity.Cat c)) throw new IllegalStateException(m.type().name() + " is not a cat");
            return c;
        }

        @Override public String catVariant() { check(); return mc(org.domi.furnace.server.entity.Cat.variantName(cat().variant())); }

        @Override
        public void setCatVariant(String key) {
            int i = org.domi.furnace.server.entity.Cat.variantIndex(bare(key));
            if (i < 0) throw new IllegalArgumentException("unknown key " + key);
            if (writable()) cat().setVariant(i);
        }

        @Override public boolean catLying() { check(); return cat().isLying(); }

        @Override public void setCatLying(boolean lying) { if (writable()) cat().setLying(lying); }

        @Override public boolean catHeadUp() { check(); return cat().isRelaxStateOne(); }

        @Override public void setCatHeadUp(boolean up) { if (writable()) cat().setRelaxStateOne(up); }

        private org.domi.furnace.server.entity.Wolf wolf() {
            if (!(m instanceof org.domi.furnace.server.entity.Wolf w)) throw new IllegalStateException(m.type().name() + " is not a wolf");
            return w;
        }

        @Override public String wolfVariant() { check(); return org.domi.furnace.server.entity.Wolf.variantName(wolf().getVariant()); }

        @Override
        public void setWolfVariant(String key) {
            int i = org.domi.furnace.server.entity.Wolf.variantIndex(key);
            if (i < 0) throw new IllegalArgumentException("unknown wolf variant " + key);
            if (writable()) wolf().setVariant(i);
        }

        @Override public boolean wolfWet() { check(); return wolf().isWet(); }

        @Override public float wolfTailAngle() { check(); return wolf().getTailAngle(); }

        @Override public boolean wolfInterested() { check(); return wolf().isInterested(); }

        @Override public void setWolfInterested(boolean interested) { if (writable()) wolf().setIsInterested(interested); }

        @Override
        public boolean sitting() {
            check();
            if (m instanceof org.domi.furnace.server.entity.TamableAnimal t) return t.isInSittingPose();
            if (m instanceof org.domi.furnace.server.entity.Fox f) return f.isSitting();
            if (m instanceof org.domi.furnace.server.entity.Panda p) return p.isSitting();
            if (m instanceof org.domi.furnace.server.entity.Camel c) return c.getPose() == org.domi.furnace.server.entity.Entity.POSE_SITTING;
            throw new IllegalStateException(m.type().name() + " cannot sit");
        }

        @Override
        public void setSitting(boolean sitting) {
            if (!writable()) return;
            if (m instanceof org.domi.furnace.server.entity.TamableAnimal t) {   // Paper CraftTameableAnimal: 자세(이벤트) 뒤 명령
                t.setInSittingPose(sitting);
                t.setOrderedToSit(sitting);
            } else if (m instanceof org.domi.furnace.server.entity.Fox f) f.setSitting(sitting);
            else if (m instanceof org.domi.furnace.server.entity.Panda p) p.sit(sitting);
            else if (m instanceof org.domi.furnace.server.entity.Camel c) {
                if (sitting) c.sitDown();
                else c.standUp();
            } else throw new IllegalStateException(m.type().name() + " cannot sit");
        }

        private org.domi.furnace.server.entity.IronGolem asIronGolem() {
            if (!(m instanceof org.domi.furnace.server.entity.IronGolem x)) throw new IllegalStateException(m.type().name() + " is not a IronGolem");
            return x;
        }

        @Override public boolean ironGolemPlayerCreated() { check(); var x = asIronGolem(); return x.isPlayerCreated(); }

        @Override public void setIronGolemPlayerCreated(boolean v) { if (writable()) asIronGolem().setPlayerCreated(v); }

        private org.domi.furnace.server.entity.GlowSquid asGlowSquid() {
            if (!(m instanceof org.domi.furnace.server.entity.GlowSquid x)) throw new IllegalStateException(m.type().name() + " is not a GlowSquid");
            return x;
        }

        @Override public int glowSquidDarkTicks() { check(); var x = asGlowSquid(); return x.getDarkTicksRemaining(); }

        @Override public void setGlowSquidDarkTicks(int v) { if (writable()) asGlowSquid().setDarkTicks(v); }

        private org.domi.furnace.server.entity.Camel asCamel() {
            if (!(m instanceof org.domi.furnace.server.entity.Camel x)) throw new IllegalStateException(m.type().name() + " is not a Camel");
            return x;
        }

        @Override public boolean camelDashing() { check(); var x = asCamel(); return x.isDashing(); }

        @Override public void setCamelDashing(boolean v) { if (writable()) asCamel().setDashing(v); }

        private org.domi.furnace.server.entity.PolarBear asPolarBear() {
            if (!(m instanceof org.domi.furnace.server.entity.PolarBear x)) throw new IllegalStateException(m.type().name() + " is not a PolarBear");
            return x;
        }

        @Override public boolean polarBearStanding() { check(); var x = asPolarBear(); return x.isStanding(); }

        @Override public void setPolarBearStanding(boolean v) { if (writable()) asPolarBear().setStanding(v); }

        private org.domi.furnace.server.entity.Pufferfish asPufferfish() {
            if (!(m instanceof org.domi.furnace.server.entity.Pufferfish x)) throw new IllegalStateException(m.type().name() + " is not a Pufferfish");
            return x;
        }

        @Override public int pufferfishPuffState() { check(); var x = asPufferfish(); return x.getPuffState(); }

        @Override public void setPufferfishPuffState(int v) { if (writable()) asPufferfish().setPuffState(v); }

        private org.domi.furnace.server.entity.SnowGolem asSnowGolem() {
            if (!(m instanceof org.domi.furnace.server.entity.SnowGolem x)) throw new IllegalStateException(m.type().name() + " is not a SnowGolem");
            return x;
        }

        @Override public boolean snowGolemDerp() { check(); var x = asSnowGolem(); return !x.hasPumpkin(); }

        @Override public void setSnowGolemDerp(boolean v) { if (writable()) asSnowGolem().setPumpkin(!v); }

        private org.domi.furnace.server.entity.Strider asStrider() {
            if (!(m instanceof org.domi.furnace.server.entity.Strider x)) throw new IllegalStateException(m.type().name() + " is not a Strider");
            return x;
        }

        @Override public boolean striderShivering() { check(); var x = asStrider(); return x.isSuffocating(); }

        @Override public void setStriderShivering(boolean v) { if (writable()) asStrider().setSuffocating(v); }

        private org.domi.furnace.server.entity.Vindicator asVindicator() {
            if (!(m instanceof org.domi.furnace.server.entity.Vindicator x)) throw new IllegalStateException(m.type().name() + " is not a Vindicator");
            return x;
        }

        @Override public boolean vindicatorJohnny() { check(); var x = asVindicator(); return x.isJohnny(); }

        @Override public void setVindicatorJohnny(boolean v) { if (writable()) asVindicator().setJohnny(v); }

        private org.domi.furnace.server.entity.Zoglin asZoglin() {
            if (!(m instanceof org.domi.furnace.server.entity.Zoglin x)) throw new IllegalStateException(m.type().name() + " is not a Zoglin");
            return x;
        }

        @Override public boolean zoglinBaby() { check(); var x = asZoglin(); return x.isBaby(); }

        @Override public void setZoglinBaby(boolean v) { if (writable()) asZoglin().setBaby(v); }

        private org.domi.furnace.server.entity.SpellcasterIllager asSpellcaster() {
            if (!(m instanceof org.domi.furnace.server.entity.SpellcasterIllager x)) throw new IllegalStateException(m.type().name() + " is not a SpellcasterIllager");
            return x;
        }

        private org.domi.furnace.server.entity.Evoker asEvoker() {
            if (!(m instanceof org.domi.furnace.server.entity.Evoker x)) throw new IllegalStateException(m.type().name() + " is not a Evoker");
            return x;
        }

        @Override public int spellcasterSpell() { check(); return asSpellcaster().currentSpell().ordinal(); }

        @Override
        public void setSpellcasterSpell(int ordinal) {
            if (writable()) asSpellcaster().setIsCastingSpell(org.domi.furnace.server.entity.SpellcasterIllager.IllagerSpell.values()[ordinal]);
        }

        @Override
        public UUID evokerWololoTarget() {
            check();
            var s = asEvoker().getWololoTarget();
            return s == null ? null : s.uuid();
        }

        @Override
        public void setEvokerWololoTarget(UUID sheep) {
            if (!writable()) return;
            Object s = sheep == null ? null : m.level().getTargetableByUuid(sheep);
            asEvoker().setWololoTarget(s instanceof org.domi.furnace.server.entity.Sheep x ? x : null);
        }

        private org.domi.furnace.server.entity.Chicken asChicken() {
            if (!(m instanceof org.domi.furnace.server.entity.Chicken x)) throw new IllegalStateException(m.type().name() + " is not a Chicken");
            return x;
        }

        private org.domi.furnace.server.entity.Endermite asEndermite() {
            if (!(m instanceof org.domi.furnace.server.entity.Endermite x)) throw new IllegalStateException(m.type().name() + " is not a Endermite");
            return x;
        }

        private org.domi.furnace.server.entity.Ghast asGhast() {
            if (!(m instanceof org.domi.furnace.server.entity.Ghast x)) throw new IllegalStateException(m.type().name() + " is not a Ghast");
            return x;
        }

        private org.domi.furnace.server.entity.Ocelot asOcelot() {
            if (!(m instanceof org.domi.furnace.server.entity.Ocelot x)) throw new IllegalStateException(m.type().name() + " is not a Ocelot");
            return x;
        }

        private org.domi.furnace.server.entity.Rabbit asRabbit() {
            if (!(m instanceof org.domi.furnace.server.entity.Rabbit x)) throw new IllegalStateException(m.type().name() + " is not a Rabbit");
            return x;
        }

        private org.domi.furnace.server.entity.Parrot asParrot() {
            if (!(m instanceof org.domi.furnace.server.entity.Parrot x)) throw new IllegalStateException(m.type().name() + " is not a Parrot");
            return x;
        }

        @Override public int chickenEggLayTime() { check(); var x = asChicken(); return x.eggTime(); }

        @Override public void setChickenEggLayTime(int v) { if (writable()) asChicken().setEggTime(v); }

        @Override public boolean chickenJockey() { check(); var x = asChicken(); return x.isChickenJockey(); }

        @Override public void setChickenJockey(boolean v) { if (writable()) asChicken().setChickenJockey(v); }

        @Override public int endermiteLifetime() { check(); var x = asEndermite(); return x.life(); }

        @Override public void setEndermiteLifetime(int v) { if (writable()) asEndermite().setLife(v); }

        @Override public int ghastExplosionPower() { check(); var x = asGhast(); return x.getExplosionPower(); }

        @Override public void setGhastExplosionPower(int v) { if (writable()) asGhast().setExplosionPower(v); }

        @Override public boolean ghastCharging() { check(); var x = asGhast(); return x.isCharging(); }

        @Override public void setGhastCharging(boolean v) { if (writable()) asGhast().setCharging(v); }

        @Override public boolean ocelotTrusting() { check(); var x = asOcelot(); return x.isTrusting(); }

        @Override public void setOcelotTrusting(boolean v) { if (writable()) asOcelot().setTrusting(v); }

        @Override public int rabbitMoreCarrotTicks() { check(); var x = asRabbit(); return x.moreCarrotTicks(); }

        @Override public void setRabbitMoreCarrotTicks(int v) { if (writable()) asRabbit().setMoreCarrotTicks(v); }

        @Override public int rabbitVariant() { check(); var x = asRabbit(); return x.getVariant(); }

        @Override public void setRabbitVariant(int v) { if (writable()) asRabbit().setVariant(v); }

        @Override public boolean parrotDancing() { check(); return asParrot().isPartyParrot(); }

        @Override public int parrotVariant() { check(); var x = asParrot(); return x.getVariant(); }

        @Override public void setParrotVariant(int v) { if (writable()) asParrot().setVariant(v); }

        private org.domi.furnace.server.entity.Panda panda() {
            if (!(m instanceof org.domi.furnace.server.entity.Panda p)) throw new IllegalStateException(m.type().name() + " is not a panda");
            return p;
        }

        private static org.domi.furnace.server.entity.Panda.Gene gene(int i) {
            if (i < 0 || i >= org.domi.furnace.server.entity.Panda.Gene.values().length) throw new IllegalArgumentException("gene " + i);
            return org.domi.furnace.server.entity.Panda.Gene.values()[i];
        }

        @Override public int pandaMainGene() { check(); return panda().getMainGene().ordinal(); }
        @Override public void setPandaMainGene(int g) { var v = gene(g); if (writable()) panda().setMainGene(v); }
        @Override public int pandaHiddenGene() { check(); return panda().getHiddenGene().ordinal(); }
        @Override public void setPandaHiddenGene(int g) { var v = gene(g); if (writable()) panda().setHiddenGene(v); }
        @Override public int pandaCombinedGene() { check(); return panda().getVariant().ordinal(); }
        @Override public int pandaSneezeTicks() { check(); return panda().getSneezeCounter(); }
        @Override public void setPandaSneezeTicks(int t) { if (writable()) panda().setSneezeCounter(t); }
        @Override public int pandaEatTicks() { check(); return panda().getEatCounter(); }
        @Override public void setPandaEatTicks(int t) { if (writable()) panda().setEatCounter(t); }
        @Override public int pandaUnhappyTicks() { check(); return panda().getUnhappyCounter(); }
        @Override public void setPandaUnhappyTicks(int t) { if (writable()) panda().setUnhappyCounter(t); }
        @Override public boolean pandaRolling() { check(); return panda().isRolling(); }
        @Override public void setPandaRolling(boolean b) { if (writable()) panda().roll(b); }
        @Override public boolean pandaSneezing() { check(); return panda().isSneezing(); }
        @Override public void setPandaSneezing(boolean b) { if (writable()) panda().sneeze(b); }
        @Override public boolean pandaOnBack() { check(); return panda().isOnBack(); }
        @Override public void setPandaOnBack(boolean b) { if (writable()) panda().setOnBack(b); }
        @Override public boolean pandaEating() { check(); return panda().isEating(); }
        @Override public void setPandaEating(boolean b) { if (writable()) panda().eat(b); }
        @Override public boolean pandaScared() { check(); return panda().level() != null && panda().isScared(); }

        private org.domi.furnace.server.entity.Bee bee() {
            if (!(m instanceof org.domi.furnace.server.entity.Bee b)) throw new IllegalStateException(m.type().name() + " is not a bee");
            return b;
        }

        private static org.domi.furnace.api.world.BlockPos api(org.domi.furnace.server.block.Pos p) {
            return p == null ? null : new org.domi.furnace.api.world.BlockPos(p.x(), p.y(), p.z());
        }

        private static org.domi.furnace.server.block.Pos pos(org.domi.furnace.api.world.BlockPos p) {
            return p == null ? null : new org.domi.furnace.server.block.Pos(p.x(), p.y(), p.z());
        }

        @Override public org.domi.furnace.api.world.BlockPos beeHive() { check(); return api(bee().getHivePos()); }
        @Override public void setBeeHive(org.domi.furnace.api.world.BlockPos p) { if (writable()) bee().setHivePos(pos(p)); }
        @Override public org.domi.furnace.api.world.BlockPos beeFlower() { check(); return api(bee().getSavedFlowerPos()); }
        @Override public void setBeeFlower(org.domi.furnace.api.world.BlockPos p) { if (writable()) bee().setSavedFlowerPos(pos(p)); }
        @Override public boolean beeNectar() { check(); return bee().hasNectar(); }
        @Override public void setBeeNectar(boolean b) { if (writable()) bee().setHasNectar(b); }
        @Override public boolean beeStung() { check(); return bee().hasStung(); }
        @Override public void setBeeStung(boolean b) { if (writable()) bee().setHasStung(b); }
        @Override public int beeHiveCooldown() { check(); return bee().getStayOutOfHiveCountdown(); }
        @Override public void setBeeHiveCooldown(int t) { if (writable()) bee().setStayOutOfHiveCountdown(t); }
        @Override public Boolean beeRollingOverride() { check(); return bee().rollingOverride(); }
        @Override public void setBeeRollingOverride(Boolean v) { if (writable()) bee().setRollingOverride(v); }
        @Override public boolean beeRolling() { check(); return bee().isRolling(); }
        @Override public int beeCropsGrown() { check(); return bee().getCropsGrownSincePollination(); }
        @Override public void setBeeCropsGrown(int n) { if (writable()) bee().setCropsGrownSincePollination(n); }
        @Override public int beeTicksSincePollination() { check(); return bee().ticksWithoutNectarSinceExitingHive(); }
        @Override public void setBeeTicksSincePollination(int t) { if (writable()) bee().setTicksWithoutNectarSinceExitingHive(t); }

        private org.domi.furnace.server.entity.Fox fox() {
            if (!(m instanceof org.domi.furnace.server.entity.Fox f)) throw new IllegalStateException(m.type().name() + " is not a fox");
            return f;
        }

        @Override public int foxType() { check(); return fox().foxTypeId(); }
        @Override
        public void setFoxType(int t) {
            if (t != 0 && t != 1) throw new IllegalArgumentException("fox type " + t);
            if (writable()) fox().setFoxType(t);
        }
        @Override public boolean foxCrouching() { check(); return fox().isCrouching(); }
        @Override public void setFoxCrouching(boolean b) { if (writable()) fox().setIsCrouching(b); }
        @Override public boolean foxSleeping() { check(); return fox().isSleeping(); }
        @Override public void setFoxSleeping(boolean b) { if (writable()) fox().setSleeping(b); }
        @Override public UUID foxTrusted(int slot) { check(); return fox().trustedSlot(slot); }
        @Override public void setFoxTrusted(int slot, UUID id) { if (writable()) fox().setTrustedSlot(slot, id); }
        @Override public boolean foxFaceplanted() { check(); return fox().isFaceplanted(); }
        @Override public void setFoxFaceplanted(boolean b) { if (writable()) fox().setFaceplanted(b); }
        @Override public boolean foxInterested() { check(); return fox().isInterested(); }
        @Override public void setFoxInterested(boolean b) { if (writable()) fox().setIsInterested(b); }
        @Override public boolean foxLeaping() { check(); return fox().isPouncing(); }
        @Override public void setFoxLeaping(boolean b) { if (writable()) fox().setPouncing(b); }
        @Override public boolean foxDefending() { check(); return fox().isDefending(); }
        @Override public void setFoxDefending(boolean b) { if (writable()) fox().setDefending(b); }

        private org.domi.furnace.server.entity.Enderman enderman() {
            if (!(m instanceof org.domi.furnace.server.entity.Enderman e)) throw new IllegalStateException(m.type().name() + " is not an enderman");
            return e;
        }

        @Override
        public org.domi.furnace.api.world.BlockData endermanCarried() {
            check();
            Integer state = enderman().getCarriedBlock();
            return state == null ? null : ApiConvert.block(state, host.core().world().blockRegistry());
        }

        @Override
        public void setEndermanCarried(org.domi.furnace.api.world.BlockData data) {
            Integer state = data == null ? null : ApiConvert.stateId(data, host.core().world().blockRegistry());
            if (writable()) enderman().setCarriedBlock(state);
        }

        @Override public boolean endermanScreaming() { check(); return enderman().isCreepy(); }
        @Override public void setEndermanScreaming(boolean b) { if (writable()) enderman().setCreepy(b); }
        @Override public boolean endermanStaredAt() { check(); return enderman().hasBeenStaredAt(); }
        @Override public void setEndermanStaredAt(boolean b) { if (writable()) enderman().setHasBeenStaredAt(b); }

        /** 바닐라 teleport — 월드 밖 엔더맨은 순간이동하지 않는다(false). */
        @Override
        public boolean endermanTeleport() {
            check();
            if (m.level() == null || !writable()) return false;
            return enderman().teleport();
        }

        @Override
        public boolean endermanTeleportTowards(UUID target) {
            check();
            var level = m.level();
            if (level == null || !writable()) return false;
            var t = level.getTargetableByUuid(target);
            if (t instanceof Entity e) return enderman().teleportTowardsEntity(e);
            if (t instanceof org.domi.furnace.server.entity.Player p) return enderman().teleportTowardsPlayer(p);
            return false;
        }

        @Override
        public void rangedAttack(UUID target, float charge) {
            check();
            var level = m.level();
            if (level == null || !writable()) return;
            if (!(m instanceof org.domi.furnace.server.entity.RangedAttackMob r)) throw new IllegalStateException(m.type().name() + " is not a RangedAttackMob");
            var t = level.getTargetableByUuid(target);
            if (t != null) r.performRangedAttack(t, charge);
        }

        @Override public String lootTable() { check(); return m.deathLootTable() != null ? m.deathLootTable() : m.lootTable(); }

        @Override public void setLootTable(String key) { if (writable()) m.setDeathLootTable(key); }

        @Override public long lootSeed() { check(); return m.deathLootTableSeed(); }

        @Override public void setLootSeed(long seed) { if (writable()) m.setDeathLootTableSeed(seed); }

        // ---- 길찾기(Paper PaperPathfinder 몸통)

        private MobPathImpl path(org.domi.furnace.server.entity.ai.navigation.Path p) { return p == null ? null : new MobPathImpl(p, this::check); }

        @Override
        public org.domi.furnace.api.entity.MobPath currentPath() {
            check();
            var p = m.getNavigation().getPath();
            return p != null && !p.isDone() ? path(p) : null;
        }

        @Override public org.domi.furnace.api.entity.MobPath findPath(double x, double y, double z) { check(); return path(m.getNavigation().createPath(x, y, z, 0)); }

        @Override
        public org.domi.furnace.api.entity.MobPath findPathTo(UUID target) {
            check();
            var t = m.level().getTargetableByUuid(target);
            return t == null ? null : path(m.getNavigation().createPath(t, 0));
        }

        @Override
        public boolean followPath(org.domi.furnace.api.entity.MobPath p, double speed) {
            check();
            if (!(p instanceof MobPathImpl impl)) throw new IllegalArgumentException("path was not made by the server");
            return writable() && m.getNavigation().moveTo(impl.path, speed);
        }

        @Override public void stopPathfinding() { if (writable()) m.getNavigation().stop(); }

        @Override
        public boolean pathOption(int option) {
            check();
            var n = m.getNavigation().getNodeEvaluator();
            return switch (option) { case 0 -> n.canOpenDoors(); case 1 -> n.canPassDoors(); case 2 -> n.canFloat(); default -> throw new IllegalArgumentException("option " + option); };
        }

        @Override
        public void setPathOption(int option, boolean value) {
            var n = m.getNavigation().getNodeEvaluator();
            if (!writable()) return;
            switch (option) { case 0 -> n.setCanOpenDoors(value); case 1 -> n.setCanPassDoors(value); case 2 -> n.setCanFloat(value); default -> throw new IllegalArgumentException("option " + option); }
        }

        @Override public UUID leashHolder() { check(); return leashHolderOf(m); }

        @Override public boolean unleash() { check(); return writable() && unleashOf(m); }

        @Override public boolean leashTo(UUID holder) { check(); return writable() && leashToOf(m, holder); }

        private org.domi.furnace.server.entity.Slime asSlime() {
            if (!(m instanceof org.domi.furnace.server.entity.Slime x)) throw new IllegalStateException(m.type().name() + " is not a Slime");
            return x;
        }

        @Override public int slimeSize() { check(); var x = asSlime(); return x.getSize(); }

        @Override public void setSlimeSize(int v) { if (writable()) { var x = asSlime(); x.setSize(v, x.isAlive()); } }

        @Override public boolean slimeCanWander() { check(); var x = asSlime(); return x.canWander(); }

        @Override public void setSlimeCanWander(boolean v) { if (writable()) { var x = asSlime(); x.setWander(v); } }

        private org.domi.furnace.server.entity.Tadpole asTadpole() {
            if (!(m instanceof org.domi.furnace.server.entity.Tadpole x)) throw new IllegalStateException(m.type().name() + " is not a Tadpole");
            return x;
        }

        @Override public int tadpoleAge() { check(); var x = asTadpole(); return x.age(); }

        @Override public void setTadpoleAge(int v) { if (writable()) { var x = asTadpole(); x.setAgeRaw(v); } }

        @Override public boolean tadpoleAgeLocked() { check(); var x = asTadpole(); return x.ageLocked(); }

        @Override public void setTadpoleAgeLocked(boolean v) { if (writable()) { var x = asTadpole(); x.setAgeLocked(v); } }

        private org.domi.furnace.server.entity.Salmon asSalmon() {
            if (!(m instanceof org.domi.furnace.server.entity.Salmon x)) throw new IllegalStateException(m.type().name() + " is not a Salmon");
            return x;
        }

        @Override public String salmonVariant() { check(); var x = asSalmon(); return x.variant(); }

        @Override public void setSalmonVariant(String name) { if (writable()) { var x = asSalmon(); x.setVariant(name); } }

        private org.domi.furnace.server.entity.Axolotl asAxolotl() {
            if (!(m instanceof org.domi.furnace.server.entity.Axolotl x)) throw new IllegalStateException(m.type().name() + " is not a Axolotl");
            return x;
        }

        @Override public boolean axolotlPlayingDead() { check(); var x = asAxolotl(); return x.isPlayingDead(); }

        @Override public void setAxolotlPlayingDead(boolean v) { if (writable()) { var x = asAxolotl(); x.setPlayingDead(v); } }

        @Override public int axolotlVariant() { check(); var x = asAxolotl(); return x.variant(); }

        @Override public void setAxolotlVariant(int v) { if (writable()) { var x = asAxolotl(); x.setVariant(v); } }

        private org.domi.furnace.server.entity.Bat asBat() {
            if (!(m instanceof org.domi.furnace.server.entity.Bat x)) throw new IllegalStateException(m.type().name() + " is not a Bat");
            return x;
        }

        @Override public boolean batAwake() { check(); var x = asBat(); return !x.isResting(); }

        @Override public void setBatAwake(boolean v) { if (writable()) { var x = asBat(); x.setResting(!v); } }

        @Override public org.domi.furnace.api.world.BlockPos batTarget() { check(); var x = asBat(); return x.targetPosition() == null ? null : new org.domi.furnace.api.world.BlockPos(x.targetPosition().x(), x.targetPosition().y(), x.targetPosition().z()); }

        @Override public void setBatTarget(org.domi.furnace.api.world.BlockPos v) { if (writable()) { var x = asBat(); x.setTargetPosition(v == null ? null : new org.domi.furnace.server.block.Pos(v.x(), v.y(), v.z())); } }

        private org.domi.furnace.server.entity.AbstractSkeleton asAbstractSkeleton() {
            if (!(m instanceof org.domi.furnace.server.entity.AbstractSkeleton x)) throw new IllegalStateException(m.type().name() + " is not a AbstractSkeleton");
            return x;
        }

        @Override public boolean skeletonShouldBurnInDay() { check(); var x = asAbstractSkeleton(); return x.shouldBurnInDay(); }

        @Override public void setSkeletonShouldBurnInDay(boolean v) { if (writable()) { var x = asAbstractSkeleton(); x.setShouldBurnInDay(v); } }

        private org.domi.furnace.server.entity.Skeleton asSkeleton() {
            if (!(m instanceof org.domi.furnace.server.entity.Skeleton x)) throw new IllegalStateException(m.type().name() + " is not a Skeleton");
            return x;
        }

        @Override public boolean skeletonConverting() { check(); var x = asSkeleton(); return x.isFreezeConverting(); }

        @Override public int skeletonConversionTime() { check(); var x = asSkeleton(); return x.conversionTime(); }

        @Override public void setSkeletonConversionTime(int v) { if (writable()) { var x = asSkeleton(); x.setConversionTime(v); } }

        @Override public int skeletonInPowderedSnowTime() { check(); var x = asSkeleton(); return x.inPowderSnowTime(); }

        private org.domi.furnace.server.entity.Shulker asShulker() {
            if (!(m instanceof org.domi.furnace.server.entity.Shulker x)) throw new IllegalStateException(m.type().name() + " is not a Shulker");
            return x;
        }

        @Override public int shulkerColor() { check(); var x = asShulker(); return x.colorId(); }

        @Override public void setShulkerColor(int v) { if (writable()) { var x = asShulker(); x.setColorId(v); } }

        @Override public int shulkerPeek() { check(); var x = asShulker(); return x.rawPeekAmount(); }

        @Override public void setShulkerPeek(int v) { if (writable()) { var x = asShulker(); x.setRawPeekAmount(v); } }

        @Override public int shulkerAttachFace() { check(); var x = asShulker(); return x.getAttachFace(); }

        @Override public void setShulkerAttachFace(int v) { if (writable()) { var x = asShulker(); x.setAttachFace(v); } }

        private org.domi.furnace.server.entity.Vex asVex() {
            if (!(m instanceof org.domi.furnace.server.entity.Vex x)) throw new IllegalStateException(m.type().name() + " is not a Vex");
            return x;
        }

        @Override public java.util.UUID vexSummoner() { check(); var x = asVex(); return x.getOwner() == null ? null : x.getOwner().uuid(); }

        @Override public void setVexSummoner(java.util.UUID v) { if (writable()) { var x = asVex(); Object o = v == null ? null : m.level().getTargetableByUuid(v); x.setOwner(o instanceof org.domi.furnace.server.entity.Mob mob ? mob : null); } }

        @Override public org.domi.furnace.api.world.BlockPos vexBound() { check(); var x = asVex(); return x.getBoundOrigin() == null ? null : new org.domi.furnace.api.world.BlockPos(x.getBoundOrigin().x(), x.getBoundOrigin().y(), x.getBoundOrigin().z()); }

        @Override public void setVexBound(org.domi.furnace.api.world.BlockPos v) { if (writable()) { var x = asVex(); x.setBoundOrigin(v == null ? null : new org.domi.furnace.server.block.Pos(v.x(), v.y(), v.z())); } }

        @Override public boolean vexCharging() { check(); var x = asVex(); return x.isCharging(); }

        @Override public void setVexCharging(boolean v) { if (writable()) { var x = asVex(); x.setIsCharging(v); } }

        @Override public boolean vexHasLimitedLife() { check(); var x = asVex(); return x.hasLimitedLife(); }

        @Override public void setVexHasLimitedLife(boolean v) { if (writable()) { var x = asVex(); x.setHasLimitedLife(v); } }

        @Override public int vexLimitedLifeTicks() { check(); var x = asVex(); return x.limitedLifeTicks(); }

        @Override public void setVexLimitedLifeTicks(int v) { if (writable()) { var x = asVex(); x.setLimitedLifeTicks(v); } }

        @Override public int vexLifeTicks() { check(); var x = asVex(); return x.limitedLifeTicks(); }

        @Override public void setVexLifeTicks(int v) { if (writable()) { var x = asVex(); x.setLifeTicks(v); } }

        private org.domi.furnace.server.entity.Ravager asRavager() {
            if (!(m instanceof org.domi.furnace.server.entity.Ravager x)) throw new IllegalStateException(m.type().name() + " is not a Ravager");
            return x;
        }

        @Override public int ravagerAttackTicks() { check(); var x = asRavager(); return x.getAttackTick(); }

        @Override public void setRavagerAttackTicks(int v) { if (writable()) { var x = asRavager(); x.setAttackTick(v); } }

        @Override public int ravagerRoarTicks() { check(); var x = asRavager(); return x.getRoarTick(); }

        @Override public void setRavagerRoarTicks(int v) { if (writable()) { var x = asRavager(); x.setRoarTick(v); } }

        @Override public int ravagerStunnedTicks() { check(); var x = asRavager(); return x.getStunnedTick(); }

        @Override public void setRavagerStunnedTicks(int v) { if (writable()) { var x = asRavager(); x.setStunnedTick(v); } }

        private org.domi.furnace.server.entity.Goat asGoat() {
            if (!(m instanceof org.domi.furnace.server.entity.Goat x)) throw new IllegalStateException(m.type().name() + " is not a Goat");
            return x;
        }

        @Override public boolean goatLeftHorn() { check(); var x = asGoat(); return x.hasLeftHorn(); }

        @Override public void setGoatLeftHorn(boolean v) { if (writable()) { var x = asGoat(); x.setLeftHorn(v); } }

        @Override public boolean goatRightHorn() { check(); var x = asGoat(); return x.hasRightHorn(); }

        @Override public void setGoatRightHorn(boolean v) { if (writable()) { var x = asGoat(); x.setRightHorn(v); } }

        @Override public boolean goatScreaming() { check(); var x = asGoat(); return x.isScreamingGoat(); }

        @Override public void setGoatScreaming(boolean v) { if (writable()) { var x = asGoat(); x.setScreamingGoat(v); } }

        @Override public void goatRam(double px, double py, double pz) { if (writable()) { var x = asGoat(); x.ram(px, py, pz); } }

        private org.domi.furnace.server.entity.Hoglin asHoglin() {
            if (!(m instanceof org.domi.furnace.server.entity.Hoglin x)) throw new IllegalStateException(m.type().name() + " is not a Hoglin");
            return x;
        }

        @Override public boolean hoglinImmune() { check(); var x = asHoglin(); return x.immuneToZombification(); }

        @Override public void setHoglinImmune(boolean v) { if (writable()) { var x = asHoglin(); x.setImmuneToZombification(v); } }

        @Override public boolean hoglinCannotBeHunted() { check(); var x = asHoglin(); return x.cannotBeHunted(); }

        @Override public void setHoglinCannotBeHunted(boolean v) { if (writable()) { var x = asHoglin(); x.setCannotBeHuntedByApi(v); } }

        @Override public int hoglinConversionTime() { check(); var x = asHoglin(); return x.timeInOverworld(); }

        @Override public void setHoglinConversionTime(int v) { if (writable()) { var x = asHoglin(); x.setConversionTime(v); } }

        @Override public boolean hoglinConverting() { check(); var x = asHoglin(); return x.isConverting(); }

        private org.domi.furnace.server.entity.AbstractPiglin asAbstractPiglin() {
            if (!(m instanceof org.domi.furnace.server.entity.AbstractPiglin x)) throw new IllegalStateException(m.type().name() + " is not a AbstractPiglin");
            return x;
        }

        @Override public boolean piglinImmune() { check(); var x = asAbstractPiglin(); return x.immuneToZombification(); }

        @Override public void setPiglinImmune(boolean v) { if (writable()) { var x = asAbstractPiglin(); x.setImmuneToZombification(v); } }

        @Override public int piglinConversionTime() { check(); var x = asAbstractPiglin(); return x.timeInOverworld(); }

        @Override public void setPiglinConversionTime(int v) { if (writable()) { var x = asAbstractPiglin(); x.setConversionTime(v); } }

        @Override public boolean piglinConverting() { check(); var x = asAbstractPiglin(); return x.isConverting(); }

        @Override public boolean piglinBaby() { check(); var x = asAbstractPiglin(); return x.isBaby(); }

        @Override public void setPiglinBaby(boolean v) { if (writable()) { var x = asAbstractPiglin(); if (x instanceof org.domi.furnace.server.entity.Piglin p) p.setBaby(v); } }

        private org.domi.furnace.server.entity.Witch asWitch() {
            if (!(m instanceof org.domi.furnace.server.entity.Witch x)) throw new IllegalStateException(m.type().name() + " is not a Witch");
            return x;
        }

        @Override public boolean witchDrinking() { check(); var x = asWitch(); return x.isDrinkingPotion(); }

        @Override public int witchPotionUseTime() { check(); var x = asWitch(); return x.usingTime(); }

        @Override public void setWitchPotionUseTime(int v) { if (writable()) { var x = asWitch(); x.setUsingTime(v); } }

        @Override public org.domi.furnace.api.item.ItemStack witchDrinkingPotion() { check(); var x = asWitch(); return ApiConvert.item(x.getItemBySlot(org.domi.furnace.server.entity.EquipmentSlot.MAINHAND), host.core().world().itemRegistry()); }

        @Override public void setWitchDrinkingPotion(org.domi.furnace.api.item.ItemStack v) { if (writable()) { var x = asWitch(); x.setDrinkingPotion(v == null ? org.domi.furnace.server.entity.ItemStack.EMPTY : ApiConvert.item(v, host.core().world().itemRegistry())); } }

        private org.domi.furnace.server.entity.Phantom asPhantom() {
            if (!(m instanceof org.domi.furnace.server.entity.Phantom x)) throw new IllegalStateException(m.type().name() + " is not a Phantom");
            return x;
        }

        @Override public int phantomSize() { check(); var x = asPhantom(); return x.getPhantomSize(); }

        @Override public void setPhantomSize(int v) { if (writable()) { var x = asPhantom(); x.setPhantomSize(v); } }

        @Override public java.util.UUID phantomSpawningEntity() { check(); var x = asPhantom(); return x.spawningEntity(); }

        @Override public boolean phantomShouldBurnInDay() { check(); var x = asPhantom(); return x.shouldBurnInDay(); }

        @Override public void setPhantomShouldBurnInDay(boolean v) { if (writable()) { var x = asPhantom(); x.setShouldBurnInDay(v); } }

        @Override public org.domi.furnace.api.world.BlockPos phantomAnchor() { check(); var x = asPhantom(); return new org.domi.furnace.api.world.BlockPos(x.anchorPoint().x(), x.anchorPoint().y(), x.anchorPoint().z()); }

        @Override public void setPhantomAnchor(org.domi.furnace.api.world.BlockPos v) { if (writable()) { var x = asPhantom(); x.setAnchorPoint(new org.domi.furnace.server.block.Pos(v.x(), v.y(), v.z())); } }

        private org.domi.furnace.server.entity.Turtle asTurtle() {
            if (!(m instanceof org.domi.furnace.server.entity.Turtle x)) throw new IllegalStateException(m.type().name() + " is not a Turtle");
            return x;
        }

        @Override public boolean turtleHasEgg() { check(); var x = asTurtle(); return x.hasEgg(); }

        @Override public void setTurtleHasEgg(boolean v) { if (writable()) { var x = asTurtle(); x.setHasEgg(v); } }

        @Override public boolean turtleLayingEgg() { check(); var x = asTurtle(); return x.isLayingEgg(); }

        @Override public boolean turtleGoingHome() { check(); var x = asTurtle(); return x.isGoingHome(); }

        @Override public org.domi.furnace.api.world.BlockPos turtleHome() { check(); var x = asTurtle(); return new org.domi.furnace.api.world.BlockPos(x.getHomePos().x(), x.getHomePos().y(), x.getHomePos().z()); }

        @Override public void setTurtleHome(org.domi.furnace.api.world.BlockPos v) { if (writable()) { var x = asTurtle(); x.setHomePos(new org.domi.furnace.server.block.Pos(v.x(), v.y(), v.z())); } }

        private org.domi.furnace.server.entity.Dolphin asDolphin() {
            if (!(m instanceof org.domi.furnace.server.entity.Dolphin x)) throw new IllegalStateException(m.type().name() + " is not a Dolphin");
            return x;
        }

        @Override public int dolphinMoistness() { check(); var x = asDolphin(); return x.getMoistnessLevel(); }

        @Override public void setDolphinMoistness(int v) { if (writable()) { var x = asDolphin(); x.setMoisntessLevel(v); } }

        @Override public boolean dolphinHasFish() { check(); var x = asDolphin(); return x.gotFish(); }

        @Override public void setDolphinHasFish(boolean v) { if (writable()) { var x = asDolphin(); x.setGotFish(v); } }

        @Override public org.domi.furnace.api.world.BlockPos dolphinTreasure() { check(); var x = asDolphin(); return new org.domi.furnace.api.world.BlockPos(x.getTreasurePos().x(), x.getTreasurePos().y(), x.getTreasurePos().z()); }

        @Override public void setDolphinTreasure(org.domi.furnace.api.world.BlockPos v) { if (writable()) { var x = asDolphin(); x.setTreasurePos(new org.domi.furnace.server.block.Pos(v.x(), v.y(), v.z())); } }

        private org.domi.furnace.server.entity.AbstractHorse asAbstractHorse() {
            if (!(m instanceof org.domi.furnace.server.entity.AbstractHorse x)) throw new IllegalStateException(m.type().name() + " is not a AbstractHorse");
            return x;
        }

        @Override public int horseTemper() { check(); var x = asAbstractHorse(); return x.getTemper(); }

        @Override public void setHorseTemper(int v) { if (writable()) { var x = asAbstractHorse(); x.setTemper(v); } }

        @Override public int horseMaxTemper() { check(); var x = asAbstractHorse(); return x.getMaxTemper(); }

        @Override public void setHorseMaxTemper(int v) { if (writable()) { var x = asAbstractHorse(); x.setMaxTemper(v); } }

        @Override public boolean horseMouthOpen() { check(); var x = asAbstractHorse(); return x.isMouthOpen(); }

        @Override public void setHorseMouthOpen(boolean v) { if (writable()) { var x = asAbstractHorse(); x.setMouthOpen(v); } }

        @Override public boolean horseEating() { check(); var x = asAbstractHorse(); return x.isEating(); }

        @Override public void setHorseEating(boolean v) { if (writable()) { var x = asAbstractHorse(); x.setEating(v); } }

        @Override public boolean horseRearing() { check(); var x = asAbstractHorse(); return x.isStanding(); }

        @Override public void setHorseRearing(boolean v) { if (writable()) { var x = asAbstractHorse(); x.setForceStanding(v); } }

        @Override public double horseJumpStrength() { check(); var x = asAbstractHorse(); return x.attributeValue(org.domi.furnace.server.attribute.Attribute.JUMP_STRENGTH); }

        @Override public void setHorseJumpStrength(double v) { if (writable()) { var x = asAbstractHorse(); x.attributes().get(org.domi.furnace.server.attribute.Attribute.JUMP_STRENGTH).setBaseValue(v); } }

        private org.domi.furnace.server.entity.Horse asHorse() {
            if (!(m instanceof org.domi.furnace.server.entity.Horse x)) throw new IllegalStateException(m.type().name() + " is not a Horse");
            return x;
        }

        @Override public int horseColor() { check(); var x = asHorse(); return x.color(); }

        @Override public void setHorseColor(int v) { if (writable()) { var x = asHorse(); x.setVariantAndMarkings(v, x.markings()); } }

        @Override public int horseStyle() { check(); var x = asHorse(); return x.markings(); }

        @Override public void setHorseStyle(int v) { if (writable()) { var x = asHorse(); x.setVariantAndMarkings(x.color(), v); } }

        private org.domi.furnace.server.entity.SkeletonHorse asSkeletonHorse() {
            if (!(m instanceof org.domi.furnace.server.entity.SkeletonHorse x)) throw new IllegalStateException(m.type().name() + " is not a SkeletonHorse");
            return x;
        }

        @Override public boolean skeletonHorseTrap() { check(); var x = asSkeletonHorse(); return x.isTrap(); }

        @Override public void setSkeletonHorseTrap(boolean v) { if (writable()) { var x = asSkeletonHorse(); x.setTrap(v); } }

        @Override public int skeletonHorseTrapTime() { check(); var x = asSkeletonHorse(); return x.trapTime(); }

        @Override public void setSkeletonHorseTrapTime(int v) { if (writable()) { var x = asSkeletonHorse(); x.setTrapTime(v); } }

        private org.domi.furnace.server.entity.AbstractChestedHorse asAbstractChestedHorse() {
            if (!(m instanceof org.domi.furnace.server.entity.AbstractChestedHorse x)) throw new IllegalStateException(m.type().name() + " is not a AbstractChestedHorse");
            return x;
        }

        @Override public boolean chestedHorseChest() { check(); var x = asAbstractChestedHorse(); return x.hasChest(); }

        @Override public void setChestedHorseChest(boolean v) { if (writable()) { var x = asAbstractChestedHorse(); x.setCarryingChest(v); } }

        private org.domi.furnace.server.entity.Llama asLlama() {
            if (!(m instanceof org.domi.furnace.server.entity.Llama x)) throw new IllegalStateException(m.type().name() + " is not a Llama");
            return x;
        }

        @Override public int llamaStrength() { check(); var x = asLlama(); return x.getStrength(); }

        @Override public void setLlamaStrength(int v) { if (writable()) { var x = asLlama(); x.setStrengthAndInventory(v); } }

        @Override public int llamaColor() { check(); var x = asLlama(); return x.variant(); }

        @Override public void setLlamaColor(int v) { if (writable()) { var x = asLlama(); x.setVariant(v); } }

        @Override public boolean llamaInCaravan() { check(); var x = asLlama(); return x.inCaravan(); }

        @Override public boolean llamaHasCaravanTail() { check(); var x = asLlama(); return x.hasCaravanTail(); }

        @Override public java.util.UUID llamaCaravanHead() { check(); var x = asLlama(); return x.getCaravanHead() == null ? null : x.getCaravanHead().uuid(); }

        @Override public void setLlamaCaravanHead(java.util.UUID v) { if (writable()) { var x = asLlama(); { if (v == null) x.leaveCaravan(); else if (x.level().getTargetableByUuid(v) instanceof org.domi.furnace.server.entity.Llama h) x.joinCaravan(h); } } }

        @Override public java.util.UUID llamaCaravanTail() { check(); var x = asLlama(); return x.caravanTail() == null ? null : x.caravanTail().uuid(); }

        private org.domi.furnace.server.entity.Guardian asGuardian() {
            if (!(m instanceof org.domi.furnace.server.entity.Guardian x)) throw new IllegalStateException(m.type().name() + " is not a Guardian");
            return x;
        }

        @Override public int guardianLaserDuration() { check(); var x = asGuardian(); return x.getAttackDuration(); }

        @Override public int guardianLaserTicks() { check(); var x = asGuardian(); return x.laserTicks(); }

        @Override public void setGuardianLaserTicks(int v) { if (writable()) { var x = asGuardian(); x.setLaserTicks(v); } }

        @Override public boolean guardianHasLaser() { check(); var x = asGuardian(); return x.hasActiveAttackTarget(); }

        @Override public boolean guardianMoving() { check(); var x = asGuardian(); return x.isMoving(); }

        @Override public int guardianActiveTarget() { check(); var x = asGuardian(); return x.activeAttackTargetId(); }

        @Override public void setGuardianActiveTarget(int v) { if (writable()) { var x = asGuardian(); x.setActiveAttackTarget(v); } }

        private org.domi.furnace.server.entity.Warden asWarden() {
            if (!(m instanceof org.domi.furnace.server.entity.Warden x)) throw new IllegalStateException(m.type().name() + " is not a Warden");
            return x;
        }

        private org.domi.furnace.server.entity.Allay asAllay() {
            if (!(m instanceof org.domi.furnace.server.entity.Allay x)) throw new IllegalStateException(m.type().name() + " is not a Allay");
            return x;
        }

        private org.domi.furnace.server.entity.Piglin asPiglin() {
            if (!(m instanceof org.domi.furnace.server.entity.Piglin x)) throw new IllegalStateException(m.type().name() + " is not a Piglin");
            return x;
        }

        private org.domi.furnace.server.entity.Targetable lookup(java.util.UUID id) {
            if (id == null) return null;
            return m.level().getTargetableByUuid(id) instanceof org.domi.furnace.server.entity.Targetable t ? t : null;
        }

        private org.domi.furnace.server.entity.Creaking asCreaking() {
            if (m instanceof org.domi.furnace.server.entity.Creaking c) return c;
            throw new UnsupportedOperationException("not a creaking: " + m);
        }

        @Override public boolean creakingActive() { check(); return asCreaking().isActive(); }

        @Override public org.domi.furnace.api.world.BlockPos creakingHome() {
            check();
            var home = asCreaking().getHomePos();
            return home == null ? null : new org.domi.furnace.api.world.BlockPos(home.x(), home.y(), home.z());
        }

        @Override public void creakingActivate(java.util.UUID player) {
            if (writable() && lookup(player) instanceof org.domi.furnace.server.entity.Player target) asCreaking().activate(target);
        }

        @Override public void creakingDeactivate() { if (writable()) asCreaking().deactivate(); }

        @Override public int wardenAnger(java.util.UUID id) { check(); var x = asWarden(); return x.angerManagement().getActiveAnger(lookup(id)); }

        @Override public int wardenTargetAnger() { check(); var x = asWarden(); return x.angerManagement().getActiveAnger(x.getTarget()); }

        @Override public int wardenHighestAnger() { check(); var x = asWarden(); return x.angerManagement().getActiveAnger(null); }

        @Override public int wardenAngerLevel() { check(); var x = asWarden(); return x.getAngerLevel().ordinal(); }

        @Override public java.util.UUID wardenAngryAt() { check(); var x = asWarden(); return x.getEntityAngryAt().map(t -> t instanceof org.domi.furnace.server.entity.Entity en ? en.uuid() : null).orElse(null); }

        @Override public void wardenClearAnger(java.util.UUID id) { if (writable()) { var x = asWarden(); var t = lookup(id); if (t != null) x.clearAnger(t); } }

        @Override public void wardenIncreaseAnger(java.util.UUID id, int amount) { if (writable()) { var x = asWarden(); var t = lookup(id); if (t != null) x.angerManagement().increaseAnger(t, amount); } }

        @Override public void wardenSetAnger(java.util.UUID id, int amount) { if (writable()) { var x = asWarden(); var t = lookup(id); if (t != null) { x.clearAnger(t); x.angerManagement().increaseAnger(t, amount); } } }

        @Override public void wardenDisturbance(org.domi.furnace.api.world.BlockPos pos) { if (writable()) { var x = asWarden(); org.domi.furnace.server.entity.WardenAi.setDisturbanceLocation(x, new org.domi.furnace.server.block.Pos(pos.x(), pos.y(), pos.z())); } }

        @Override public boolean allayCanDuplicate() { check(); var x = asAllay(); return x.canDuplicate(); }

        @Override public void setAllayCanDuplicate(boolean v) { if (writable()) { var x = asAllay(); x.setCanDuplicate(v); } }

        @Override public long allayDuplicationCooldown() { check(); var x = asAllay(); return x.duplicationCooldown(); }

        @Override public void setAllayDuplicationCooldown(long v) { if (writable()) { var x = asAllay(); x.setDuplicationCooldown(v); } }

        @Override public org.domi.furnace.api.world.BlockPos allayJukebox() { check(); var x = asAllay(); var p = x.jukeboxPos(); return p == null ? null : new org.domi.furnace.api.world.BlockPos(p.x(), p.y(), p.z()); }

        @Override public boolean allayDancing() { check(); var x = asAllay(); return x.isDancing(); }

        @Override public void allayResetDuplicationCooldown() { if (writable()) { var x = asAllay(); x.resetDuplicationCooldown(); } }

        @Override public java.util.UUID allayDuplicate() { if (!writable()) return null; var x = asAllay(); var c = x.duplicateAllay(); return c == null ? null : c.uuid(); }

        @Override public void allayStartDancing() { if (writable()) { var x = asAllay(); x.forceDancing = true; x.setDancing(true); } }

        @Override public void allayStartDancingAt(org.domi.furnace.api.world.BlockPos pos) { if (writable()) { var x = asAllay(); x.setJukeboxPlaying(new org.domi.furnace.server.block.Pos(pos.x(), pos.y(), pos.z()), true); } }

        @Override public void allayStopDancing() { if (writable()) { var x = asAllay(); x.forceDancing = false; x.clearJukeboxPos(); x.setDancing(false); } }

        @Override public boolean piglinChargingCrossbow() { check(); var x = asPiglin(); return x.isChargingCrossbow(); }

        @Override public void setPiglinChargingCrossbow(boolean v) { if (writable()) { var x = asPiglin(); x.setChargingCrossbow(v); } }

        @Override public boolean piglinDancing() { check(); var x = asPiglin(); return x.isDancing(); }

        @Override public boolean piglinAbleToHunt() { check(); var x = asPiglin(); return !x.cannotHunt(); }

        @Override public void setPiglinAbleToHunt(boolean v) { if (writable()) { var x = asPiglin(); x.setCannotHuntFlag(!v); } }

        @Override public java.util.Set<String> piglinBarterItems() { check(); var x = asPiglin(); return java.util.Set.copyOf(x.allowedBarterItems); }

        @Override public java.util.Set<String> piglinInterestItems() { check(); var x = asPiglin(); return java.util.Set.copyOf(x.interestItems); }

        @Override public boolean piglinAddBarterItem(String key) { if (!writable()) return false; var x = asPiglin(); return x.allowedBarterItems.add(key); }

        @Override public boolean piglinRemoveBarterItem(String key) { if (!writable()) return false; var x = asPiglin(); return x.allowedBarterItems.remove(key); }

        @Override public boolean piglinAddInterestItem(String key) { if (!writable()) return false; var x = asPiglin(); return x.interestItems.add(key); }

        @Override public boolean piglinRemoveInterestItem(String key) { if (!writable()) return false; var x = asPiglin(); return x.interestItems.remove(key); }

        @Override public void piglinDance(boolean dancing) { if (writable()) { var x = asPiglin(); var b = x.getBrain(); if (dancing) { b.setMemory(org.domi.furnace.server.entity.ai.brain.MemoryModuleType.DANCING, true); b.setMemory(org.domi.furnace.server.entity.ai.brain.MemoryModuleType.CELEBRATE_LOCATION, x.blockPosition()); } else { b.eraseMemory(org.domi.furnace.server.entity.ai.brain.MemoryModuleType.DANCING); b.eraseMemory(org.domi.furnace.server.entity.ai.brain.MemoryModuleType.CELEBRATE_LOCATION); } } }

        @Override public void piglinDanceFor(long ticks) { if (writable()) { var x = asPiglin(); var b = x.getBrain(); b.setMemoryWithExpiry(org.domi.furnace.server.entity.ai.brain.MemoryModuleType.DANCING, true, ticks); b.setMemoryWithExpiry(org.domi.furnace.server.entity.ai.brain.MemoryModuleType.CELEBRATE_LOCATION, x.blockPosition(), ticks); } }

        private org.domi.furnace.server.entity.WanderingTrader asWanderingTrader() {
            if (!(m instanceof org.domi.furnace.server.entity.WanderingTrader x)) throw new IllegalStateException(m.type().name() + " is not a WanderingTrader");
            return x;
        }

        @Override public boolean wanderingTraderCanDrinkMilk() { check(); var x = asWanderingTrader(); return x.canDrinkMilk; }

        @Override public void setWanderingTraderCanDrinkMilk(boolean v) { if (writable()) { var x = asWanderingTrader(); x.canDrinkMilk = v; } }

        @Override public boolean wanderingTraderCanDrinkPotion() { check(); var x = asWanderingTrader(); return x.canDrinkPotion; }

        @Override public void setWanderingTraderCanDrinkPotion(boolean v) { if (writable()) { var x = asWanderingTrader(); x.canDrinkPotion = v; } }

        @Override public int wanderingTraderDespawnDelay() { check(); var x = asWanderingTrader(); return x.despawnDelay(); }

        @Override public void setWanderingTraderDespawnDelay(int v) { if (writable()) { var x = asWanderingTrader(); x.setDespawnDelay(v); } }

        @Override public org.domi.furnace.api.world.BlockPos wanderingTraderWanderTarget() { check(); var x = asWanderingTrader(); return x.wanderTarget() == null ? null : new org.domi.furnace.api.world.BlockPos(x.wanderTarget().x(), x.wanderTarget().y(), x.wanderTarget().z()); }

        @Override public void setWanderingTraderWanderTarget(org.domi.furnace.api.world.BlockPos v) { if (writable()) { var x = asWanderingTrader(); x.setWanderTarget(v == null ? null : new org.domi.furnace.server.block.Pos(v.x(), v.y(), v.z())); } }

        private org.domi.furnace.server.entity.WitherBoss asWitherBoss() {
            if (!(m instanceof org.domi.furnace.server.entity.WitherBoss x)) throw new IllegalStateException(m.type().name() + " is not a WitherBoss");
            return x;
        }

        @Override public int witherInvulnerableTicks() { check(); var x = asWitherBoss(); return x.getInvulnerableTicks(); }

        @Override public org.domi.furnace.api.bossbar.LiveBossBar witherBossBar() { check(); var x = asWitherBoss(); return new ServerBossBarAccess(x.bossEvent(), x.level()); }

        @Override public void setWitherInvulnerableTicks(int v) { if (writable()) { var x = asWitherBoss(); x.setInvulnerableTicks(v); } }

        @Override public boolean witherCharged() { check(); var x = asWitherBoss(); return x.isPowered(); }

        @Override public boolean witherCanTravelThroughPortals() { check(); var x = asWitherBoss(); return x.canUsePortal(true); }

        @Override public void setWitherCanTravelThroughPortals(boolean v) { if (writable()) { var x = asWitherBoss(); x.setCanTravelThroughPortals(v); } }

        @Override public int witherHeadTarget0() { check(); var x = asWitherBoss(); return x.getAlternativeTarget(0); }

        @Override public void setWitherHeadTarget0(int v) { if (writable()) { var x = asWitherBoss(); x.setAlternativeTarget(0, v); } }

        @Override public int witherHeadTarget1() { check(); var x = asWitherBoss(); return x.getAlternativeTarget(1); }

        @Override public void setWitherHeadTarget1(int v) { if (writable()) { var x = asWitherBoss(); x.setAlternativeTarget(1, v); } }

        @Override public int witherHeadTarget2() { check(); var x = asWitherBoss(); return x.getAlternativeTarget(2); }

        @Override public void setWitherHeadTarget2(int v) { if (writable()) { var x = asWitherBoss(); x.setAlternativeTarget(2, v); } }

        @Override
        public java.util.UUID witherHeadTargetUuid(int head) {
            check();
            int id = asWitherBoss().getAlternativeTarget(head);
            if (id <= 0) return null;
            var e = m.level().entities().get(id);
            if (e != null) return e.uuid();
            java.util.UUID[] found = {null};
            m.level().forEachPlayer(p -> { if (p.id() == id) found[0] = p.uuid(); });
            return found[0];
        }

        @Override public boolean witherEnterInvulnerability() { check(); var x = asWitherBoss(); return false; }

        @Override public void setWitherEnterInvulnerability(boolean v) { if (writable()) { var x = asWitherBoss(); x.makeInvulnerable(); } }

        private org.domi.furnace.server.entity.Sniffer asSniffer() {
            if (!(m instanceof org.domi.furnace.server.entity.Sniffer x)) throw new IllegalStateException(m.type().name() + " is not a Sniffer");
            return x;
        }

        private org.domi.furnace.server.entity.EnderDragon asEnderDragon() {
            if (!(m instanceof org.domi.furnace.server.entity.EnderDragon x)) throw new IllegalStateException(m.type().name() + " is not a EnderDragon");
            return x;
        }

        private org.domi.furnace.server.entity.ItemBasedSteering steering() {
            if (m instanceof org.domi.furnace.server.entity.Pig x) return x.steering();
            if (m instanceof org.domi.furnace.server.entity.Strider x) return x.steering();
            throw new IllegalStateException(m.type().name() + " is not steerable");
        }

        @Override public boolean steerSaddle() { check(); return steering().hasSaddle(); }
        @Override public void setSteerSaddle(boolean v) { var s = steering(); if (writable()) s.setSaddle(v); }
        @Override public int steerBoostTicks() { check(); return steering().apiBoostTicks(); }
        @Override public void setSteerBoostTicks(int v) { var s = steering(); if (writable()) s.setBoostTicks(v); }
        @Override public int steerCurrentBoostTicks() { check(); return steering().apiCurrentBoostTicks(); }

        @Override
        public void setSteerCurrentBoostTicks(int v) {
            var s = steering();
            if (!writable() || !s.isBoosting()) return;
            if (v < 0 || v > s.totalBoostTicks()) throw new IllegalArgumentException("boost ticks must not exceed 0 or " + s.totalBoostTicks() + " (inclusive)");
            s.setBoostTime(v);
        }

        @Override
        public boolean shearSheared() {
            check();
            if (m instanceof org.domi.furnace.server.entity.Sheep x) return x.isSheared();
            if (m instanceof org.domi.furnace.server.entity.Bogged x) return x.isSheared();
            throw new IllegalStateException(m.type().name() + " is not shearable");
        }

        @Override
        public void setShearSheared(boolean v) {
            if (m instanceof org.domi.furnace.server.entity.Sheep x) { if (writable()) x.setSheared(v); }
            else if (m instanceof org.domi.furnace.server.entity.Bogged x) { if (writable()) x.setSheared(v); }
            else throw new IllegalStateException(m.type().name() + " is not shearable");
        }

        @Override
        public boolean shearReady() {
            check();
            if (m instanceof org.domi.furnace.server.entity.Sheep x) return x.readyForShearing();
            if (m instanceof org.domi.furnace.server.entity.Bogged x) return x.readyForShearing();
            if (m instanceof org.domi.furnace.server.entity.Mooshroom x) return x.readyForShearing();
            if (m instanceof org.domi.furnace.server.entity.SnowGolem x) return x.readyForShearing();
            throw new IllegalStateException(m.type().name() + " is not shearable");
        }

        @Override
        public void shearMob(String source) {
            if (!writable()) return;
            if (m instanceof org.domi.furnace.server.entity.Sheep x) x.shear(source);
            else if (m instanceof org.domi.furnace.server.entity.Bogged x) x.shear(source);
            else if (m instanceof org.domi.furnace.server.entity.Mooshroom x) x.shear(source);
            else if (m instanceof org.domi.furnace.server.entity.SnowGolem x) x.shear(source);
            else throw new IllegalStateException(m.type().name() + " is not shearable");
        }

        @Override
        public int sheepColor() {
            check();
            if (m instanceof org.domi.furnace.server.entity.Sheep x) return x.getColor().id();
            throw new IllegalStateException(m.type().name() + " is not a Sheep");
        }

        @Override
        public void setSheepColor(int id) {
            if (!(m instanceof org.domi.furnace.server.entity.Sheep x)) throw new IllegalStateException(m.type().name() + " is not a Sheep");
            if (writable()) x.setColor(org.domi.furnace.server.entity.DyeColor.byId(id));
        }

        private org.domi.furnace.server.entity.Bucketable asBucketable() {
            if (m instanceof org.domi.furnace.server.entity.Bucketable b) return b;
            throw new IllegalStateException(m.type().name() + " is not Bucketable");
        }

        @Override public boolean bucketFromBucket() { check(); return asBucketable().fromBucket(); }
        @Override public void setBucketFromBucket(boolean v) { var b = asBucketable(); if (writable()) b.setFromBucket(v); }
        @Override public org.domi.furnace.api.item.ItemStack bucketItem() { check(); return ApiConvert.item(asBucketable().getBucketItemStack(), host.core().world().itemRegistry()); }
        @Override public String bucketPickupSound() { check(); return asBucketable().getPickupSound(); }

        @Override
        public int tropicalFishVariant() {
            check();
            if (m instanceof org.domi.furnace.server.entity.TropicalFish x) return x.getVariant();
            throw new IllegalStateException(m.type().name() + " is not a TropicalFish");
        }

        @Override
        public void setTropicalFishVariant(int v) {
            if (!writable()) return;
            if (m instanceof org.domi.furnace.server.entity.TropicalFish x) x.setVariant(v);
            else throw new IllegalStateException(m.type().name() + " is not a TropicalFish");
        }

        @Override public int snifferState() { check(); var x = asSniffer(); return x.getState().id(); }

        @Override public void setSnifferState(int v) { if (writable()) { var x = asSniffer(); x.transitionTo(org.domi.furnace.server.entity.Sniffer.State.byId(v)); } }

        @Override public boolean snifferCanDig() { check(); var x = asSniffer(); return x.canDig(); }

        @Override public java.util.List<org.domi.furnace.api.world.BlockPos> snifferExplored() { check(); var x = asSniffer(); return x.getExploredPositions().map(g -> new org.domi.furnace.api.world.BlockPos(g.pos().x(), g.pos().y(), g.pos().z())).toList(); }

        @Override public org.domi.furnace.api.world.BlockPos snifferDigLocation() { check(); var x = asSniffer(); return x.calculateDigPosition().map(p -> new org.domi.furnace.api.world.BlockPos(p.x(), p.y(), p.z())).orElse(null); }

        @Override public void snifferAddExplored(org.domi.furnace.api.world.BlockPos pos) { if (writable()) { var x = asSniffer(); x.storeExploredPosition(new org.domi.furnace.server.block.Pos(pos.x(), pos.y(), pos.z())); } }

        @Override public void snifferRemoveExplored(org.domi.furnace.api.world.BlockPos pos) { if (writable()) { var x = asSniffer(); x.removeExploredPosition(new org.domi.furnace.server.block.Pos(pos.x(), pos.y(), pos.z())); } }

        @Override public java.util.List<org.domi.furnace.api.world.Aabb> dragonPartBoxes() {
            check();
            var d = asEnderDragon();
            var out = new java.util.ArrayList<org.domi.furnace.api.world.Aabb>(d.subEntities.length);
            for (var part : d.subEntities) {
                var b = part.boundingBox();
                out.add(new org.domi.furnace.api.world.Aabb(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()));
            }
            return java.util.List.copyOf(out);
        }

        @Override public int dragonPhase() { check(); var x = asEnderDragon(); return x.getPhaseManager().getCurrentPhase().id(); }

        @Override public void setDragonPhase(int v) { if (writable()) { var x = asEnderDragon(); x.getPhaseManager().setPhase(v); } }

        @Override public int dragonDeathTicks() { check(); var x = asEnderDragon(); return x.dragonDeathTime; }

        @Override public boolean dragonHasFight() { check(); return asEnderDragon().getDragonFight() != null; }

        @Override public org.domi.furnace.api.world.BlockPos dragonPodium() { check(); var x = asEnderDragon(); return new org.domi.furnace.api.world.BlockPos(x.getPodium().x(), x.getPodium().y(), x.getPodium().z()); }

        @Override public void setDragonPodium(org.domi.furnace.api.world.BlockPos pos) { if (writable()) { var x = asEnderDragon(); x.setPodium(pos == null ? null : new org.domi.furnace.server.block.Pos(pos.x(), pos.y(), pos.z())); } }

        private org.domi.furnace.server.entity.Mooshroom asMooshroom() {
            if (!(m instanceof org.domi.furnace.server.entity.Mooshroom x)) throw new IllegalStateException(m.type().name() + " is not a Mooshroom");
            return x;
        }

        @Override public java.util.List<java.util.Map.Entry<String, Integer>> mushroomCowStew() { check(); return asMooshroom().stewEffectEntries(); }

        @Override public void setMushroomCowStew(java.util.List<java.util.Map.Entry<String, Integer>> v) { if (writable()) asMooshroom().setStewEffectEntries(v); }

        @Override public boolean mushroomCowBrown() { check(); var x = asMooshroom(); return x.mushroomType().equals("brown"); }

        @Override public void setMushroomCowBrown(boolean v) { if (writable()) { var x = asMooshroom(); x.setMushroomType(v ? "brown" : "red"); } }

        private org.domi.furnace.server.entity.Frog asFrog() {
            if (!(m instanceof org.domi.furnace.server.entity.Frog x)) throw new IllegalStateException(m.type().name() + " is not a Frog");
            return x;
        }

        @Override public String frogVariant() { check(); var x = asFrog(); return "minecraft:" + org.domi.furnace.server.entity.Frog.VARIANTS[Math.floorMod(x.variant(), org.domi.furnace.server.entity.Frog.VARIANTS.length)]; }

        @Override public void setFrogVariant(String v) { if (writable()) { var x = asFrog(); String n = v.startsWith("minecraft:") ? v.substring(10) : v; for (int i = 0; i < org.domi.furnace.server.entity.Frog.VARIANTS.length; i++) if (org.domi.furnace.server.entity.Frog.VARIANTS[i].equals(n)) x.setVariant(i); } }

        @Override public java.util.UUID frogTongueTarget() { check(); var x = asFrog(); return x.getTongueTarget().map(e -> e.uuid()).orElse(null); }

        @Override public void setFrogTongueTarget(java.util.UUID v) { if (writable()) { var x = asFrog(); if (v == null) x.eraseTongueTarget(); else if (m.level().getTargetableByUuid(v) instanceof org.domi.furnace.server.entity.Targetable t) x.setTongueTarget(t); } }

        private org.domi.furnace.server.entity.Raider asRaider() {
            if (!(m instanceof org.domi.furnace.server.entity.Raider x)) throw new IllegalStateException(m.type().name() + " is not a Raider");
            return x;
        }

        @Override public int raiderWave() { check(); var x = asRaider(); return x.getWave(); }

        @Override public void setRaiderWave(int v) { if (writable()) { var x = asRaider(); x.setWave(v); } }

        @Override public boolean raiderCanJoinRaid() { check(); var x = asRaider(); return x.canJoinRaid(); }

        @Override public void setRaiderCanJoinRaid(boolean v) { if (writable()) { var x = asRaider(); x.setCanJoinRaid(v); } }

        @Override public boolean raiderPatrolLeader() { check(); var x = asRaider(); return x.isPatrolLeader(); }

        @Override public void setRaiderPatrolLeader(boolean v) { if (writable()) { var x = asRaider(); x.setPatrolLeader(v); } }

        @Override public org.domi.furnace.api.world.BlockPos raiderPatrolTarget() { check(); var x = asRaider(); return x.getPatrolTarget() == null ? null : new org.domi.furnace.api.world.BlockPos(x.getPatrolTarget().x(), x.getPatrolTarget().y(), x.getPatrolTarget().z()); }

        @Override public void setRaiderPatrolTarget(org.domi.furnace.api.world.BlockPos v) { if (writable()) { var x = asRaider(); x.setPatrolTarget(v == null ? null : new org.domi.furnace.server.block.Pos(v.x(), v.y(), v.z())); } }

        @Override public boolean raiderCelebrating() { check(); var x = asRaider(); return x.isCelebrating(); }

        @Override public void setRaiderCelebrating(boolean v) { if (writable()) { var x = asRaider(); x.setCelebrating(v); } }

        @Override public int raiderTicksOutsideRaid() { check(); var x = asRaider(); return x.getTicksOutsideRaid(); }

        @Override public void setRaiderTicksOutsideRaid(int v) { if (writable()) { var x = asRaider(); x.setTicksOutsideRaid(v); } }

        @Override public int raiderRaidId() { check(); var x = asRaider(); return x.getCurrentRaid() == null ? -1 : x.getCurrentRaid().id(); }

        @Override public void setRaiderRaidId(int v) { if (writable()) { var x = asRaider(); x.setCurrentRaid(v < 0 ? null : m.level().raids().get(v)); } }

        @Override public String raiderCelebrateSound() { check(); var x = asRaider(); return x.getCelebrateSound(); }

        @Override public int villagerRestocksToday() { check(); return villager().restocksToday(); }

        @Override public void setVillagerRestocksToday(int count) { var v = villager(); if (writable()) v.setRestocksToday(count); }

        @Override
        public boolean villagerIncreaseLevel(int levels) {
            var v = villager();
            if (!writable()) return false;
            int target = v.villagerLevel() + levels;
            if (!v.hasTradeTable()) {
                v.setVillagerData(org.domi.furnace.server.entity.Villager.TYPES.get(v.villagerData()[0]), v.profession(), target);
                return false;
            }
            for (int i = levels; i > 0; i--) v.increaseMerchantCareer();
            return true;
        }

        @Override
        public boolean villagerAddTrades(int count) {
            var v = villager();
            return writable() && v.updateTrades(count);
        }

        @Override
        public boolean villagerSleep(int x, int y, int z) {
            var v = villager();
            if (!writable()) return false;
            var pos = new org.domi.furnace.server.block.Pos(x, y, z);
            if (!(org.domi.furnace.server.block.B.behavior(v.level().getBlockState(pos)) instanceof org.domi.furnace.server.block.types.BedBlock)) return false;
            v.startSleeping(pos);
            return true;
        }

        @Override public void villagerWakeup() { var v = villager(); if (writable()) v.stopSleeping(); }

        @Override public void villagerShakeHead() { var v = villager(); if (writable()) v.setUnhappy(); }

        @Override
        public java.util.UUID villagerZombify() {
            var v = villager();
            if (!writable()) return null;
            var zv = org.domi.furnace.server.entity.Zombie.zombifyVillager(v.level(), v, v.blockPosition(), v.isSilent());
            return zv == null ? null : zv.uuid();
        }

        @Override public java.util.Map<java.util.UUID, java.util.Map<Integer, Integer>> villagerReputations() { check(); return villager().getGossips().paperReputations(); }

        @Override public void setVillagerReputation(java.util.UUID target, java.util.Map<Integer, Integer> values) { var v = villager(); if (writable()) v.getGossips().assignPaperReputation(target, values); }

        @Override public void clearVillagerReputations() { var v = villager(); if (writable()) v.getGossips().clearAll(); }
    }

    static final class Stand extends Living implements org.domi.furnace.api.entity.ArmorStandState {

        private final ArmorStand a;

        Stand(PluginHost host, ArmorStand a) {
            super(host, a);
            this.a = a;
        }

        @Override
        public boolean isSmall() {
            check();
            return a.isSmall();
        }

        @Override
        public void setSmall(boolean small) {
            if (writable()) a.setSmall(small);
        }

        @Override
        public boolean isMarker() {
            check();
            return a.isMarker();
        }

        @Override
        public void setMarker(boolean marker) {
            if (writable()) a.setMarker(marker);
        }

        @Override
        public boolean hasArms() {
            check();
            return a.showArms();
        }

        @Override
        public void setArms(boolean arms) {
            if (writable()) a.setShowArms(arms);
        }

        @Override
        public boolean hasBasePlate() {
            check();
            return !a.noBasePlate();
        }

        @Override
        public void setBasePlate(boolean basePlate) {
            if (writable()) a.setNoBasePlate(!basePlate);
        }

        @Override
        public void setInvisible(boolean invisible) {
            if (writable()) a.setInvisible(invisible);
        }

        @Override
        public float[] pose(int index) {
            check();
            return a.pose(index).clone();
        }

        @Override
        public void setPose(int index, float x, float y, float z) {
            if (writable()) a.setPose(index, ArmorStand.rotations(x, y, z));
        }

        @Override
        public int disabledSlots() {
            check();
            return a.disabledSlots();
        }

        @Override
        public void setDisabledSlots(int bits) {
            if (writable()) a.setDisabledSlots(bits);
        }

        @Override
        public boolean canMove() {
            check();
            return a.canMove;
        }

        @Override
        public void setCanMove(boolean canMove) {
            if (writable()) a.canMove = canMove;
        }

        @Override
        public boolean canTick() {
            check();
            return a.canTick();
        }

        @Override
        public void setCanTick(boolean canTick) {
            if (writable()) a.setCanTickByApi(canTick);
        }
    }

    /** 보트·광산 수레: Paper 멤버가 읽고 쓰는 값. */
    // ---- 목줄(바닐라 Leashable: 몹·보트) 공용 — Paper PaperLeashable 몸통

    static UUID leashHolderOf(org.domi.furnace.server.entity.Leashable l) {
        var h = l.getLeashHolder();
        return h instanceof Entity e ? e.uuid() : h instanceof Player p ? p.uuid() : null;
    }

    static boolean unleashOf(org.domi.furnace.server.entity.Leashable l) {
        if (!l.isLeashed()) return false;
        l.dropLeash(true, false);
        return true;
    }

    static boolean leashToOf(org.domi.furnace.server.entity.Leashable l, UUID holder) {
        var level = ((Entity) l).level();
        if (level == null) return false;
        var t = level.getTargetableByUuid(holder);
        if (!(t instanceof org.domi.furnace.server.entity.Rider r)) return false;
        if (r instanceof Entity e && e.isRemoved()) return false;
        if (l.isLeashed()) l.dropLeash(true, false);
        l.setLeashedTo(r, true);
        return true;
    }

    static final class Vehicle extends EntityStateImpl implements org.domi.furnace.api.entity.VehicleState {

        Vehicle(PluginHost host, Entity e) { super(host, e); }

        private org.domi.furnace.server.entity.Boat boat() {
            if (e instanceof org.domi.furnace.server.entity.Boat b) return b;
            throw new UnsupportedOperationException("not a boat");
        }

        private org.domi.furnace.server.entity.AbstractMinecart cart() {
            if (e instanceof org.domi.furnace.server.entity.AbstractMinecart m) return m;
            throw new UnsupportedOperationException("not a minecart");
        }

        private org.domi.furnace.server.entity.ContainerEntity container() {
            if (e instanceof org.domi.furnace.server.entity.ContainerEntity c) return c;
            throw new UnsupportedOperationException("not a container vehicle");
        }

        @Override public String lootTable() { check(); return container().lootTable(); }

        @Override public void setLootTable(String key) { var c = container(); if (writable()) c.setLootTable(key); }

        @Override public long lootSeed() { check(); return container().lootTableSeed(); }

        @Override public void setLootSeed(long seed) { var c = container(); if (writable()) c.setLootTableSeed(seed); }

        @Override public long lootLastFill() { check(); return container().lootableData().lastFill(); }

        @Override public long lootNextRefill() { check(); return container().lootableData().nextRefill(); }

        @Override public long setLootNextRefill(long at) { var c = container(); return writable() ? c.lootableData().setNextRefill(at) : c.lootableData().nextRefill(); }

        @Override public Long lootLastLooted(java.util.UUID player) { check(); return container().lootableData().getLastLooted(player); }

        @Override public void setLootLooted(java.util.UUID player, boolean looted) { var c = container(); if (writable()) c.lootableData().setPlayerLootedState(player, looted); }

        @Override public int boatType() { check(); return boat().getVariant().ordinal(); }

        @Override
        public void setBoatType(int ordinal) {
            // 나무 종류가 엔티티 종류로 갈려 바꿀 수 없다(CraftBoat.setBoatType 과 같은 예외)
            throw new UnsupportedOperationException("Not supported - you must spawn a new entity to change boat type.");
        }

        @Override public String boatDropItem() { check(); return boat().dropItem(); }

        @Override
        public int boatStatus() {
            check();
            var b = boat();
            var s = b.status();
            if (s == null) return e.isRemoved() ? 0 : b.currentStatus().ordinal() + 1;
            return s.ordinal() + 1;
        }

        @Override public double boatMaxSpeed() { check(); return boat().maxSpeed; }
        @Override public void setBoatMaxSpeed(double v) { var b = boat(); if (writable() && v >= 0) b.maxSpeed = v; }
        @Override public double boatOccupiedDeceleration() { check(); return boat().occupiedDeceleration; }
        @Override public void setBoatOccupiedDeceleration(double v) { var b = boat(); if (writable() && v >= 0) b.occupiedDeceleration = v; }
        @Override public double boatUnoccupiedDeceleration() { check(); return boat().unoccupiedDeceleration; }
        @Override public void setBoatUnoccupiedDeceleration(double v) { var b = boat(); if (writable()) b.unoccupiedDeceleration = v; }
        @Override public boolean boatWorkOnLand() { check(); return boat().landBoats; }
        @Override public void setBoatWorkOnLand(boolean v) { var b = boat(); if (writable()) b.landBoats = v; }

        @Override public double minecartDamage() { check(); return cart().getDamage(); }
        @Override public void setMinecartDamage(double v) { var m = cart(); if (writable()) m.setDamage((float) v); }
        @Override public double minecartMaxSpeed() { check(); return cart().maxSpeed; }
        @Override public void setMinecartMaxSpeed(double v) { var m = cart(); if (writable() && v >= 0) { m.maxSpeed = v; m.maxSpeedSet = true; } }
        @Override public boolean minecartSlowWhenEmpty() { check(); return cart().slowWhenEmpty; }
        @Override public void setMinecartSlowWhenEmpty(boolean v) { var m = cart(); if (writable()) m.slowWhenEmpty = v; }
        @Override public int minecartFrictionState() { check(); return cart().frictionState; }
        @Override public void setMinecartFrictionState(int state) { var m = cart(); if (writable()) m.frictionState = state; }

        @Override
        public double[] minecartDerailedMod() {
            check();
            var m = cart();
            return new double[] {m.derailedX, m.derailedY, m.derailedZ};
        }

        @Override
        public void setMinecartDerailedMod(double x, double y, double z) {
            var m = cart();
            if (!writable()) return;
            m.derailedX = x;
            m.derailedY = y;
            m.derailedZ = z;
        }

        @Override
        public double[] minecartFlyingMod() {
            check();
            var m = cart();
            return new double[] {m.flyingX, m.flyingY, m.flyingZ};
        }

        @Override
        public void setMinecartFlyingMod(double x, double y, double z) {
            var m = cart();
            if (!writable()) return;
            m.flyingX = x;
            m.flyingY = y;
            m.flyingZ = z;
        }

        @Override
        public org.domi.furnace.api.world.BlockData minecartDisplayBlock() {
            check();
            return ApiConvert.block(cart().getDisplayBlockState(), host.core().world().blockRegistry());
        }

        @Override
        public void setMinecartDisplayBlock(org.domi.furnace.api.world.BlockData data) {
            var m = cart();
            if (!writable()) return;
            if (data != null) {
                m.setDisplayBlockState(ApiConvert.stateId(data, host.core().world().blockRegistry()));
            } else {
                m.setDisplayBlockState(org.domi.furnace.server.block.B.defaultState("air"));
                m.setCustomDisplay(false);
            }
        }

        @Override public int minecartDisplayOffset() { check(); return cart().getDisplayOffset(); }
        @Override public void setMinecartDisplayOffset(int v) { var m = cart(); if (writable()) m.setDisplayOffset(v); }

        private org.domi.furnace.server.entity.MinecartFurnace furnaceCart() {
            if (e instanceof org.domi.furnace.server.entity.MinecartFurnace m) return m;
            throw new UnsupportedOperationException("not a furnace minecart");
        }

        private org.domi.furnace.server.entity.MinecartTNT tntCart() {
            if (e instanceof org.domi.furnace.server.entity.MinecartTNT m) return m;
            throw new UnsupportedOperationException("not a tnt minecart");
        }

        private org.domi.furnace.server.entity.MinecartHopper hopperCart() {
            if (e instanceof org.domi.furnace.server.entity.MinecartHopper m) return m;
            throw new UnsupportedOperationException("not a hopper minecart");
        }

        @Override public int minecartFuel() { check(); return furnaceCart().fuel(); }
        @Override public void setMinecartFuel(int v) { var m = furnaceCart(); if (writable()) m.setFuel(v); }
        @Override public double[] minecartPush() { check(); var m = furnaceCart(); return new double[] {m.push.x(), m.push.z()}; }
        @Override public void setMinecartPush(double x, double z) { var m = furnaceCart(); if (writable()) m.push = new org.domi.furnace.server.entity.Vec3(x, m.push.y(), z); }
        @Override public int minecartFuse() { check(); return tntCart().getFuse(); }
        @Override public void setMinecartFuse(int v) { var m = tntCart(); if (writable()) m.setFuse(v); }
        @Override public float minecartYield() { check(); return tntCart().explosionPowerBase; }
        @Override public void setMinecartYield(float v) { var m = tntCart(); if (writable()) m.explosionPowerBase = v; }
        @Override public float minecartExplosionSpeedFactor() { check(); return tntCart().explosionSpeedFactor; }
        @Override public void setMinecartExplosionSpeedFactor(float v) { var m = tntCart(); if (writable()) m.explosionSpeedFactor = v; }
        @Override public boolean minecartIncendiary() { check(); return tntCart().isIncendiary; }
        @Override public void setMinecartIncendiary(boolean v) { var m = tntCart(); if (writable()) m.isIncendiary = v; }
        @Override public boolean minecartPrimed() { check(); return tntCart().isPrimed(); }
        @Override public void primeMinecart() { var m = tntCart(); if (writable()) m.primeFuse(); }

        @Override
        public void explodeMinecart(double power) {
            var m = tntCart();
            if (!writable()) return;
            m.explodeByApi(power < 0 ? m.vx() * m.vx() + m.vz() * m.vz() : power);
        }

        private org.domi.furnace.server.block.entity.BaseCommandBlock commandCart() {
            if (e instanceof org.domi.furnace.server.entity.MinecartCommandBlock m) return m.commandBlock();
            throw new UnsupportedOperationException("not a command block minecart");
        }

        @Override public String minecartCommand() { check(); return commandCart().command(); }

        @Override
        public void setMinecartCommand(String command) {
            var c = commandCart();
            if (!writable()) return;
            c.setCommand(command == null ? "" : command);
            ((org.domi.furnace.server.entity.MinecartCommandBlock) e).syncCommandData();
        }

        @Override public org.domi.furnace.api.text.Text minecartCommandName() { check(); return commandCart().name(); }
        @Override public void setMinecartCommandName(org.domi.furnace.api.text.Text name) { var c = commandCart(); if (writable()) c.setCustomName(name); }
        @Override public org.domi.furnace.api.text.Text minecartLastOutput() { check(); return commandCart().lastOutput(); }

        @Override
        public void setMinecartLastOutput(org.domi.furnace.api.text.Text output) {
            var c = commandCart();
            if (!writable()) return;
            c.setLastOutput(output);
            ((org.domi.furnace.server.entity.MinecartCommandBlock) e).syncCommandData();
        }

        @Override public int minecartSuccessCount() { check(); return commandCart().successCount(); }
        @Override public void setMinecartSuccessCount(int count) { var c = commandCart(); if (writable()) c.setSuccessCount(count); }

        private org.domi.furnace.server.entity.Leashable leashable() {
            if (e instanceof org.domi.furnace.server.entity.Leashable l) return l;
            throw new UnsupportedOperationException("not leashable");
        }

        @Override public UUID leashHolder() { check(); return leashHolderOf(leashable()); }

        @Override public boolean unleash() { var l = leashable(); return writable() && unleashOf(l); }

        @Override public boolean leashTo(UUID holder) { var l = leashable(); return writable() && leashToOf(l, holder); }

        private org.domi.furnace.server.block.entity.BaseSpawner spawnerCart() {
            if (e instanceof org.domi.furnace.server.entity.MinecartSpawner m) return m.spawner();
            throw new UnsupportedOperationException("not a spawner minecart");
        }

        @Override public int minecartSpawnerInt(String key) { check(); return spawnerCart().intValue(key); }
        @Override public void setMinecartSpawnerInt(String key, int value) { var s = spawnerCart(); if (writable()) s.setIntValue(key, value); }

        @Override
        public String minecartSpawnedType() {
            check();
            var d = spawnerCart().nextSpawnData();
            return d == null ? null : d.entity().tags().get("id") instanceof String id ? id : "";
        }

        /** Paper CraftMinecartMobSpawner#setSpawnedType: null 이면 비우고, 아니면 setEntityId(레벨 난수, 수레 칸). */
        @Override
        public void setMinecartSpawnedType(String entityId) {
            var s = spawnerCart();
            if (!writable()) return;
            if (entityId == null) s.clearSpawnedType();
            else s.setEntityId(entityId, e.level(), e.level().random(), e.blockPosition());
        }

        @Override
        public void setMinecartSpawnedEntity(org.domi.furnace.api.nbt.NbtCompound entity) {
            var s = spawnerCart();
            if (writable()) s.setNextEntity(e.level(), e.blockPosition(), ApiNbt.toServer(entity));
        }

        @Override
        public org.domi.furnace.api.nbt.NbtCompound minecartSpawnerNbt() {
            check();
            return ApiNbt.toApi(spawnerCart().save(new org.domi.furnace.server.net.io.nbt.NbtCompound()));
        }

        @Override
        public void setMinecartSpawnerNbt(org.domi.furnace.api.nbt.NbtCompound tag) {
            var s = spawnerCart();
            if (writable()) s.load(ApiNbt.toServer(tag));
        }

        @Override public boolean minecartSpawnerActivated() { check(); return spawnerCart().isNearPlayer(e.level(), e.blockPosition()); }
        @Override public void resetMinecartSpawnerTimer() { var s = spawnerCart(); if (writable()) s.resetTimer(e.level(), e.blockPosition()); }

        @Override public boolean minecartHopperEnabled() { check(); return hopperCart().isEnabled(); }
        @Override public void setMinecartHopperEnabled(boolean v) { var m = hopperCart(); if (writable()) m.setEnabled(v); }

        @Override
        public String minecartItem() {
            check();
            return switch (cart().getMinecartType()) {
                case CHEST -> "minecraft:chest_minecart";
                case FURNACE -> "minecraft:furnace_minecart";
                case TNT -> "minecraft:tnt_minecart";
                case HOPPER -> "minecraft:hopper_minecart";
                case COMMAND_BLOCK -> "minecraft:command_block_minecart";
                default -> "minecraft:minecart";
            };
        }
    }

    /** 소환사 송곳니: 준비 틱·소유자. */
    static final class Bolt extends EntityStateImpl implements org.domi.furnace.api.entity.LightningState {

        private final org.domi.furnace.server.entity.LightningBolt b;

        Bolt(PluginHost host, org.domi.furnace.server.entity.LightningBolt b) {
            super(host, b);
            this.b = b;
        }

        @Override public int life() { check(); return b.life(); }

        @Override public void setLife(int ticks) { if (writable()) b.setLife(ticks); }

        @Override public int flashes() { check(); return b.flashes(); }

        @Override public void setFlashes(int flashes) { if (writable()) b.setFlashes(flashes); }

        @Override public boolean effect() { check(); return b.isEffect(); }

        @Override
        public java.util.UUID causingPlayer() {
            check();
            var c = b.cause();
            return c == null ? null : c.uuid();
        }

        @Override
        public void setCausingPlayer(java.util.UUID player) {
            if (!writable()) return;
            Object o = player == null ? null : b.level().getTargetableByUuid(player);
            b.setCause(o instanceof org.domi.furnace.server.entity.Player x ? x : null);
        }
    }

    static final class Fangs extends EntityStateImpl implements org.domi.furnace.api.entity.EvokerFangsState {

        private final org.domi.furnace.server.entity.EvokerFangs f;

        Fangs(PluginHost host, org.domi.furnace.server.entity.EvokerFangs f) {
            super(host, f);
            this.f = f;
        }

        @Override public int attackDelay() { check(); return f.warmupDelayTicks(); }

        @Override public void setAttackDelay(int ticks) { if (writable()) f.setWarmupDelayTicks(ticks); }

        @Override
        public UUID ownerUuid() {
            check();
            var o = f.getOwner();
            return o == null ? null : o.uuid();
        }

        @Override
        public void setOwnerUuid(UUID owner) {
            if (!writable()) return;
            Object o = owner == null ? null : f.level().getTargetableByUuid(owner);
            f.setOwner(o instanceof LivingEntity le ? le : null);
        }
    }
}
