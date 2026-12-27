// 바닐라 AbstractArrow: 날아가며 중력 0.05·공기 0.99(물 0.6)로 줄고, 블록에 박히면 1200틱 뒤 사라지며, 엔티티를 맞추면 속력 × 기본 피해(2)만큼 때린다.
// 생물에 맞으면(관통 화살이 아니면) 박힌 화살 수가 늘고, 광산 수레도 맞춘다(불붙은 화살이 TNT 수레를 터뜨림). 줍기는 pickup 규칙(허용/창조 전용/불가).
// TODO: 광산 수레 외 Targetable 이 아닌 엔티티(배·액자·그림·Interaction)는 아직 투사체에 맞지 않는다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockInfo;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.damage.DamageType;
import org.domi.furnace.server.entity.ai.control.Mth;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.projectile.AbstractArrow")
public abstract class AbstractArrow extends Projectile {

    /** Paper AbstractArrow.preOnHit: 플러그인이 취소한 엔티티는 관통 화살이 다시 찾지 않게 관통 제외에 넣는다. */
    @Override
    protected void preOnHit(Hit hit) {
        super.preOnHit(hit);
        if (hit.isEntity() && hitCancelled && getPierceLevel() > 0) {
            if (piercedEntities == null) piercedEntities = new java.util.HashSet<>(5);
            piercedEntities.add(hit.target().id());
        }
    }

    /** 바닐라 AbstractArrow.canHitEntity: 이번에 이미 꿰뚫은 엔티티(piercingIgnoreEntityIds)는 다시 맞히지 않는다. */
    @Override
    protected boolean canHit(Object t) {
        return super.canHit(t) && (piercedEntities == null || !piercedEntities.contains(t instanceof Targetable tt ? tt.id() : ((Rider) t).id()));
    }
    public static final int DATA_ID_FLAGS = EntityDataIds.AbstractArrow_ID_FLAGS, DATA_PIERCE_LEVEL = EntityDataIds.AbstractArrow_PIERCE_LEVEL;
    public enum Pickup { DISALLOWED, ALLOWED, CREATIVE_ONLY }

    protected boolean inGround;
    protected int inGroundTime;
    public Pickup pickup = Pickup.DISALLOWED;
    public int shakeTime;
    private int life;
    private double baseDamage = 2.0;
    private int lastState = -1;
    private String soundEvent = "entity.arrow.hit";
    private java.util.Set<Integer> piercedEntities;
    /** 관통으로 죽인 생물들(killed_by_crossbow 용 — 관통 화살이 처음 맞을 때 만든다). */
    private java.util.List<Rider> piercedAndKilled;

    /** 호환 필드 연결({@code piercingIgnoreEntityIds}·{@code piercedAndKilledEntities}): 없으면 null, 돌려주는 모음은 사본. */
    public java.util.Set<Integer> piercedEntityIds() { return piercedEntities == null ? null : new java.util.LinkedHashSet<>(piercedEntities); }

    public void piercedEntityIds(java.util.Set<Integer> ids) { piercedEntities = ids == null ? null : new java.util.HashSet<>(ids); }

    public java.util.List<Rider> piercedAndKilled() { return piercedAndKilled == null ? null : new java.util.ArrayList<>(piercedAndKilled); }

    public void piercedAndKilled(java.util.List<Rider> killed) { piercedAndKilled = killed == null ? null : new java.util.ArrayList<>(killed); }
    /** 밀어내기 마법 단계(setKnockback). */
    private int knockback;

