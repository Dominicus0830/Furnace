// 바닐라 AbstractArrow: 날아가며 중력 0.05·공기 0.99(물 0.6)로 줄고, 블록에 박히면 1200틱 뒤 사라지며, 엔티티를 맞추면 속력 × 기본 피해(2)만큼 때린다.
// 생물에 맞으면(관통 화살이 아니면) 박힌 화살 수가 늘고, 광산 수레도 맞춘다(불붙은 화살이 TNT 수레를 터뜨림). 줍기는 pickup 규칙(허용/창조 전용/불가).
// TODO: 광산 수레 외 Targetable 이 아닌 엔티티(배·액자·그림·Interaction)는 아직 투사체에 맞지 않는다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.BlockInfo;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.damage.DamageType;
import org.domi.furnace.server.entity.ai.control.Mth;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.projectile.AbstractArrow")
public abstract class AbstractArrow extends Projectile {

    /**
     * Paper AbstractArrow.preHitTargetOrDeflectSelf: 지난 적중을 플러그인이 취소했고 관통 화살이면 이번 대상 엔티티를 관통 제외에 넣고 묻는다
     * (취소된 엔티티를 한 번 더 묻고 다음 엔티티로 넘어간다 — 같은 엔티티를 끝없이 다시 찾지 않는다).
     */
    @Override
    protected boolean hitTargetOrDeflectSelf(Hit hit) {
        if (hit.isEntity() && hitCancelled && getPierceLevel() > 0) {
            if (piercedEntities == null) piercedEntities = new java.util.HashSet<>(5);
            piercedEntities.add(hit.target().id());
        }
        return super.hitTargetOrDeflectSelf(hit);
    }

    /** 바닐라 AbstractArrow.canHitEntity: 이번에 이미 꿰뚫은 엔티티(piercingIgnoreEntityIds)는 다시 맞히지 않는다. */
    @Override
    protected boolean canHit(Object t) {
        // 플레이어가 쏜 화살은 해칠 수 없는 플레이어(pvp 꺼짐·같은 팀 아군 피해 꺼짐)를 지나간다
        if (t instanceof Player victim && getOwner() instanceof Player shooter && !shooter.canHarmPlayer(victim, level.pvp())) return false;
        return super.canHit(t) && (piercedEntities == null || !piercedEntities.contains(t instanceof Targetable tt ? tt.id() : ((Rider) t).id()));
    }
    public static final int DATA_ID_FLAGS = EntityDataIds.AbstractArrow_ID_FLAGS, DATA_IN_GROUND = EntityDataIds.AbstractArrow_IN_GROUND, DATA_PIERCE_LEVEL = EntityDataIds.AbstractArrow_PIERCE_LEVEL;
    public enum Pickup { DISALLOWED, ALLOWED, CREATIVE_ONLY }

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
    protected ItemStack pickupItem = ItemStack.EMPTY;
    /** 쏜 무기(firedFromWeapon) — 힘·밀어내기 계산용. 무기 없이 생긴 화살은 null. */
    private ItemStack firedFromWeapon;

