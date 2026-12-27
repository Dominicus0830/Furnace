// 바닐라 FireworkRocketEntity: 폭죽 로켓. 위로 날다 수명(10 × 비행 시간 + 무작위)이 다하거나 무언가에 맞으면 터지고, 폭발 장식이 있으면 5 칸 안 생물에게 피해를 준다.
// 겉날개 비행 중 쓴 로켓은 플레이어에 붙어(attached) 매 틱 그 deltaMovement 를 가속한다. 폭발 장식 입자는 클라이언트가 이벤트 17 로 그린다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.net.io.nbt.NbtList;
import java.util.List;
import java.util.Map;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.projectile.FireworkRocketEntity")
public class FireworkRocketEntity extends Projectile {
    public static final int DATA_ID_FIREWORKS_ITEM = EntityDataIds.FireworkRocketEntity_DATA_ID_FIREWORKS_ITEM, DATA_ATTACHED_TO_TARGET = EntityDataIds.FireworkRocketEntity_DATA_ATTACHED_TO_TARGET, DATA_SHOT_AT_ANGLE = EntityDataIds.FireworkRocketEntity_DATA_SHOT_AT_ANGLE;
    private int life, lifetime;
    /** 붙은 생물(바닐라 attachedToEntity — 저장하지 않는다): 서버 {@link Player} 나 {@link LivingEntity}. */
    private Object attached;
    /** Paper spawningEntity: 폭죽을 쏜 엔티티의 UUID(플레이어·쇠뇌, 발사기는 null). 소유자를 나중에 바꿔도 그대로다. */
    private java.util.UUID spawningEntity;

    public FireworkRocketEntity(ChunkLevel level, int id) { super(EntityType.FIREWORK_ROCKET, level, id); }

    public FireworkRocketEntity(ChunkLevel level, int id, double x, double y, double z, ItemStack stack) {
        this(level, id);
        setPos(x, y, z);
        int flight = 1;
        if (!stack.isEmpty() && stack.tag().present()) {
            entityData.set(DATA_ID_FIREWORKS_ITEM, stack);
            flight += stack.tag().nbt().getCompound("Fireworks").getByte("Flight");
        }
        setDeltaMovement(random.triangle(0.0, 0.002297), 0.05, random.triangle(0.0, 0.002297));
        lifetime = 10 * flight + random.nextInt(6) + random.nextInt(7);
    }

    /** new FireworkRocketEntity(level, owner, x, y, z, stack): 난수 소비는 owner 없는 생성자와 같고 소유자만 정한다. */
    public FireworkRocketEntity(ChunkLevel level, int id, Targetable owner, double x, double y, double z, ItemStack stack) {
        this(level, id, x, y, z, stack);
        setOwner(owner);
    }

    /** new FireworkRocketEntity(level, stack, shooter): 그 자리에서 만들고(난수 소비 같음) 소유자·붙은 대상을 정한다. */
    public FireworkRocketEntity(ChunkLevel level, int id, ItemStack stack, Player shooter) {
        this(level, id, shooter.x(), shooter.y(), shooter.z(), stack);
        setOwner(shooter);
        entityData.set(DATA_ATTACHED_TO_TARGET, shooter.entityId());
        attached = shooter;
        spawningEntity = shooter.uuid();
    }

    public java.util.UUID spawningEntity() { return spawningEntity; }

    public FireworkRocketEntity spawnedBy(java.util.UUID who) {
        spawningEntity = who;
        return this;
    }

    /** 붙은 생물({@link Player} 나 {@link LivingEntity}, 없으면 null). */
    public Object attachedTo() { return attached; }

    /** Paper CraftFirework#setAttachedTo(LivingEntity): 붙은 대상과 동기화 값(그 엔티티 번호)을 같이 바꾼다. 대상은 서버 {@link Player}·{@link LivingEntity}·null. */
    public void setAttachedTo(Object living) {
        if (living != null && !(living instanceof Player) && !(living instanceof LivingEntity)) throw new IllegalArgumentException("not a living entity: " + living);
        attached = living;
        entityData.set(DATA_ATTACHED_TO_TARGET, living == null ? null : living instanceof Player p ? p.entityId() : ((LivingEntity) living).id());
    }

    /** 호환 필드 리다이렉트 {@code attachedToEntity} 쓰기: 바닐라 대입처럼 필드만(동기화 값은 그대로 — 바닐라도 생성자 밖에서는 필드만 바꾼다). */
    public void setAttachedToField(Object living) {
        if (living != null && !(living instanceof Player) && !(living instanceof LivingEntity)) throw new IllegalArgumentException("not a living entity: " + living);
        attached = living;
    }