    protected AbstractArrow(EntityType type, ChunkLevel level, int id) { super(type, level, id); }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_ID_FLAGS, SetEntityData.SERIALIZER_BYTE, (byte) 0);
        entityData.define(DATA_PIERCE_LEVEL, SetEntityData.SERIALIZER_BYTE, (byte) 0);
    }

    /** Paper AbstractArrow.setOwner: 주인이 플레이어면 줍기 규칙이 창조 모드는 CREATIVE_ONLY, 아니면 ALLOWED 로 바뀐다. */
    @Override
    public void setOwner(Targetable o) {
        super.setOwner(o);
        if (o instanceof Player p) pickup = p.hasInfiniteMaterials() ? Pickup.CREATIVE_ONLY : Pickup.ALLOWED;
    }

    public boolean isCritArrow() { return ((Byte) entityData.get(DATA_ID_FLAGS) & 1) != 0; }

    public void setCritArrow(boolean v) { setFlag(1, v); }

    /** 바닐라 서버 쪽은 noPhysics 필드(깃발 비트는 클라이언트 동기화용 사본). */
    public boolean isNoPhysics() { return noPhysics; }

    /** 바닐라 setNoPhysics: 필드와 깃발 비트를 함께 쓴다(다른 엔티티와의 밀침·충돌이 필드를 본다). */
    public void setNoPhysics(boolean v) {
        noPhysics = v;
        setFlag(2, v);
    }

    private void setFlag(int f, boolean v) {
        byte b = (Byte) entityData.get(DATA_ID_FLAGS);
        entityData.set(DATA_ID_FLAGS, (byte) (v ? b | f : b & ~f));
    }

    public byte getPierceLevel() { return (Byte) entityData.get(DATA_PIERCE_LEVEL); }

    public void setPierceLevel(byte v) { entityData.set(DATA_PIERCE_LEVEL, v); }

    public void setBaseDamage(double d) { baseDamage = d; }

    public double getBaseDamage() { return baseDamage; }

    public void setSoundEvent(String s) { soundEvent = s; }

    @Override
    protected double defaultGravity() { return 0.05F; }

    public void setKnockback(int level) { knockback = level; }

    public int getKnockback() { return knockback; }

    /** Paper CraftAbstractArrow 가 쓰는 칸: 사라짐 시계(life)·소리 이름·박힘 여부. */
    public int life() { return life; }

    public void setLife(int v) { life = v; }

    public String soundEvent() { return soundEvent; }

    public boolean inGround() { return inGround; }

    /** 쇠뇌로 쏜 화살인가(깃발 4 — 쇠뇌가 만들 때 켜고 블록에 박히면 꺼진다). */
    public boolean isShotFromCrossbow() { return ((Byte) entityData.get(DATA_ID_FLAGS) & 4) != 0; }

    public void setShotFromCrossbow(boolean v) { setFlag(4, v); }

    /** AbstractArrow.shoot: 쏘면 사라짐 시계가 처음부터다. */
    @Override
    public void shoot(double dx, double dy, double dz, float speed, float inaccuracy) {
        super.shoot(dx, dy, dz, speed, inaccuracy);
        life = 0;
    }

    /** onHitEntity 의 밀어내기: 단계 × 0.6 × (1 − 넉백 저항)만큼 수평 속도 방향으로, 위로 0.1. */
    private void punch(Targetable target) {
        if (knockback <= 0) return;
        var key = org.domi.furnace.server.attribute.Attribute.KNOCKBACK_RESISTANCE;
        double resist = Math.max(0.0, 1.0 - (target instanceof Player p ? p.attributes().value(key) : ((LivingEntity) target).attributeValue(key)));
        double hx = vx(), hz = vz();
        double len = Math.sqrt(hx * hx + hz * hz);
        if (len < 1.0E-4) return;
        double scale = knockback * 0.6 * resist;
        double sx = hx / len * scale, sz = hz / len * scale;
        if (sx * sx + sz * sz > 0.0) target.pushBy(sx, 0.1, sz, this);
    }

    /** AbstractArrow.setEnchantmentEffectsFromEntity: 피해량 = 세기 × 2 + 난이도별 무작위에 쏜 쪽 장비의 힘·밀어내기·화염을 더한다. */
    public void setEnchantmentEffectsFromEntity(LivingEntity shooter, float power) {
        int powerLevel = Enchants.level("power", shooter), punchLevel = Enchants.level("punch", shooter);
        setBaseDamage(power * 2.0F + random.triangle(level.difficulty() * 0.11, 0.57425));
        if (powerLevel > 0) setBaseDamage(getBaseDamage() + powerLevel * 0.5 + 0.5);
        if (punchLevel > 0) setKnockback(punchLevel);
        if (Enchants.level("flame", shooter) > 0) igniteForSeconds(100.0F);
    }

    @Override
    public void tick() {
        super.tick();
        boolean noPhysics = isNoPhysics();
        double dmx = vx(), dmy = vy(), dmz = vz();
        if (xRotO == 0.0F && yRotO == 0.0F) {
            double h = Math.sqrt(dmx * dmx + dmz * dmz);
            setYRot((float) (Mth.atan2(dmx, dmz) * (double) (180.0F / (float) Math.PI)));
            setXRot((float) (Mth.atan2(dmy, h) * (double) (180.0F / (float) Math.PI)));
            yRotO = yRot();
            xRotO = xRot();
        }
        Pos pos = blockPosition();
        int state = level.getBlockState(pos);
        if (!BlockInfo.get().isAir(state) && !noPhysics) {
            var shape = BlockInfo.get().collisionShape(state);
            if (!shape.isEmpty()) {
                for (int i = 0; i < shape.boxCount(); i++) {
                    double[] b = shape.box(i);
                    if (x() >= pos.x() + b[0] && x() < pos.x() + b[3] && y() >= pos.y() + b[1] && y() < pos.y() + b[4] && z() >= pos.z() + b[2] && z() < pos.z() + b[5]) {
                        inGround = true;
                        break;
                    }
                }
            }
        }
        if (shakeTime > 0) shakeTime--;
        if (isInWaterOrRain() || B.is(state, "powder_snow")) clearFire();
        if (inGround && !noPhysics) {
            if (lastState != state && shouldFall()) startFalling();
            else tickDespawn();
            inGroundTime++;
            return;
        }
        if (tickCount > 200) tickDespawn();   // Paper: 오래 나는 화살도 사라짐 시계를 센다
        inGroundTime = 0;
        double sx = x(), sy = y(), sz = z();
        double ex = sx + dmx, ey = sy + dmy, ez = sz + dmz;
        var br = org.domi.furnace.server.block.Clip.clipCollider(level, org.domi.furnace.server.block.CollisionContext.of(this), sx, sy, sz, ex, ey, ez);
        if (!br.miss()) {
            ex = br.x();
            ey = br.y();
            ez = br.z();
        }
        Hit hit = br.miss() ? null : new Hit(null, br.pos(), br.face(), br.x(), br.y(), br.z());
        while (!isRemoved()) {
            Hit eh = findHitEntity(sx, sy, sz, ex, ey, ez);
            if (eh != null) hit = eh;
            if (hit != null && hit.isEntity()) {
                Targetable owner = getOwner();
                if (hit.target() instanceof Player victim && owner instanceof Player shooter && !shooter.canHarmPlayer(victim, level.pvp())) {
                    hit = null;   // PvP 규칙(pvp 꺼짐·같은 팀 아군 피해 꺼짐): 사람은 화살을 통과시킨다
                    eh = null;
                }
            }
            if (hit != null && !noPhysics) {
                preOnHit(hit);
                hasImpulse = true;
            }
            if (eh == null || getPierceLevel() <= 0) break;
            hit = null;
        }
        dmx = vx();
        dmy = vy();
        dmz = vz();
        double nx = x() + dmx, ny = y() + dmy, nz = z() + dmz;
        double h = Math.sqrt(dmx * dmx + dmz * dmz);
        if (noPhysics) setYRot((float) (Mth.atan2(-dmx, -dmz) * (double) (180.0F / (float) Math.PI)));
        else setYRot((float) (Mth.atan2(dmx, dmz) * (double) (180.0F / (float) Math.PI)));
        setXRot((float) (Mth.atan2(dmy, h) * (double) (180.0F / (float) Math.PI)));
        setXRot(lerpRotation(xRotO, xRot()));
        setYRot(lerpRotation(yRotO, yRot()));
        float inertia = 0.99F;
        if (isInWater()) inertia = waterInertia();
        setDeltaMovement(vx() * inertia, vy() * inertia, vz() * inertia);
        if (!noPhysics) applyGravity();
        setPos(nx, ny, nz);
        checkInsideBlocks();   // 날아가며 지난 칸: 불·나무 압력판·인계철선·화살 버튼
    }

    protected float waterInertia() { return 0.6F; }

    /** 스스로가 아닌 이동(피스톤 등)으로 박힌 곳에서 떨어지면 떨어지기 시작한다. */
    @Override
    protected void moveBody(int mover, double dx, double dy, double dz) {
        super.moveBody(mover, dx, dy, dz);
        if (mover != MOVER_SELF && shouldFall()) startFalling();
    }

    private boolean shouldFall() {
        return inGround && level.noCollision(new AABB(x(), y(), z(), x(), y(), z()).inflate(0.06));   // 바닐라: 위치 점을 0.06 넓힌 상자(몸 상자 아님)
    }

    private void startFalling() {
        inGround = false;
        setDeltaMovement(vx() * (random.nextFloat() * 0.2F), vy() * (random.nextFloat() * 0.2F), vz() * (random.nextFloat() * 0.2F));
        life = 0;
    }

    /** Spigot AbstractArrow.inactiveTick: 박혀 있으면 사라짐 시계(life)만 센다(사라짐 판정은 다시 활성일 때). */
    @Override
    public void inactiveTick() {
        if (inGround) life += 1;
        super.inactiveTick();
    }

    /** furnace.yml projectiles.*-despawn-ticks, 음수면 사라지지 않는다. Paper 순서: 크리에이티브 > 사람 아님 > 보통. */
    protected int despawnTicks(org.domi.furnace.server.config.game.GameValues g) {
        int t = -2;
        if (pickup == Pickup.CREATIVE_ONLY) t = g.i(org.domi.furnace.server.config.game.GameKeys.CREATIVE_ARROW_DESPAWN);
        else if (pickup == Pickup.DISALLOWED) t = g.i(org.domi.furnace.server.config.game.GameKeys.MOB_ARROW_DESPAWN);
        return t != -2 ? t : g.i(org.domi.furnace.server.config.game.GameKeys.ARROW_DESPAWN);
    }

    protected void tickDespawn() {
        life++;
        int limit = despawnTicks(level.game());
        if (limit >= 0 && life >= limit) discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN);
    }

    @Override
    protected void onHitEntity(Hit hit) {
        Targetable target = hit.target();
        double speed = Math.sqrt(vx() * vx() + vy() * vy() + vz() * vz());
        float fspeed = (float) speed;
        int damage = (int) Math.ceil(Math.clamp(fspeed * baseDamage, 0.0, 2.147483647E9));
        if (getPierceLevel() > 0) {
            if (piercedEntities == null) piercedEntities = new java.util.HashSet<>(5);
            if (piercedAndKilled == null) piercedAndKilled = new java.util.ArrayList<>(5);
            if (piercedEntities.size() >= getPierceLevel() + 1) {
                discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.HIT);
                return;
            }
            piercedEntities.add(target.id());
        }
        if (isCritArrow()) {
            long extra = random.nextInt(damage / 2 + 2);   // 바닐라: 화살 자신의 엔티티 난수
            damage = (int) Math.min(extra + damage, Integer.MAX_VALUE);
        }
        Targetable owner = getOwner();
        if (owner instanceof LivingEntity le && !(target instanceof EntityTarget)) le.setLastHurtMob(target);
        else if (owner instanceof Player op) {   // 길들인 늑대가 주인이 쏜 대상을 문다(다른 region 의 플레이어일 수 있다)
            Targetable victim = target instanceof LivingEntity || target instanceof Player ? target : null;
            op.runOnOwnerOrNow(() -> op.setLastHurtMob(victim));
        }
        boolean enderman = target instanceof Entity e && e.type().name().equals("minecraft:enderman");
        Entity burnTarget = EntityTarget.unwrap(target) instanceof Entity e ? e : null;   // 생물이 아닌 것도 불이 붙는다
        int oldFire = burnTarget != null ? burnTarget.remainingFireTicks() : 0;
        if (isOnFire() && !enderman && burnTarget != null) Combust.byEntity(level, burnTarget, this, 5.0F);   // Paper EntityCombustByEntityEvent(화살, 대상)
        Player burnPlayer = target instanceof Player pl ? pl : null;
        int oldPlayerFire = burnPlayer != null ? burnPlayer.remainingFireTicks() : 0;
        if (isOnFire() && burnPlayer != null) Combust.byEntity(level, burnPlayer, this, 5.0F);
        Entity.Damage dmg = new Entity.Damage("arrow", false, false, false);
        Mob attacker = owner instanceof Mob m ? m : null;
        float amount = (float) damage;
        // Paper: 치명타 화살이면 damageSource.critical()(플러그인 EntityDamageByEntityEvent.isCritical), 직접 엔티티는 이 화살
        boolean hurt = org.domi.furnace.server.entity.damage.DamageContext.run(new org.domi.furnace.server.entity.damage.DamageContext.Extras(null, null, 0, null, this, isCritArrow() ? org.domi.furnace.server.entity.damage.DamageContext.CRITICAL : 0, false, null), () -> {
            if (target instanceof EntityTarget w) return w.entity.hurtByVia(dmg, amount, owner, this);   // 직접 원인(화살)을 넘긴다
            if (target instanceof LivingEntity le) return le.hurtByVia(dmg, amount, owner, this);
            if (target instanceof Player pl) return pl.hurtByVia(dmg, amount, owner, this);   // 막기 방향·관통은 화살로, 주인이 플레이어면 pvp 를 본다
            return target.hurtByMob(dmg, amount, attacker);
        });
        if (hurt) {
            if (enderman) return;
            if (target instanceof LivingEntity || target instanceof Player) hitLiving(target, owner);
            playSound(soundEvent, 1.0F, 1.2F / (random.nextFloat() * 0.2F + 0.9F));
            if (getPierceLevel() <= 0) discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.HIT);
        } else {
            if (burnTarget != null) burnTarget.setRemainingFireTicks(oldFire);
            if (burnPlayer != null) burnPlayer.runOnOwner(() -> burnPlayer.setRemainingFireTicks(oldPlayerFire));
            // 막히거나 무적이면 속도 × -0.1, 방향 180도. 거의 멈췄으면 (줍기 가능 시 아이템을 떨구고) 사라진다
            setDeltaMovement(vx() * -0.1, vy() * -0.1, vz() * -0.1);
            setYRot(yRot() + 180.0F);
            yRotO += 180.0F;
            if (vx() * vx() + vy() * vy() + vz() * vz() < 1.0E-7) {
                if (pickup == Pickup.ALLOWED) {
                    ItemStack stack = getPickupItem();
                    if (!stack.isEmpty()) {
                        var ie = new ItemEntity(level, level.nextEntityId(), x(), y() + 0.1F, z(), stack);
                        ie.setDefaultPickUpDelay();
                        dropItemEntity(ie);
                    }
                }
                discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.HIT);
            }
        }
    }

    /**
     * 바닐라 onHitEntity 의 살아 있는 대상 갈래(몹·플레이어 같은 순서): 박힌 화살 수 → 밀어내기 → 가시·맞은 뒤 마법(쏜 쪽이 생물일 때) → 화살 효과 → 맞힌 플레이어에게 소리 → 관통으로 죽인 목록 →
     * 쇠뇌로 죽였으면 killed_by_crossbow(관통이면 지금까지 죽인 목록, 아니면 이번 대상).
     */
    private void hitLiving(Targetable target, Targetable owner) {
        if (getPierceLevel() <= 0) {   // 몸에 박힌 화살
            if (target instanceof LivingEntity le) le.changeArrowCount(le.getArrowCount() + 1);
            else if (target instanceof Player pl) pl.runOnOwner(() -> pl.changeArrowCount(pl.arrowCount() + 1, false));   // 다른 region 의 플레이어일 수 있다
        }
        punch(target);
        enchantDamageEffects(owner, target);
        doPostHurtEffects(target);
        if (owner instanceof Player op && target instanceof Player && target != owner && !isSilent()) {
            op.send(new org.domi.furnace.server.net.protocol.play.GameEvent(org.domi.furnace.server.net.protocol.play.GameEvent.ARROW_HIT_PLAYER, 0.0F));
        }
        boolean killed = !target.isAlive();
        if (killed && piercedAndKilled != null) piercedAndKilled.add((Rider) target);
        if (owner instanceof Player op && isShotFromCrossbow() && (piercedAndKilled != null || killed)) {
            var victims = AdvTriggers.lootOfAll(piercedAndKilled != null ? piercedAndKilled : java.util.List.of((Rider) target));
            op.triggerAdvancement(a -> a.triggerVictims("minecraft:killed_by_crossbow", victims));
        }
    }

    /** 바닐라 doPostHurtEffects: 맞은 몹이나 플레이어에게 {@link #hitEffects} 를 건다(원인 ARROW). */
    protected final void doPostHurtEffects(Targetable target) {
        for (var e : hitEffects()) {
            if (target instanceof LivingEntity le) le.addEffect(e, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.ARROW);
            else if (target instanceof Player p) p.vitals().addEffect(e, effectSource(), org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.ARROW);
        }
    }

    /** 맞은 대상에게 걸 효과(걸 때마다 새 사본). 물약 화살·분광 화살만 있다. */
    protected java.util.List<org.domi.furnace.server.effect.MobEffectInstance> hitEffects() { return java.util.List.of(); }

    @Override
    protected void onHitBlock(Hit hit) {
        lastState = level.getBlockState(hit.blockPos());
        super.onHitBlock(hit);
        // 박힌 지점으로 속도 방향의 0.05 만큼 뒤로 붙는다
        double len = Math.sqrt(vx() * vx() + vy() * vy() + vz() * vz());
        double ox = hit.x() - x(), oy = hit.y() - y(), oz = hit.z() - z();
        setDeltaMovement(ox, oy, oz);
        double l2 = Math.sqrt(ox * ox + oy * oy + oz * oz);
        if (l2 > 0.0) setPos(x() - ox / l2 * 0.05F, y() - oy / l2 * 0.05F, z() - oz / l2 * 0.05F);
        playSound(soundEvent, 1.0F, 1.2F / (random.nextFloat() * 0.2F + 0.9F));
        inGround = true;
        shakeTime = 7;
        setCritArrow(false);
        setPierceLevel((byte) 0);
        setSoundEvent("entity.arrow.hit");   // 삼지창도 한 번 박히면 화살 소리로 바뀐다
        setShotFromCrossbow(false);
        piercedEntities = null;
        if (piercedAndKilled != null) piercedAndKilled.clear();
    }

    /** AbstractArrow.playerTouch: 땅에 박혔고 흔들림이 끝나면 줍기 규칙에 따라 인벤토리로. Paper: 들어갈 자리가 있으면 PlayerPickupArrowEvent 가 아이템을 바꿀 수 있다. */
    @Override
    public void playerTouch(Player player) {
        if (!(inGround || isNoPhysics()) || shakeTime > 0) return;
        ItemStack stack = getPickupItem();
        if (pickup == Pickup.ALLOWED && !stack.isEmpty() && level.gameEvents().listensPickupArrow() && player.inventory().canHold(stack, 64) > 0) {
            var item = new ItemEntity(level, level.nextEntityId(), x(), y(), z(), stack);
            if (!level.gameEvents().playerPickupArrow(player, item, this)) return;
            stack = item.getItem();
        }
        if (pickup == Pickup.ALLOWED && player.inventory().add(stack, false, 64, false).isEmpty() || pickup == Pickup.CREATIVE_ONLY && player.hasInfiniteMaterials()) {
            player.take(this, 1);
            discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.PICKUP);
        }
    }

    /** AbstractArrow(type, owner, level) 생성자: 쏜 쪽 눈높이 − 0.1 에서 시작하고, 플레이어가 쏘면 (창조 모드여도) 주울 수 있다. */
    public void startAt(Targetable owner) {
        setPos(owner.x(), owner.eyeY() - 0.1F, owner.z());
        setOwner(owner);
        if (owner instanceof Player) pickup = Pickup.ALLOWED;
    }

    /** 줍는 아이템(종류마다 화살·물약 화살·분광 화살·던진 삼지창). */
    public abstract ItemStack getPickupItem();

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        tag.putShort("life", (short) Math.min(life, Short.MAX_VALUE));   // 사라지는 시간을 길게 잡아도 음수로 뒤집히지 않게
        if (lastState >= 0) tag.putCompound("inBlockState", org.domi.furnace.server.block.entity.PistonMovingBlockEntity.writeBlockState(lastState));
        tag.putByte("shake", (byte) shakeTime);
        tag.putBoolean("inGround", inGround);
        tag.putByte("pickup", (byte) pickup.ordinal());
        tag.put("damage", baseDamage);
        tag.putBoolean("crit", isCritArrow());
        tag.putByte("PierceLevel", getPierceLevel());
        tag.putString("SoundEvent", soundEvent.indexOf(':') < 0 ? "minecraft:" + soundEvent : soundEvent);
        tag.putBoolean("ShotFromCrossbow", isShotFromCrossbow());
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        life = tag.getIntOr0("life");
        shakeTime = tag.getIntOr0("shake") & 255;
        inGround = tag.getBoolean("inGround");
        if (tag.contains("damage")) baseDamage = ((Number) tag.tags().get("damage")).doubleValue();
        int p = tag.getIntOr0("pickup");
        pickup = Pickup.values()[Math.max(0, Math.min(p, 2))];
        setCritArrow(tag.getBoolean("crit"));
        setPierceLevel((byte) tag.getIntOr0("PierceLevel"));
        if (tag.tags().get("SoundEvent") instanceof String s) soundEvent = s.replace("minecraft:", "");
        if (tag.tags().get("inBlockState") instanceof NbtCompound c) lastState = org.domi.furnace.server.block.entity.PistonMovingBlockEntity.readBlockState(c);
        setShotFromCrossbow(tag.getBoolean("ShotFromCrossbow"));
    }

    @Override public boolean isAttackable() { return false; }

    @Override
    protected float getEyeHeight(int pose, EntityDimensions d) { return 0.13F; }
}