    protected AbstractArrow(EntityType type, ChunkLevel level, int id) { super(type, level, id); }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_ID_FLAGS, SetEntityData.SERIALIZER_BYTE, (byte) 0);
        entityData.define(DATA_PIERCE_LEVEL, SetEntityData.SERIALIZER_BYTE, (byte) 0);
        entityData.define(DATA_IN_GROUND, SetEntityData.SERIALIZER_BOOLEAN, false);
    }

    /** AbstractArrow.onSyncedDataUpdated: 첫 틱 뒤에 박힘 표시가 켜지면 흔들린다(흔들리는 동안은 줍지 못한다). */
    @Override
    protected void onSyncedDataUpdated(int index) {
        super.onSyncedDataUpdated(index);
        if (index == DATA_IN_GROUND && !firstTick && shakeTime <= 0 && inGround()) shakeTime = 7;
    }

    /**
     * Paper AbstractArrow.setOwner(entity, resetPickup)(javap 확인): 주인을 바꾸고, resetPickup 이면 플레이어 주인이고 줍기가 DISALLOWED 일 때만 ALLOWED 로
     * 바꾼다(그 밖에는 그대로). resetPickup 이 거짓이면 줍기 규칙을 건드리지 않는다.
     */
    public void setOwner(Targetable o, boolean resetPickup) {
        super.setOwner(o);
        if (resetPickup && o instanceof Player && pickup == Pickup.DISALLOWED) pickup = Pickup.ALLOWED;
    }

    @Override
    public void setOwner(Targetable o) {
        super.setOwner(o);
        if (o instanceof Player && pickup == Pickup.DISALLOWED) pickup = Pickup.ALLOWED;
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
    protected double defaultGravity() { return 0.05; }

    public ItemStack getWeaponItem() { return firedFromWeapon; }

    /** Paper CraftAbstractArrow 가 쓰는 칸: 사라짐 시계(life)·소리 이름·쏜 무기·박힘 여부. */
    public int life() { return life; }

    public void setLife(int v) { life = v; }

    public String soundEvent() { return soundEvent; }

    public void setFiredFromWeapon(ItemStack w) { firedFromWeapon = w; }

    /** 박혀 있나(클라이언트에도 보내는 데이터 칸). */
    public boolean inGround() { return (Boolean) entityData.get(DATA_IN_GROUND); }

    protected void setInGround(boolean v) { entityData.set(DATA_IN_GROUND, v); }

    /** 쇠뇌로 쏜 화살인가(바닐라 shotFromCrossbow 플래그 — 쇠뇌가 만든 발사체에만 켜진다). */
    public boolean isShotFromCrossbow() {
        return firedFromWeapon != null && "minecraft:crossbow".equals(org.domi.furnace.server.item.ItemTools.itemName(firedFromWeapon));
    }

    /**
     * AbstractArrow(type, owner, level, pickupItem, firedFromWeapon) 생성자의 나머지: 줍는 아이템(intangible_projectile 이면 창조 전용),
     * 아이템 이름, 무기 사본, 관통 수(projectile_piercing). 화염은 월드에 들어간 뒤 붙는다({@link #applyOnProjectileSpawned}).
     */
    public void initFromItem(Targetable owner, ItemStack pickup, ItemStack weapon) {
        setOwner(owner);
        pickupItem = pickup;
        applyComponentsFromItemStack(pickup);
        if (pickup.patch().entries().get("minecraft:intangible_projectile") != null) this.pickup = Pickup.CREATIVE_ONLY;
        if (weapon != null) {
            firedFromWeapon = weapon;
            int pierce = Math.max(0, org.domi.furnace.server.item.ItemTools.enchantmentLevel(weapon, "minecraft:piercing"));
            if (pierce > 0) setPierceLevel((byte) pierce);
        }
    }

    /** EnchantmentHelper.modifyDamage(무기): 힘 — 직접 공격자가 #arrows 면 +0.5 × 레벨. */
    double modifyDamage(double d) {
        if (firedFromWeapon == null || !(this instanceof Arrow || this instanceof SpectralArrow)) return d;
        int power = org.domi.furnace.server.item.ItemTools.enchantmentLevel(firedFromWeapon, "minecraft:power");
        float f = (float) d;
        if (power > 0) f += 0.5F * power;
        return Math.max(0.0F, f);
    }

    /** AbstractArrow.doKnockback: 밀어내기 레벨(#arrows) × 0.6 × (1 − 넉백 저항)만큼 수평 속도 방향으로, 위로 0.1. */
    protected void doKnockback(Targetable target) {
        double kb = 0.0;
        if (firedFromWeapon != null && (this instanceof Arrow || this instanceof SpectralArrow)) {
            int punch = org.domi.furnace.server.item.ItemTools.enchantmentLevel(firedFromWeapon, "minecraft:punch");
            if (punch > 0) kb = (float) punch;
        }
        if (kb > 0.0) {
            var key = org.domi.furnace.server.attribute.Attribute.KNOCKBACK_RESISTANCE;
            double resist = Math.max(0.0, 1.0 - (target instanceof Player p ? p.attributes().value(key) : ((LivingEntity) target).attributeValue(key)));
            double hx = vx(), hz = vz();
            double len = Math.sqrt(hx * hx + hz * hz);
            if (len < 1.0E-5F) return;
            double sx = hx / len * (kb * 0.6 * resist), sz = hz / len * (kb * 0.6 * resist);
            if (sx * sx + sz * sz > 0.0) {
                target.pushBy(sx, 0.1, sz, this);
            }
        }
    }

    /** AbstractArrow.setEnchantmentEffectsFromEntity: 피해량 = 힘 × 2 + 난이도별 무작위(난이도 × 0.11, 0.57425 사이). */
    public void setEnchantmentEffectsFromEntity(float power) {
        setBaseDamage(power * 2.0F + random.triangle(level.difficulty() * 0.11, 0.57425));
    }

    /**
     * 박혀 있으면 사라짐 시계와 지나간 블록 효과만, 날고 있으면 방향 → 움직이며 맞기 → 감속 → 중력 → 공통 틱 순서다.
     * 200틱을 넘게 산 화살은 날고 있어도 사라짐 시계가 간다.
     */
    @Override
    public void tick() {
        boolean physics = !isNoPhysics();
        double mx = vx(), my = vy(), mz = vz();
        Pos pos = blockPosition();
        int state = level.getBlockState(pos);
        if (physics && !BlockInfo.get().isAir(state) && insideCollision(pos, state)) {
            setDeltaMovement(0.0, 0.0, 0.0);
            setInGround(true);
        }
        if (shakeTime > 0) shakeTime--;
        if (isInWaterOrRain()) clearFire();   // 가루눈은 칸 순회의 EXTINGUISH 가 끈다
        if (inGround() && physics) {
            if (lastState != state && shouldFall()) startFalling();
            else tickDespawn();
            inGroundTime++;
            if (isAlive()) applyEffectsFromBlocks();
            setSharedFlagOnFire(remainingFireTicks() > 0);   // 박힌 화살은 공통 틱이 없어 여기서 불 표시를 맞춘다
            return;
        }
        if (tickCount > 200) tickDespawn();
        inGroundTime = 0;
        float toYaw = physics ? (float) (Mth.atan2(mx, mz) * (double) (180.0F / (float) Math.PI)) : (float) (Mth.atan2(-mx, -mz) * (double) (180.0F / (float) Math.PI));
        float toPitch = (float) (Mth.atan2(my, Math.sqrt(mx * mx + mz * mz)) * (double) (180.0F / (float) Math.PI));
        setXRot(lerpRotation(xRot(), toPitch));
        setYRot(lerpRotation(yRot(), toYaw));
        // 1.21.4: 물속 감속은 움직이기 전에(맞히는 속력이 준다 — 이번 틱 가는 거리는 감속 전 값), 공기 감속은 움직인 뒤에
        if (isInWater()) setDeltaMovement(vx() * waterInertia(), vy() * waterInertia(), vz() * waterInertia());
        if (physics) {
            stepMoveAndHit(clipIncludingBorder(x(), y(), z(), x() + mx, y() + my, z() + mz), x() + mx, y() + my, z() + mz);
        } else {
            setPos(x() + mx, y() + my, z() + mz);
            applyEffectsFromBlocks();
        }
        if (!isInWater()) setDeltaMovement(vx() * 0.99F, vy() * 0.99F, vz() * 0.99F);
        if (physics && !inGround()) applyGravity();
        super.tick();
    }

    /** 지금 자리가 그 칸의 충돌 모양 안인가. */
    private boolean insideCollision(Pos pos, int state) {
        var shape = BlockInfo.get().collisionShape(state);
        for (int i = 0; i < shape.boxCount(); i++) {
            double[] b = shape.box(i);
            if (x() >= pos.x() + b[0] && x() < pos.x() + b[3] && y() >= pos.y() + b[1] && y() < pos.y() + b[4] && z() >= pos.z() + b[2] && z() < pos.z() + b[5]) return true;
        }
        return false;
    }

    /** 막힌 블록(없으면 끝점)까지 가며 맞은 엔티티마다 그 자리에 서서 맞힌다. 관통 화살은 튕기지 않는 한 다음 엔티티로 이어 간다. */
    private void stepMoveAndHit(Hit block, double tx, double ty, double tz) {
        if (block != null) {
            tx = block.x();
            ty = block.y();
            tz = block.z();
        }
        while (isAlive()) {
            double fx = x(), fy = y(), fz = z();
            Hit target = findHitEntity(fx, fy, fz, tx, ty, tz);
            if (target != null) setPos(target.x(), target.y(), target.z());
            else setPos(tx, ty, tz);
            applyEffectsFromBlocks(fx, fy, fz, x(), y(), z());
            handlePortalIfInside();
            if (target == null) {
                if (isAlive() && block != null) {
                    hitTargetOrDeflectSelf(block);
                    hasImpulse = true;
                }
                break;
            }
            if (isAlive() && !noPhysics) {
                boolean deflected = hitTargetOrDeflectSelf(target);
                hasImpulse = true;
                if (getPierceLevel() <= 0 || deflected) break;
            }
        }
    }

    /** 박힌 화살은 거품 기둥에도 밀림에도 움직이지 않는다. */
    @Override
    public boolean isPushedByFluid() { return !inGround(); }

    @Override
    public void onAboveBubbleCol(boolean down, org.domi.furnace.server.block.BlockLevel level, org.domi.furnace.server.block.Pos pos) {
        if (!inGround()) super.onAboveBubbleCol(down, level, pos);
    }

    @Override
    public void onInsideBubbleColumn(boolean down) {
        if (!inGround()) super.onInsideBubbleColumn(down);
    }

    @Override
    public void push(double dx, double dy, double dz) {
        if (!inGround()) super.push(dx, dy, dz);
    }

    @Override
    public void pushBy(double dx, double dy, double dz, Rider pusher) {
        if (!inGround()) super.pushBy(dx, dy, dz, pusher);
    }

    /** 월드 보더에 막히면 튕겨 나온다. */
    @Override protected boolean shouldBounceOnWorldBorder() { return true; }

    protected float waterInertia() { return 0.6F; }

    /** 스스로가 아닌 이동(피스톤 등)으로 박힌 곳에서 떨어지면 떨어지기 시작한다. */
    @Override
    protected void moveBody(int mover, double dx, double dy, double dz) {
        super.moveBody(mover, dx, dy, dz);
        if (mover != MOVER_SELF && shouldFall()) startFalling();
    }

    private boolean shouldFall() {
        return inGround() && level.noCollision(new AABB(x(), y(), z(), x(), y(), z()).inflate(0.06));   // 바닐라: 위치 점을 0.06 넓힌 상자(몸 상자 아님)
    }

    private void startFalling() {
        setInGround(false);
        setDeltaMovement(vx() * (random.nextFloat() * 0.2F), vy() * (random.nextFloat() * 0.2F), vz() * (random.nextFloat() * 0.2F));
        life = 0;
    }

    /** Spigot AbstractArrow.inactiveTick: 박혀 있으면 사라짐 시계(life)만 센다(사라짐 판정은 다시 활성일 때). */
    @Override
    public void inactiveTick() {
        if (inGround()) life += 1;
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
        double base = modifyDamage(baseDamage);
        int damage = (int) Math.ceil(Math.clamp(fspeed * base, 0.0, 2.147483647E9));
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
        Entity.Damage dmg = new Entity.Damage(owner instanceof Player ? "arrow" : "arrow", false, false, false);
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
            // 막히거나 무적이면 deflect(REVERSE) 후 속도 × 0.2. 거의 멈췄으면 (줍기 가능 시 아이템을 떨구고) 사라진다
            deflect(Deflection.REVERSE, target, getOwner(), false);
            setDeltaMovement(vx() * 0.2, vy() * 0.2, vz() * 0.2);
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
     * 바닐라 onHitEntity 의 살아 있는 대상 갈래(몹·플레이어 같은 순서): 박힌 화살 수 → 밀어내기 → 화살 효과 → 맞힌 플레이어에게 소리 → 관통으로 죽인 목록 →
     * 죽였으면 killed_by_arrow(관통이면 지금까지 죽인 목록, 아니면 이번 대상).
     */
    private void hitLiving(Targetable target, Targetable owner) {
        if (getPierceLevel() <= 0) {   // 몸에 박힌 화살
            if (target instanceof LivingEntity le) le.changeArrowCount(le.getArrowCount() + 1);
            else if (target instanceof Player pl) pl.runOnOwner(() -> pl.changeArrowCount(pl.arrowCount() + 1, false));   // 다른 region 의 플레이어일 수 있다
        }
        doKnockback(target);
        doPostHurtEffects(target);
        if (owner instanceof Player op && target instanceof Player && target != owner && !isSilent()) {
            op.send(new org.domi.furnace.server.net.protocol.play.GameEvent(org.domi.furnace.server.net.protocol.play.GameEvent.ARROW_HIT_PLAYER, 0.0F));
        }
        boolean killed = !target.isAlive();
        if (killed && piercedAndKilled != null) piercedAndKilled.add((Rider) target);
        if (owner instanceof Player op && (piercedAndKilled != null || killed)) {
            var victims = AdvTriggers.lootOfAll(piercedAndKilled != null ? piercedAndKilled : java.util.List.of((Rider) target));
            var weapon = firedFromWeapon == null ? null : org.domi.furnace.server.ServerCore.lootStackOf(firedFromWeapon);
            op.triggerAdvancement(a -> a.triggerVictims("minecraft:killed_by_arrow", victims, weapon));
        }
    }

    /** 바닐라 doPostHurtEffects: 맞은 몹이나 플레이어에게 {@link #hitEffects} 를 건다(원인 ARROW). */
    protected final void doPostHurtEffects(Targetable target) {
        for (var e : hitEffects()) {
            if (target instanceof LivingEntity le) le.addEffect(e, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.ARROW);
            else if (target instanceof Player p) p.vitals().addEffect(e, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.ARROW);
        }
    }

    /** 맞은 대상에게 걸 효과(걸 때마다 새 사본). 물약 화살·분광 화살만 있다. */
    protected java.util.List<org.domi.furnace.server.effect.MobEffectInstance> hitEffects() { return java.util.List.of(); }

    @Override
    protected void onHitBlock(Hit hit) {
        lastState = level.getBlockState(hit.blockPos());
        super.onHitBlock(hit);
        // 이미 박힌 지점에 서 있다. 날아온 쪽으로 축마다 0.05 물러나 멈춘다
        setPos(x() - Math.signum(vx()) * 0.05F, y() - Math.signum(vy()) * 0.05F, z() - Math.signum(vz()) * 0.05F);
        setDeltaMovement(0.0, 0.0, 0.0);
        playSound(soundEvent, 1.0F, 1.2F / (random.nextFloat() * 0.2F + 0.9F));
        setInGround(true);
        shakeTime = 7;
        setCritArrow(false);
        setPierceLevel((byte) 0);
        setSoundEvent("entity.arrow.hit");   // 삼지창도 한 번 박히면 화살 소리로 바뀐다
        piercedEntities = null;
        if (piercedAndKilled != null) piercedAndKilled.clear();
    }

    /** AbstractArrow.playerTouch: 땅에 박혔고 흔들림이 끝나면 줍기 규칙에 따라 인벤토리로. */
    @Override
    public void playerTouch(Player player) {
        if ((inGround() || isNoPhysics()) && shakeTime <= 0) {
            ItemStack picked = null;
            if (pickup == Pickup.ALLOWED && level.gameEvents().listensPickupArrow()) {   // Paper: 들어갈 자리가 있을 때만 PlayerPickupArrowEvent
                ItemStack stack = getPickupItem();
                if (!stack.isEmpty() && player.inventory().canHold(stack, 64) > 0) {
                    var item = new ItemEntity(level, level.nextEntityId(), x(), y(), z(), stack);
                    if (!level.gameEvents().playerPickupArrow(player, item, this)) return;
                    picked = item.getItem();
                }
            }
            if (picked != null ? player.inventory().add(picked, false, 64, false).isEmpty() : tryPickup(player)) {
                player.take(this, 1);
                discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.PICKUP);
            }
        }
    }

    /** AbstractArrow.tryPickup: 줍기 규칙. */
    protected boolean tryPickup(Player player) {
        return switch (pickup) {
            case DISALLOWED -> false;
            case ALLOWED -> player.inventory().add(getPickupItem(), false, 64, false).isEmpty();
            case CREATIVE_ONLY -> player.hasInfiniteMaterials();
        };
    }

    protected abstract ItemStack getDefaultPickupItem();

    /** /item replace entity ... contents(0) 의 읽기: 바닐라 getPickupItem. */
    public ItemStack pickupItemStack() { return getPickupItem(); }

    /** 저장된 줍는 아이템 그대로(Paper 의 공개 필드 pickupItemStack — getPickupItem 처럼 빈 값을 기본으로 바꾸지 않는다). */
    public ItemStack pickupItemRaw() { return pickupItem; }

    /** 바닐라 setPickupItemStack(/item 칸 0 의 쓰기): 빈 스택이면 기본 줍는 아이템으로 되돌린다(getPickupItem 이 빈 값을 기본으로 읽는다). */
    public void setPickupItemStack(ItemStack stack) { pickupItem = stack; }

    /** 바닐라는 pickupItemStack.copy(). ItemStack 이 불변 record(ComponentPatch 도 불변)라 그대로 돌려줘도 같다. */
    protected ItemStack getPickupItem() { return pickupItem.isEmpty() ? getDefaultPickupItem() : pickupItem; }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        tag.putShort("life", (short) Math.min(life, Short.MAX_VALUE));   // 사라지는 시간을 길게 잡아도 음수로 뒤집히지 않게
        if (lastState >= 0) tag.putCompound("inBlockState", org.domi.furnace.server.block.entity.PistonMovingBlockEntity.writeBlockState(lastState));
        tag.putByte("shake", (byte) shakeTime);
        tag.putBoolean("inGround", inGround());
        tag.putByte("pickup", (byte) pickup.ordinal());
        tag.put("damage", baseDamage);
        tag.putBoolean("crit", isCritArrow());
        tag.putByte("PierceLevel", getPierceLevel());
        tag.putString("SoundEvent", soundEvent.indexOf(':') < 0 ? "minecraft:" + soundEvent : soundEvent);
        tag.putCompound("item", ItemStackNbt.write(getPickupItem()));
        if (firedFromWeapon != null && !firedFromWeapon.isEmpty()) tag.putCompound("weapon", ItemStackNbt.write(firedFromWeapon));
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        life = tag.getIntOr0("life");
        shakeTime = tag.getIntOr0("shake") & 255;
        setInGround(tag.getBoolean("inGround"));
        if (tag.contains("damage")) baseDamage = ((Number) tag.tags().get("damage")).doubleValue();
        int p = tag.getIntOr0("pickup");
        pickup = Pickup.values()[Math.max(0, Math.min(p, 2))];
        setCritArrow(tag.getBoolean("crit"));
        setPierceLevel((byte) tag.getIntOr0("PierceLevel"));
        if (tag.tags().get("SoundEvent") instanceof String s) soundEvent = s.replace("minecraft:", "");
        if (tag.tags().get("inBlockState") instanceof NbtCompound c) lastState = org.domi.furnace.server.block.entity.PistonMovingBlockEntity.readBlockState(c);
        if (tag.tags().get("item") instanceof NbtCompound c) {   // 옛 파일에는 없다 — 기본 줍는 아이템
            ItemStack s = ItemStackNbt.read(c);
            if (!s.isEmpty()) setPickupItemStack(s);   // 화살은 potion_contents 로 효과·색을 다시 정한다
        }
        if (tag.tags().get("weapon") instanceof NbtCompound c) {
            ItemStack s = ItemStackNbt.read(c);
            if (!s.isEmpty()) firedFromWeapon = s;
        }
    }

    @Override public boolean isPickable() { return !inGround(); }

    /** AbstractArrow.isAttackable: redirectable_projectile 태그일 때만(화살은 아니다). */
    @Override public boolean isAttackable() { return isRedirectable(); }
}