    /** Paper World#spawn(FIREWORK) 는 새 FireworkRocketEntity(level, x, y, z, 빈 아이템) — 빈 NBT 로 읽으면 0 이 되는 수명을 그 생성자처럼 정한다(비행 시간 1, 난수 소비 같음). */
    public void stillForSpawn() {   // Paper World#spawn(randomizeData=false): 정해진 속도·수명
        setDeltaMovement(0.0, 0.05, 0.0);
        lifetime = 16;
    }

    public void applyNewObjectDefaults() { lifetime = 10 + random.nextInt(6) + random.nextInt(7); }

    public int life() { return life; }

    public void setLife(int v) { life = v; }

    public int lifetime() { return lifetime; }

    public void setLifetime(int v) { lifetime = v; }

    /** 바닐라 아이템 데이터를 바꾼다(Paper CraftFirework#setItem). */
    public void setItem(ItemStack stack) { entityData.set(DATA_ID_FIREWORKS_ITEM, stack); }

    /** 기본 폭죽 아이템(Paper FireworkRocketEntity#getDefaultItem). */
    public static ItemStack defaultFireworkItem() { return defaultItem(); }

    /**
     * 붙은 로켓의 가속: look·0.1 + (look·1.5 − v)·0.5. 반환은 새 속도.
     */
    public static double[] boost(double vx, double vy, double vz, double lx, double ly, double lz) {
        return new double[] {vx + (lx * 0.1 + (lx * 1.5 - vx) * 0.5), vy + (ly * 0.1 + (ly * 1.5 - vy) * 0.5), vz + (lz * 0.1 + (lz * 1.5 - vz) * 0.5)};
    }

    /**
     * 붙은 생물(플레이어 아닌)을 따라간다 — 바닐라 tick 의 attachedToEntity 갈래: 겉날개 비행이면 시선 쪽으로 그 생물을 가속하고, 그 자리로 옮기고
     * 그 생물의 속도를 받는다. 그 생물이 다른 region 이면(경계를 막 넘은 틱) 그 상태를 만지지 않고 이번 틱은 제자리에 둔다 — 다음 틱 같은 region 이 되면 다시 따라간다.
     */
    private void followLiving(LivingEntity le) {
        if (le.level() != level) return;
        if (le.isFallFlyingFlag()) {
            double[] look = org.domi.furnace.server.block.Clip.viewVector(le.xRot(), le.yRot());
            double[] v = boost(le.vx(), le.vy(), le.vz(), look[0], look[1], look[2]);
            le.setDeltaMovement(v[0], v[1], v[2]);
        }
        // 손 자리 보정은 없다 — 바닐라 Entity.getHandHoldingItemAngle 은 플레이어가 아니면 0
        setPos(le.x(), le.y(), le.z());
        setDeltaMovement(le.vx(), le.vy(), le.vz());
    }

    /** Entity.getHandHoldingItemAngle(로켓): 주 손(로켓이 다른 손에만 있으면 그 손) 쪽 yaw ±80° 시선의 절반(플레이어만 — 다른 생물은 0). */
    private static double[] handAngle(Player p) {
        var inv = p.inventory();
        boolean main = "minecraft:firework_rocket".equals(ItemTools.itemName(inv.get(36 + inv.selected())));
        boolean off = "minecraft:firework_rocket".equals(ItemTools.itemName(inv.get(45)));
        boolean right = p.mainArm() == 1;
        if (off && !main) right = !right;
        double[] v = org.domi.furnace.server.block.Clip.viewVector(0.0F, p.yaw() + (right ? 80 : -80));
        return new double[] {v[0] * 0.5, v[1] * 0.5, v[2] * 0.5};
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_ID_FIREWORKS_ITEM, SetEntityData.SERIALIZER_ITEM, ItemStack.EMPTY);
        entityData.define(DATA_ATTACHED_TO_TARGET, SetEntityData.SERIALIZER_OPTIONAL_INT, null);
        entityData.define(DATA_SHOT_AT_ANGLE, SetEntityData.SERIALIZER_BOOLEAN, false);
    }

    private static ItemStack defaultItem() { return new ItemStack(ItemContext.id("minecraft:item", "minecraft:firework_rocket"), 1); }

    /** 데이터에 든 그대로(태그 없는 로켓이면 빈 스택). */
    private ItemStack itemRaw() { return (ItemStack) entityData.get(DATA_ID_FIREWORKS_ITEM); }

    public ItemStack getItem() { return itemRaw().isEmpty() ? defaultItem() : itemRaw(); }

    public void setShotAtAngle(boolean b) { entityData.set(DATA_SHOT_AT_ANGLE, b); }

    public boolean isShotAtAngle() { return (Boolean) entityData.get(DATA_SHOT_AT_ANGLE); }

    @Override public boolean isAttackable() { return false; }

    private NbtList explosions() {
        NbtCompound f = itemRaw().tag().element("Fireworks");
        return f == null ? new NbtList(org.domi.furnace.server.net.io.nbt.NbtIo.TAG_COMPOUND) : f.getList("Explosions", org.domi.furnace.server.net.io.nbt.NbtIo.TAG_COMPOUND);
    }

    @Override
    public void tick() {
        super.tick();
        if (entityData.get(DATA_ATTACHED_TO_TARGET) != null) {
            // 붙은 플레이어의 상태는 같은 region 스레드일 때만 바꾼다. 다른 region 이면 위치(volatile)만 따라가
            // 다음 틱 handOffEntities 가 로켓을 플레이어 region 으로 넘긴다(그 사이 가속은 빠진다).
            Player p = attached instanceof Player x ? x : null;
            if (attached instanceof LivingEntity le) followLiving(le);
            else if (p != null && p.currentLevel != level) {
                setPos(p.x(), p.y(), p.z());
                double[] m = p.serverMovement();
                setDeltaMovement(m[0], m[1], m[2]);
            } else if (p != null) {
                double[] hand;
                if (p.isFallFlying()) {
                    double[] look = org.domi.furnace.server.block.Clip.viewVector(p.pitch(), p.yaw());
                    double[] v = boost(p.flyVx, p.flyVy, p.flyVz, look[0], look[1], look[2]);
                    p.flyVx = v[0];
                    p.flyVy = v[1];
                    p.flyVz = v[2];
                    hand = handAngle(p);
                } else {
                    hand = new double[3];
                }
                setPos(p.x() + hand[0], p.y() + hand[1], p.z() + hand[2]);
                double[] m = p.serverMovement();
                setDeltaMovement(m[0], m[1], m[2]);
            }
        } else {
            if (!isShotAtAngle()) {
                double d = horizontalCollision ? 1.0 : 1.15;
                setDeltaMovement(vx() * d, vy(), vz() * d);
                setDeltaMovement(vx(), vy() + 0.04, vz());
            }
            double dx = vx(), dy = vy(), dz = vz();
            move(MOVER_SELF, dx, dy, dz);
            setDeltaMovement(dx, dy, dz);
        }
        if (!noPhysics) {
            Hit hit = findHit(x(), y(), z(), x() + vx(), y() + vy(), z() + vz());
            if (hit != null) preOnHit(hit);
            hasImpulse = true;   // 맞지 않아도 틱마다(위치·속도를 매 틱 보낸다)
        }
        double h = Math.sqrt(vx() * vx() + vz() * vz());
        setYRot(lerpRotation(yRotO, (float) (org.domi.furnace.server.entity.ai.control.Mth.atan2(vx(), vz()) * (double) (180.0F / (float) Math.PI))));
        setXRot(lerpRotation(xRotO, (float) (org.domi.furnace.server.entity.ai.control.Mth.atan2(vy(), h) * (double) (180.0F / (float) Math.PI))));
        if (life == 0 && !isSilent()) level.playSound(null, x(), y(), z(), "minecraft:entity.firework_rocket.launch", "ambient", 3.0F, 1.0F);
        life++;
        if (life > lifetime && level.gameEvents().fireworkExplode(this)) explode();   // Bukkit FireworkExplodeEvent
    }

    /** Paper FireworkRocketEntity.inactiveTick: 비활성 구간에도 수명이 다하면 터진다. */
    @Override
    public void inactiveTick() {
        life++;
        if (life > lifetime && level.gameEvents().fireworkExplode(this)) explode();
        super.inactiveTick();
    }

    private void explode() {
        broadcastEntityEvent((byte) 17);
        gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.EXPLODE, getOwner());   // cnk:135
        dealExplosionDamage();
        discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.EXPLODE);
    }

    @Override
    protected void onHitEntity(Hit hit) {
        super.onHitEntity(hit);
        if (level.gameEvents().fireworkExplode(this)) explode();
    }

    @Override
    protected void onHitBlock(Hit hit) {
        int state = level.getBlockState(hit.blockPos());
        org.domi.furnace.server.block.B.behavior(state).entityInside(state, level, hit.blockPos(), this);
        if (explosions().size() > 0 && level.gameEvents().fireworkExplode(this)) explode();
        super.onHitBlock(hit);
    }

    private void dealExplosionDamage() {
        int n = explosions().size();
        float amount = n == 0 ? 0.0F : 5.0F + n * 2;
        if (amount <= 0.0F) return;
        Object attachedNow = attached;
        Damage src = new Damage("fireworks", false, true, false);
        if (attachedNow instanceof Player p) {   // 붙은 대상은 거리·시야 없이 전부 — 플레이어 소유 스레드에서
            Rider owner = getOwner() instanceof Rider r ? r : null;
            var ps = org.domi.furnace.server.entity.damage.DamageSource.by(
                    org.domi.furnace.server.entity.damage.DamageType.byKey("fireworks"), this, owner);
            float a = amount;
            p.runOnOwner(() -> p.vitals().hurt(ps, a));
        } else if (attachedNow instanceof LivingEntity le) {
            var owner = getOwner();
            if (le.level() == level) le.hurtByVia(src, amount, owner, this);
            else {   // 다른 region 의 생물은 그 주인 스레드에서(엔티티 작업 대기열 — 다음 틱)
                float a = amount;
                le.apiTasks().schedule(() -> le.hurtByVia(src, a, owner, this), null, 1L, -1L);
            }
        }
        AABB box = boundingBox().inflate(5.0);
        for (Entity e : level.getEntitiesOfType(LivingEntity.class, box, null)) {
            if ((Object) e == attachedNow || !blastReaches(e)) continue;   // 바닐라: living != attachedToEntity (붙은 대상은 위에서 따로 맞았다)
            ((LivingEntity) e).hurtByVia(src, blastDamage(amount, e), getOwner(), this);
        }
        level.forEachPlayerIn(box, p -> {   // getEntitiesOfClass(LivingEntity)는 관전자가 아닌 플레이어도 담는다
            if (p == attachedNow || p.isSpectator() || !blastReaches(p)) return;
            var ps = org.domi.furnace.server.entity.damage.DamageSource.by(
                    org.domi.furnace.server.entity.damage.DamageType.byKey("fireworks"), this, getOwner() instanceof Rider r ? r : null);
            float a = blastDamage(amount, p);
            p.runOnOwner(() -> p.vitals().hurt(ps, a));
        });
    }

    /** 5 칸 안이고 발이나 허리가 가려지지 않았는가. */
    private boolean blastReaches(Rider e) {
        double dx = x() - e.x(), dy = y() - e.y(), dz = z() - e.z();
        return dx * dx + dy * dy + dz * dz <= 25.0 && (canSee(e.x(), e.y(), e.z()) || canSee(e.x(), e.y() + 0.5 * e.bbHeight(), e.z()));
    }

    private float blastDamage(float amount, Rider e) {
        float dx = (float) (x() - e.x()), dy = (float) (y() - e.y()), dz = (float) (z() - e.z());
        float dist = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);   // Entity.distanceTo 는 float 로 센다
        return amount * (float) Math.sqrt((5.0 - dist) / 5.0);
    }

    private boolean canSee(double tx, double ty, double tz) { return org.domi.furnace.server.block.Clip.clipCollider(level, org.domi.furnace.server.block.CollisionContext.of(this), x(), y(), z(), tx, ty, tz).miss(); }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Life", life);
        tag.putInt("LifeTime", lifetime);
        if (!itemRaw().isEmpty()) tag.putCompound("FireworksItem", ItemStackNbt.write(itemRaw()));
        tag.putBoolean("ShotAtAngle", isShotAtAngle());
        if (spawningEntity != null) tag.putIntArray("SpawningEntity", uuidToInts(spawningEntity));
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        life = tag.getIntOr0("Life");
        lifetime = tag.getIntOr0("LifeTime");
        if (tag.tags().get("FireworksItem") instanceof NbtCompound c) {
            ItemStack s = ItemStackNbt.read(c);
            if (!s.isEmpty()) entityData.set(DATA_ID_FIREWORKS_ITEM, s);
        }
        if (tag.contains("ShotAtAngle")) setShotAtAngle(tag.getBoolean("ShotAtAngle"));
        if (tag.tags().get("SpawningEntity") instanceof int[] u && u.length == 4) {
            spawningEntity = new java.util.UUID((long) u[0] << 32 | u[1] & 0xFFFFFFFFL, (long) u[2] << 32 | u[3] & 0xFFFFFFFFL);
        }
    }

}
