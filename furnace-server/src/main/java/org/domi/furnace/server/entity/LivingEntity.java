// 바닐라 LivingEntity(서버 쪽 핵심): 체력·무적 시간·피해(hurt/actuallyHurt)·밀려남·죽음(20틱 뒤 제거)·낙하 피해·기본 중력 이동. 속성(attribute)은 아직 없어 최대 체력은 종류가 정한다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.config.PaperSettings;
import org.domi.furnace.api.event.entity.EntityPotionEffectEvent;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.attribute.AttributeMap;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.entity.ai.control.Mth;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.entity.damage.DamageType;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.DamageEvent;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.LivingEntity")
public abstract class LivingEntity extends Entity implements Targetable, org.domi.furnace.server.world.waypoint.WaypointBearer {

    static final org.slf4j.Logger DEATH_LOG = org.slf4j.LoggerFactory.getLogger(LivingEntity.class);

    /** 바닐라 기본 getMovementEmission = ALL(Entity 쪽 기본을 NONE 으로 둔 것을 되돌린다). */
    @Override
    protected MovementEmission getMovementEmission() { return MovementEmission.ALL; }

    @Override
    public org.domi.furnace.server.scores.PlayerTeam team() { return getTeam(); }


    /** 엔티티 데이터 번호(LivingEntity): 8 생활 플래그, 9 체력, 10 효과 색, 11 효과 앰비언트, 12 화살 수, 13 침 수, 14 자는 위치. */
    public static final int DATA_LIVING_FLAGS = EntityDataIds.LivingEntity_DATA_LIVING_ENTITY_FLAGS, DATA_HEALTH = EntityDataIds.LivingEntity_DATA_HEALTH_ID, DATA_EFFECT_PARTICLES = EntityDataIds.LivingEntity_DATA_EFFECT_PARTICLES, DATA_EFFECT_AMBIENT = EntityDataIds.LivingEntity_DATA_EFFECT_AMBIENCE_ID, DATA_ARROW_COUNT = EntityDataIds.LivingEntity_DATA_ARROW_COUNT_ID,
            DATA_STINGER_COUNT = EntityDataIds.LivingEntity_DATA_STINGER_COUNT_ID, DATA_SLEEPING_POS = EntityDataIds.LivingEntity_SLEEPING_POS_ID;

    public int invulnerableTime, hurtTime, hurtDuration, deathTime;

    /** Paper LivingEntity.invulnerableDuration(기본 20): 맞은 뒤 무적 틱 — 절반이 넘는 동안은 더 큰 피해만 차이로 들어간다. */
    public int invulnerableDuration = 20;

    /** Paper LivingEntity.shieldBlockingDelay(기본 world misc.shield-blocking-delay = 5): 방패를 든 뒤 막기 시작까지 틱. */
    public int shieldBlockingDelay = -1;

    /** 플러그인이 정하지 않았으면 그 월드의 misc.shield-blocking-delay. */
    public int shieldDelay() {
        return shieldBlockingDelay >= 0 ? shieldBlockingDelay : level.game().i(org.domi.furnace.server.config.game.GameKeys.SHIELD_BLOCKING_DELAY);
    }

    /** Paper LivingEntity.bukkitPickUpLoot: 몹이 아닌 생물의 줍기 허용(플러그인 값만 — 몹은 Mob.canPickUpLoot). */
    public boolean bukkitPickUpLoot;

    /** 떨어진 아이템을 줍는가. 몹만 켤 수 있다. */
    public boolean canPickUpLoot() { return false; }

    /** 발사기가 이 칸(비어 있고 쓸 수 있는)에 장비를 입힐 수 있는가. */
    protected boolean canDispenserEquipIntoSlot(EquipmentSlot slot) { return true; }

    /** 지금 중력: 떨어지는 중에 느린 낙하 효과가 있으면 0.01 까지만. */
    protected double getEffectiveGravity() {
        double g = isNoGravity() ? 0.0 : attributeValue(Attribute.GRAVITY);
        return vy() <= 0.0 && hasEffect(org.domi.furnace.server.effect.MobEffect.SLOW_FALLING) ? Math.min(g, 0.01) : g;
    }

    /** 플레이어 looker 가 나의 높이 eyeYs 가운데 하나를 바라보고 있고 그 사이가 막히지 않았는가. scaled 면 멀수록 더 정확히 봐야 한다. */
    public boolean isLookingAtMe(Player looker, double tolerance, boolean scaled, boolean visual, java.util.function.Predicate<Player> filter, double... eyeYs) {
        if (!filter.test(looker)) return false;
        double[] v = org.domi.furnace.server.block.Clip.viewVector(looker.pitch(), looker.yaw());
        Vec3 view = new Vec3(v[0], v[1], v[2]).normalize();
        for (double eyeY : eyeYs) {
            Vec3 to = new Vec3(x() - looker.x(), eyeY - looker.eyeY(), z() - looker.z());
            double len = Math.sqrt(to.x() * to.x() + to.y() * to.y() + to.z() * to.z());
            if (view.dot(to.normalize()) > 1.0 - tolerance / (scaled ? len : 1.0) && looker.dimension().equals(level.dimension())
                    && lineOfSight(level, org.domi.furnace.server.block.CollisionContext.of(looker), looker.x(), looker.eyeY(), looker.z(), x(), eyeY, z(), visual)) {
                return true;   // 1.21.4: 첫 눈높이가 가려져도 다음 높이를 마저 본다
            }
        }
        return false;
    }

    /** 시선을 숨기는 것(조각된 호박 등 #gaze_disguise_equipment)을 머리에 쓰지 않은 플레이어인가. */
    public static boolean notWearingDisguise(Player p) {
        return !org.domi.furnace.server.item.ItemTags.is(p.equipment(EquipmentSlot.HEAD), "minecraft:gaze_disguise_equipment");
    }

    /** LivingEntity.hasLineOfSight 의 광선: 128칸 안이고 충돌 모양(visual 이면 보이는 모양)에 막히지 않는다. */
    static boolean lineOfSight(ChunkLevel level, org.domi.furnace.server.block.CollisionContext ctx, double fx, double fy, double fz,
                               double tx, double ty, double tz, boolean visual) {
        double dx = tx - fx, dy = ty - fy, dz = tz - fz;
        if (Math.sqrt(dx * dx + dy * dy + dz * dz) > 128.0) return false;
        return (visual ? org.domi.furnace.server.block.Clip.clipVisual(level, ctx, fx, fy, fz, tx, ty, tz)
                : org.domi.furnace.server.block.Clip.clipCollider(level, ctx, fx, fy, fz, tx, ty, tz)).miss();
    }

    /** 선물 전리품 표를 굴려 하나씩 넘긴다. 나온 것이 있으면 참. */
    public final boolean dropFromGiftLootTable(String table, java.util.function.Consumer<ItemStack> drop) {
        return dropEach(level.giftLoot(table, lootEntity(), x(), y(), z()), drop);
    }

    /** 가위질 전리품 표를 가위와 함께 굴려 하나씩 넘긴다. */
    protected final void dropFromShearingLootTable(String table, ItemStack tool, java.util.function.Consumer<ItemStack> drop) {
        dropEach(level.shearingLoot(table, lootEntity(), x(), y(), z(), tool), drop);
    }

    private static boolean dropEach(java.util.List<ItemStack> items, java.util.function.Consumer<ItemStack> drop) {
        items.forEach(drop);
        return !items.isEmpty();
    }

    /** 마지막 피해량(바닐라 lastHurt). */
    public float lastHurt() { return lastHurt; }

    public void setLastHurt(float v) { lastHurt = v; }

    /** Paper setKiller: 마지막으로 때린 플레이어(null 이면 지운다), 몹 기록도 같게, 100 틱 동안 처치 공로. */
    public void setKillerPlayer(Player p) {
        lastHurtByPlayer = p;
        lastHurtByMob = p;
        lastHurtByPlayerTime = p == null ? 0 : 100;
    }

    /** 마지막으로 때린 플레이어(바닐라 lastHurtByPlayer, 없으면 null). */
    public Player lastHurtByPlayer() { return lastHurtByPlayer; }
    protected float lastHurt;
    protected boolean dead;
    /** 마지막으로 플레이어에게 맞은 뒤 남은 틱(맞으면 100)과 그 플레이어 — 경험치·전리품을 줄지 정한다. */
    protected int lastHurtByPlayerTime;
    protected Player lastHurtByPlayer;
    protected long deathLootTableSeed;
    /** Mob.lootTable(NBT "DeathLootTable"): 있으면 종류 기본 표 대신 쓴다. */
    protected String deathLootTable;
    /** NBT "HurtByTimestamp": 아직 동작에 쓰지 않고 값만 보존한다. */
    protected int hurtByTimestamp;
    /** LivingEntity.absorptionAmount(흡수 효과가 채우고 피해가 먼저 깎는다). */
    protected float absorptionAmount;
    protected String lastDamageType = "generic";
    private long lastDamageStamp = Long.MIN_VALUE / 2;
    private Targetable lastDamageAttacker;
    /** 바닐라 lastDamageSource(원인·직접·위치까지). 40틱 규칙은 읽는 쪽이 lastDamageStamp 로 본다. */
    private org.domi.furnace.server.entity.damage.DamageSource lastDamageSource;

    /** getLastDamageSource().getEntity(): 최근 40틱 안에 입은 피해를 일으킨 쪽(없으면 null). */
    public Targetable getLastDamageAttacker() {
        return level.gameTime() - lastDamageStamp > 40L ? null : lastDamageAttacker;
    }

    /** getKillCredit: 마지막으로 때린 플레이어(없으면 마지막으로 때린 몹). */
    public Targetable getKillCredit() { return lastHurtByPlayer != null ? lastHurtByPlayer : lastHurtByMob; }

    /** getLastDamageSource(): 최근 40틱 안에 입은 피해의 종류(없으면 null). */
    public String getLastDamageType() {
        return level.gameTime() - lastDamageStamp > 40L ? null : lastDamageType;
    }
    protected int noActionTime;

    public int getNoActionTime() { return noActionTime; }

    public void setNoActionTime(int t) { noActionTime = t; }

    /** Spigot LivingEntity.inactiveTick: 활성 범위 밖 틱에도 noActionTime 은 센다. */
    @Override
    public void inactiveTick() {
        super.inactiveTick();
        ++noActionTime;
    }
    protected float yHeadRot, yHeadRotO, yBodyRot, yBodyRotO;
    /** 이동 입력(vanilla xxa 옆·yya 위·zza 앞)과 점프 입력. */
    protected float xxa, yya, zza;
    protected boolean jumping;
    protected int noJumpDelay;
    /** 이동 속도 값(vanilla speed — 땅에서 입력에 곱한다). */
    protected float speed;

    @Override public float yHeadRot() { return yHeadRot; }

    /** 바닐라 `entity instanceof LivingEntity` 자리(돌 압력판·밭 밟기·가루눈 끼임·침대·슬라임 튕김): 모든 생물은 참. */
    @Override public final boolean isLiving() { return true; }

    @Override
    public void setYHeadRot(float v) { if (Float.isFinite(v)) yHeadRot = v; }

    public float yBodyRot() { return yBodyRot; }

    public void setYBodyRot(float v) { if (Float.isFinite(v)) yBodyRot = v; }

    /** 바닐라가 yBodyRot 필드에 바로 쓰는 자리(좀벌레·엔더마이트의 setYBodyRot 재정의를 거치지 않는다). */
    public final void yBodyRotField(float v) { yBodyRot = v; }

    /** 바닐라가 yHeadRot 필드에 바로 쓰는 자리(시선·몸통 조종 — 염소의 setYHeadRot 재정의를 거치지 않는다). */
    public final void yHeadRotField(float v) { yHeadRot = v; }

    /** 저장 읽기: 머리·몸 방향을 읽은 yRot 으로(Entity.load 가 readAdditionalSaveData 전에 부른다). */
    @Override
    protected void syncLoadedRotation() {
        yHeadRot = yBodyRot = yRot();
        yHeadRotO = yBodyRotO = yRot();
    }

    public void setJumping(boolean j) { jumping = j; }

    public void setXxa(float v) { xxa = v; }

    public float getXxa() { return xxa; }

    public float getYya() { return yya; }

    public float getZza() { return zza; }

    public void setYya(float v) { yya = v; }

    public void setZza(float v) { zza = v; }

    public float getSpeed() { return speed; }

    public void setSpeed(float v) { speed = v; }

    public float getStepHeight() { return (float) attributeValue(Attribute.STEP_HEIGHT); }

    /** LivingEntity.maxUpStep: 플레이어가 조종하면 최소 1칸. */
    @Override
    public float maxUpStep() {
        float f = getStepHeight();
        return getControllingPassenger() instanceof Player ? Math.max(f, 1.0F) : f;
    }

    /** 서버가 AI 를 돌리는 쪽인가(isEffectiveAi — 서버에서는 항상). */

    protected LivingEntity(EntityType type, ChunkLevel level, int id) {
        super(type, level, id);
        setHealth(maxHealth());
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_LIVING_FLAGS, SetEntityData.SERIALIZER_BYTE, (byte) 0);
        entityData.define(DATA_HEALTH, SetEntityData.SERIALIZER_FLOAT, 1.0F);
        entityData.define(DATA_EFFECT_PARTICLES, SetEntityData.SERIALIZER_PARTICLES, java.util.List.of());   // 1.20.5+ List<ParticleOptions>
        entityData.define(DATA_EFFECT_AMBIENT, SetEntityData.SERIALIZER_BOOLEAN, false);
        entityData.define(DATA_ARROW_COUNT, SetEntityData.SERIALIZER_INT, 0);
        entityData.define(DATA_STINGER_COUNT, SetEntityData.SERIALIZER_INT, 0);
        entityData.define(DATA_SLEEPING_POS, SetEntityData.SERIALIZER_OPTIONAL_BLOCK_POS, null);
    }

    private AttributeMap attributes;

    /** 바닐라 Brain.serializeStart 의 빈 모양: {memories:{}}. */
    static NbtCompound emptyBrain() {
        NbtCompound brain = new NbtCompound();
        brain.putCompound("memories", new NbtCompound());
        return brain;
    }

    /** 종류별 속성 공급자(바닐라 AttributeSupplier): 이 엔티티가 가지는 속성과 기본값. 하위 클래스가 덧붙인다(필드를 쓰지 말 것). */
    protected void createAttributes(AttributeMap map) {   // LivingEntity.createLivingAttributes
        map.add(Attribute.MAX_HEALTH, 20.0).add(Attribute.KNOCKBACK_RESISTANCE, 0.0).add(Attribute.MOVEMENT_SPEED, 0.7)
                .add(Attribute.ARMOR, 0.0).add(Attribute.ARMOR_TOUGHNESS, 0.0).add(Attribute.MAX_ABSORPTION, 0.0)
                .add(Attribute.STEP_HEIGHT, 0.6).add(Attribute.SCALE, 1.0).add(Attribute.GRAVITY, 0.08).add(Attribute.SAFE_FALL_DISTANCE, 3.0)
                .add(Attribute.FALL_DAMAGE_MULTIPLIER, 1.0).add(Attribute.JUMP_STRENGTH, 0.42F).add(Attribute.OXYGEN_BONUS, 0.0)
                .add(Attribute.BURNING_TIME, 1.0).add(Attribute.EXPLOSION_KNOCKBACK_RESISTANCE, 0.0)
                .add(Attribute.WATER_MOVEMENT_EFFICIENCY, 0.0).add(Attribute.MOVEMENT_EFFICIENCY, 0.0).add(Attribute.ATTACK_KNOCKBACK, 0.0)
                .add(Attribute.CAMERA_DISTANCE, 4.0).add(Attribute.WAYPOINT_TRANSMIT_RANGE, 0.0);
    }

    public AttributeMap attributes() {
        if (attributes == null) {
            attributes = new AttributeMap();
            createAttributes(attributes);
            attributes.supplierDone();
        }
        return attributes;
    }

    public double attributeValue(Attribute a) { return attributes().value(a); }

    public float maxHealth() { return (float) attributeValue(Attribute.MAX_HEALTH); }

    /** getAbsorptionAmount. */
    public float getAbsorptionAmount() { return absorptionAmount; }

    /** setAbsorptionAmount: NaN 이면 0, 아니면 0 ~ getMaxAbsorption(generic.max_absorption 값) 으로 자른다. */
    public final void setAbsorptionAmount(float amount) {
        absorptionAmount = Float.isNaN(amount) ? 0.0F : Math.clamp(amount, 0.0F, (float) attributeValue(Attribute.MAX_ABSORPTION));
    }

    /** Paper CraftLivingEntity.playHurtAnimation: 보는 플레이어에게 ClientboundHurtAnimationPacket(id, yaw + 90). */
    public void broadcastHurtAnimation(float yaw) {
        if (tracker != null) tracker.broadcast(new org.domi.furnace.server.net.protocol.play.HurtAnimation(id(), yaw + 90.0F));
    }

    /** LivingEntity.getViewYRot: 고개(yHeadRot) 기준. */
    /** LivingEntity.getDefaultGravity: 중력 속성 값. */
    @Override public double getDefaultGravity() { return attributeValue(Attribute.GRAVITY); }

    @Override public float getViewYRot(float partialTick) { return partialTick == 1.0F ? yHeadRot : yHeadRotO + partialTick * (yHeadRot - yHeadRotO); }

    /** getArmorValue: 방어 속성 값을 내림(Mth.floor). */
    public int getArmorValue() { return (int) Math.floor(attributeValue(Attribute.ARMOR)); }

    public float health() { return (Float) entityData.get(DATA_HEALTH); }

    public void setHealth(float h) { entityData.set(DATA_HEALTH, Math.clamp(h, 0.0F, maxHealth())); }

    public boolean isDeadOrDying() { return health() <= 0.0F; }

    @Override
    public boolean isAlive() { return !isRemoved() && health() > 0.0F; }

    /** Paper heal(float): 까닭 CUSTOM. */
    public void heal(float amount) { heal(amount, org.domi.furnace.api.event.entity.EntityRegainHealthEvent.RegainReason.CUSTOM, false); }

    public void heal(float amount, org.domi.furnace.api.event.entity.EntityRegainHealthEvent.RegainReason reason) { heal(amount, reason, false); }

    /** Paper heal(amount, reason, fast): 살아 있으면 레벨에 든 생물만 EntityRegainHealthEvent, 취소 아니면 지금 체력 + 정한 양. */
    public void heal(float amount, org.domi.furnace.api.event.entity.EntityRegainHealthEvent.RegainReason reason, boolean fastRegen) {
        if (health() <= 0.0F) return;
        double a = addedToLevel() ? level.gameEvents().regainHealth(this, amount, reason, fastRegen) : amount;
        if (!Double.isNaN(a)) setHealth(health() + (float) a);
    }

    // ------------------------------------------------------------------ 피해

    /** 직접 때린 엔티티(투사체)가 따로 있을 때: 밀려나는 방향과 damage_event 의 직접 원인이 그 엔티티다. */
    private Entity pendingDirect;

    /** 지금 처리 중인 피해의 직접 원인 엔티티(투사체 등, 없으면 null). */
    protected Entity directCause() { return pendingDirect; }

    /** 지금 처리 중인 피해의 명시 위치(바닐라 DamageSource(type, Vec3), 없으면 null). */
    private double[] pendingPos;
    /** damage_event 에 실을 명시 위치와 직접 엔티티 id(-1 없음, -2 원인만 있음 = 직접 없음, -3 hurtBySource 밖). */
    private double[] pendingEventPos;
    private org.domi.furnace.server.entity.damage.DamageSource pendingSource;
    private int pendingDirectId = -3;

    /** 원인·직접 엔티티·위치를 가진 피해(/damage). 원인이 살아 있는 것이 아니면 때린 쪽 없이 직접 엔티티만 본다. */
    public boolean hurtBySource(org.domi.furnace.server.entity.damage.DamageSource src, float amount) {
        if (hurtHooked()) return overrides.hurt(Damage.of(src.type()), amount, src.attacker(), src.directEntity(), src);   // 플러그인 재정의(T-237)
        // getSourcePosition: 명시 위치, 없으면 직접 엔티티(플레이어도) 위치. damage_event 에는 명시 위치만 싣는다.
        pendingPos = src.position() != null ? src.position() : src.direct() instanceof Player ? src.sourcePosition() : null;
        pendingEventPos = src.position();
        pendingSource = src;
        pendingDirectId = src.direct() != null ? src.direct().id() : src.causing() != null ? -2 : -3;
        try {
            return hurtByVia(Damage.of(src.type()), amount, src.attacker(), src.directEntity());
        } finally {
            pendingPos = null;
            pendingEventPos = null;
            pendingSource = null;
            pendingDirectId = -3;
        }
    }

    @Override
    protected boolean hurtByViaBody(Damage source, float amount, Targetable attacker, Entity direct) {
        pendingDirect = direct;
        try {
            return hurtBy(source, amount, attacker);
        } finally {
            pendingDirect = null;
        }
    }

    /** 하위 클래스의 hurt 앞 거르기: 원인이 창조 모드 플레이어면(투사체 포함) 무적을 뚫는 표시를 붙여 본다. */
    protected boolean isInvulnerableTo(Damage source, Targetable attacker) {
        if (attacker instanceof Player cp && cp.vitals().instabuild()) source = source.withCreativeSource(true);
        return isInvulnerableTo(source);
    }

    /** 때린 쪽이 있을 때(밀려나는 방향·damage_event 의 원인·마지막으로 맞은 기록). */
    @Override
    protected boolean hurtByBody(Damage source, float amount, Targetable attacker) {
        if (attacker instanceof Player cp && cp.vitals().instabuild()) source = source.withCreativeSource(true);   // brk.h: 원인 엔티티(화살이면 주인)
        hurtAttacker = attacker;
        try {
            return hurtByInner(source, amount, attacker);
        } finally {
            hurtAttacker = null;
        }
    }

    /** 피해를 처리하는 동안의 원인 엔티티(전투 기록에 이름을 남긴다). */
    private Targetable hurtAttacker;

    /** 처리 중인 피해의 원인 엔티티(바닐라 source.getEntity(), 화살이면 쏜 쪽). 피해 처리 밖이면 null. */
    protected final Targetable hurtAttacker() { return hurtAttacker; }
    private org.domi.furnace.server.entity.damage.CombatTracker combatTracker;

    /** LivingEntity.getCombatTracker: 최근 피해 기록(사망 메시지용 — 지금은 길들인 펫 주인에게 보내는 데만 쓴다). */
    public org.domi.furnace.server.entity.damage.CombatTracker getCombatTracker() {
        if (combatTracker == null) combatTracker = new org.domi.furnace.server.entity.damage.CombatTracker();
        return combatTracker;
    }

    /**
     * Paper 1.21.3 LivingEntity.hurtServer: 방패 여부·무적 창 검사는 이벤트 앞 받은 값으로 하고, 단계 값(Paper DamageModifier)을 Paper 식으로 정해 피해 이벤트에 붙인다.
     * 무적 창 안이면 앞 피해를 방어 앞에서 뺀다(INVULNERABILITY_REDUCTION). lastHurt 는 BASE+BLOCKING+FREEZING+HARD_HAT 이다.
     */
    private boolean hurtByInner(Damage source, float amount, Targetable attacker) {
        if (isInvulnerableTo(source) || level == null) return false;
        if (isDeadOrDying()) return false;
        // btn.a(brk,F) 오프셋 31~52: #is_fire 피해는 화염 저항 효과가 있으면 받지 않는다(표시·소리 없음)
        if (DamageType.keyHasTag(source.type(), "is_fire") && hasEffect(org.domi.furnace.server.effect.MobEffect.FIRE_RESISTANCE)) return false;
        if (isSleeping()) stopSleeping();
        noActionTime = 0;
        if (amount < 0.0F) amount = 0.0F;
        Entity srcEntity = pendingDirect != null ? pendingDirect : attacker instanceof Entity ae ? ae : null;
        Shields.Source shieldSrc = pendingPos != null ? new Shields.Source(source.type(), true, pendingPos[0], pendingPos[2], attacker, false, false, null)
                : shieldSource(source.type(), srcEntity, attacker);
        float blockedPart = Shields.blockedAmount(getItemBlockingWith(), yHeadRot, x(), z(), shieldSrc, amount);
        boolean blocked = blockedPart > 0.0F;
        boolean landed = !blocked || amount - blockedPart > 0.0F;   // 일부만 막으면(blocks_attacks) 맞은 것이기도 하다
        float received = amount;
        if (!Float.isFinite(amount)) amount = Float.MAX_VALUE;
        // 오프셋 229~: 무적 시간 창 우회는 #bypasses_cooldown 태그(1.21.1 데이터에는 항목이 없다 — 월드 밖·/kill 도 창을 거친다)
        boolean window = invulnerableTime > invulnerableDuration / 2.0F && !DamageType.keyHasTag(source.type(), "bypasses_cooldown");
        if (window && amount <= lastHurt) return false;   // Paper: 이벤트 앞, 받은 값으로
        LivingDamagePreview preview = new LivingDamagePreview(source, shieldSrc, window ? lastHurt : 0.0F);
        double[] m = preview.initial(amount);
        var events = level.gameEvents();
        Rider causing = attacker instanceof Rider r ? r : null;
        // 직접 엔티티는 바닐라 DamageSource.getDirectEntity: 따로 준 것, 없으면 원인 엔티티(근접), 원인만 있는 /damage 면 없음
        Rider eventDirect = pendingDirect != null ? pendingDirect : pendingDirectId == -2 ? null : causing;
        if (!events.entityDamage(this, source.type(), causing, eventDirect, preview, m)) {   // 플러그인 EntityDamageEvent(취소)
            lastDamageCancelled = true;
            return false;
        }
        float before = org.domi.furnace.server.entity.damage.ServerDamagePreview.beforeArmor(m);
        if (before > 0.0F && events.wantsDamageCalc()) {   // Furnace EntityDamageCalculateEvent: 기본값은 지금 단계 값
            var calc = events.entityDamageCalc(this, source.type(), causing, pendingDirect != null ? pendingDirect : causing, before, absorptionAmount, preview.rules(m));
            org.domi.furnace.server.entity.damage.ServerDamagePreview.applyCalc(calc, m, before);
        }
        float computed = org.domi.furnace.server.entity.damage.ServerDamagePreview.preArmorAmount(m);
        float fin = (float) org.domi.furnace.server.entity.damage.ServerDamagePreview.finalDamage(m);
        pendingModifiers = m;
        boolean hurt;
        try {
            hurt = actuallyHurt(source, fin);
        } finally {
            pendingModifiers = null;
        }
        if (!hurt) return false;
        lastHurt = computed;
        if (!window) {
            invulnerableTime = invulnerableDuration;   // Paper: 플러그인이 바꿀 수 있는 무적 시간(기본 20)
            hurtDuration = 10;
            hurtTime = hurtDuration;
        }
        return afterHurt(source, attacker, !window, blocked, landed, received, computed);
    }

    /** 처리 중인 피해의 직접 원인(source.getDirectEntity)이 살아 있는 것이나 투사체인가. 직접 원인을 따로 받지 않았으면 때린 쪽 자신이다. */
    protected final boolean hurtDirectlyByLivingOrProjectile(Targetable attacker) {
        if (pendingDirect == null) return attacker != null && pendingDirectId != -2;
        return pendingDirect instanceof LivingEntity || pendingDirect instanceof Projectile;
    }

    /** resolvePlayerResponsibleForDamage: 때린 플레이어(길들인 늑대면 주인)에게 100틱 동안 처치 자격을 준다. 플레이어 몫이 아니면 null. */
    private Player blamePlayer(Targetable attacker) {
        if (attacker instanceof Player pl) lastHurtByPlayer = pl;
        else if (attacker instanceof Wolf wolf && wolf.isTame()) lastHurtByPlayer = wolf.getOwner();
        else return null;
        lastHurtByPlayerTime = 100;
        return lastHurtByPlayer;
    }

    /** resolveMobResponsibleForDamage + resolvePlayerResponsibleForDamage: 다치지 않으면서 때린 쪽만 기록한다. */
    protected final Player blameForDamage(Targetable attacker) {
        if (attacker != null) setLastHurtByMob(attacker);
        return blamePlayer(attacker);
    }

    /** 바닐라 Entity.canBeNameTagged: 이름표를 붙일 수 있는가. */
    public boolean canBeNameTagged() { return true; }

    /** #is_freezing 피해이고 이 몹이 #freeze_hurts_extra_types(피해 5배)인가. */
    private boolean freezeExtra(Damage source) {
        return DamageType.keyHasTag(source.type(), "is_freezing") && typeInTag("minecraft:freeze_hurts_extra_types");
    }

    /**
     * 피해를 체력에 반영한 뒤의 꼬리(Paper hurt 끝): damage_event·넉백·마지막 공격자·사망·소리·효과·발전 과제. 맞았으면(전부 막지 않았으면) true.
     * 발전 과제 player_hurt_entity 의 dealt 는 받은 값, taken 은 lastHurt 값(BASE+BLOCKING+FREEZING+HARD_HAT)이다.
     */
    private boolean afterHurt(Damage source, Targetable attacker, boolean fresh, boolean blocked, boolean landed, float dealt, float amount) {
        if (fresh) {
            DamageType t = DamageType.byKey(source.type());
            int cause = attacker == null ? -1 : attacker.id();
            int directId = pendingDirectId >= 0 ? pendingDirectId : pendingDirectId == -2 ? -1 : pendingDirect != null ? pendingDirect.id() : cause;
            ItemStack using = isUsingItem() ? getItemBySlot(getUsedItemHand() == 0 ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND) : null;
            boolean sounded = blocked && Shields.onBlocked(using, level, x(), y(), z(), soundSource());   // 막은 소리를 냈으면 damage_event 없음
            if (!sounded && tracker != null) tracker.broadcast(new DamageEvent(id(), t.registryId(), cause, directId, pendingEventPos));
            if (!t.noImpact() && landed) markHurt();
        }
        if (attacker != null) {   // 맞은 뒤 기록: 마지막으로 때린 몹, 플레이어면 100틱 동안 경험치·전리품 자격
            setLastHurtByMob(attacker);
            blamePlayer(attacker);
        }
        if (fresh && !DamageType.byKey(source.type()).noKnockback()) {
            // 직접 원인이 투사체면 -calculateHorizontalHurtKnockbackDirection, 아니면 getSourcePosition − 자기 위치, 원인 없음은 (0, 0)
            double dx = 0.0, dz = 0.0;
            if (pendingDirect instanceof Projectile pr) {
                double[] d = pr.hurtKnockbackDirection(this);
                dx = -d[0];
                dz = -d[1];
            } else if (pendingPos != null || pendingDirect != null || attacker != null) {
                dx = hideFar((pendingPos != null ? pendingPos[0] : pendingDirect != null ? pendingDirect.x() : attacker.x()) - x());
                dz = hideFar((pendingPos != null ? pendingPos[2] : pendingDirect != null ? pendingDirect.z() : attacker.z()) - z());
            }
            Rider by = knockbackAttacker(attacker, pendingDirect);
            knockback(0.4F, dx, dz, by, by == null ? "DAMAGE" : "ENTITY_ATTACK");
        }
        // die 가 죽인 피해(damageSource)로 읽는다. Paper 는 막은 피해를 마지막 피해(getLastDamageSource)로 남기지 않으므로 막았으면 끝에서 되돌린다.
        Targetable prevDamageAttacker = lastDamageAttacker;
        String prevDamageType = lastDamageType;
        long prevDamageStamp = lastDamageStamp;
        var prevDamageSource = lastDamageSource;
        lastDamageType = source.type();
        lastDamageAttacker = attacker;
        lastDamageStamp = level.gameTime();
        lastDamageSource = pendingSource != null ? pendingSource : new org.domi.furnace.server.entity.damage.DamageSource(DamageType.byKey(source.type()),
                attacker instanceof Rider ar ? ar : null, pendingDirect != null ? pendingDirect : attacker instanceof Rider dr ? dr : null, null);
        if (isDeadOrDying()) {
            if (!checkTotemDeathProtection(source)) {
                if (fresh) {
                    // 몹 사망 이벤트를 들으면 Paper 처럼 소리는 취소 여부를 본 뒤 낸다(음 높이 난수는 바닐라 자리에서 뽑는다)
                    String ds = getDeathSound();
                    if (ds != null && level.gameEvents().wantsEntityDeath()) pendingDeathSound = new Object[] {ds, getSoundVolume(), getVoicePitch()};
                    else makeSound(ds);
                }
                die(source);
                pendingDeathSound = null;
            }
        } else if (fresh) {
            playHurtSound(source);
        }
        if (!landed) {
            lastDamageAttacker = prevDamageAttacker;
            lastDamageType = prevDamageType;
            lastDamageStamp = prevDamageStamp;
            lastDamageSource = prevDamageSource;
        } else {   // hurt 끝: 맞았으면 효과마다 onMobHurt(벌레 들끓음)
            if (!activeEffects.isEmpty()) {
                var t = org.domi.furnace.server.effect.MobEffectTriggers.Target.of(this);
                for (var e : java.util.List.copyOf(activeEffects.values())) org.domi.furnace.server.effect.MobEffectTriggers.onMobHurt(t, e.effect(), e.amplifier());
            }
        }
        if (attacker instanceof Player ap && ap.advancements() != null && ap.advancements().hasListeners("minecraft:player_hurt_entity")) {
            // Paper: 끝에서 source.getEntity() 가 플레이어면 player_hurt_entity(amount, amount, blocked) — 듣는 조건이 있을 때만 값을 뜬다
            var victim = KillCredit.lootOf(this);
            Rider causing = attacker instanceof Rider r ? r : null;
            Rider direct = pendingDirect != null ? pendingDirect : pendingDirectId == -2 ? null : causing;
            var dmg = KillCredit.source(source.type(), causing, direct);
            final float taken = amount;
            final boolean wasBlocked = blocked;
            ap.triggerAdvancement(a -> a.triggerHurtEntity(victim, dmg, dealt, taken, wasBlocked));
        }
        return landed;
    }

    /** 피해 원인 위치(직접 원인 엔티티, 없으면 때린 쪽). 둘 다 없으면 막지 못한다. */
    private static Shields.Source shieldSource(String type, Entity direct, Targetable attacker) {
        if (direct == null && attacker == null) return Shields.Source.none(type);
        double sx = direct != null ? direct.x() : attacker.x(), sz = direct != null ? direct.z() : attacker.z();
        boolean piercing = direct instanceof AbstractArrow a && a.getPierceLevel() > 0;
        return new Shields.Source(type, true, sx, sz, attacker, false, piercing, null);
    }

    /** LivingEntity.isBlocking: 쓰는 아이템에 blocks_attacks 가 있고 사용 시간이 block_delay 를 넘었다. */
    public boolean isBlocking() { return getItemBlockingWith() != null; }

    /** 지금 막고 있는 아이템(막는 중이 아니면 null). */
    public ItemStack getItemBlockingWith() {
        if (!isUsingItem()) return null;
        ItemStack s = getItemBySlot(getUsedItemHand() == 0 ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
        var b = org.domi.furnace.server.item.BlocksAttacks.of(s);
        return b != null && MobItemUse.duration(s) - useItemRemaining >= Shields.delayTicks(b, shieldDelay()) ? s : null;
    }

    /** LivingEntity.onBelowWorld(btn.aE): 월드 아래 64 칸을 벗어나면 discard 가 아니라 out_of_world 4 피해(죽음 처리·무적 시간 창을 거친다). */
    @Override
    protected void onBelowWorld() { hurt(Damage.OUT_OF_WORLD, level.toggles().voidAmount()); }

    /** LivingEntity.hurtHelmet: 몹은 아무것도 안 한다(플레이어만 투구가 닳는다). */
    protected void hurtHelmet(Damage source, float amount) { }

    /** LivingEntity.hurtArmor: 말·늑대만 몸통 갑옷이 닳는다. */
    protected void hurtArmor(Damage source, float amount) { }

    /** doHurtEquipment: 이 생물이 입은 slots 의 장비를 닳게 한다. */
    protected final void doHurtEquipment(Damage source, float amount, EquipmentSlot... slots) {
        EnchantEffects.doHurtEquipment(level, this, source.type(), hurtAttacker, amount, slots);
    }

    // ------------------------------------------------------------------ 아이템 사용(활 당기기 등)

    public int useItemRemaining;
    /** Paper 의 먹기 시간 기록(쓰기 시작한 때와 그때의 전체 틱, 안 쓰면 -1·0). 서버는 기록만 한다 — 지연 보상으로 일찍 끝내지 않는다. */
    private long eatStartTime = -1L;
    private int totalEatTimeTicks;
    private int usingHandIndex;

    public boolean isUsingItem() { return ((Byte) entityData.get(DATA_LIVING_FLAGS) & 1) != 0; }

    /** DATA_LIVING_ENTITY_FLAGS 지금 값(사용 중 1·다른 손 2·회전 공격 4). */
    public byte livingFlags() { return (Byte) entityData.get(DATA_LIVING_FLAGS); }

    /** LivingEntity.animateHurt: hurtDuration = 10, hurtTime = hurtDuration. */
    public void animateHurt() {
        hurtDuration = 10;
        hurtTime = hurtDuration;
    }

    public int getUsedItemHand() { return ((Byte) entityData.get(DATA_LIVING_FLAGS) & 2) != 0 ? 1 : 0; }

    private void setLivingEntityFlag(int flag, boolean on) {
        byte b = (Byte) entityData.get(DATA_LIVING_FLAGS);
        entityData.set(DATA_LIVING_FLAGS, (byte) (on ? b | flag : b & ~flag));
    }

    /** LivingEntity.startUsingItem(hand) = Paper startUsingItem(hand, false). */
    public void startUsingItem(int hand) { startUsingItem(hand, false); }

    /** 쓰는 아이템(바닐라 useItem): 틱마다 손의 같은 아이템으로 갱신한다. */
    private ItemStack useItem = ItemStack.EMPTY;

    /** 호환 모듈 전용(Paper 필드 useItem): 지금 쓰는 아이템 객체. 틱이 손의 같은 아이템으로 다시 맞춘다. */
    public ItemStack useItemRaw() { return useItem; }

    /** 필드 대입만(바닐라 필드 쓰기와 같다 — 쓰는 중 깃발·남은 틱은 건드리지 않는다). */
    public void setUseItemRaw(ItemStack s) { useItem = s == null ? ItemStack.EMPTY : s; }

    private ItemStack handItem(int hand) { return getItemBySlot(hand == 0 ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND); }

    /**
     * Paper LivingEntity.startUsingItem(hand, forceUpdate): 손이 비었거나 이미 쓰는 중이면 force 일 때만. 쓰는 아이템과 남은 틱(그 아이템의 사용 시간)을 두고
     * 깃발 사용·손, item_interact_start.
     */
    public void startUsingItem(int hand, boolean force) {
        ItemStack s = handItem(hand);
        if ((s.isEmpty() || isUsingItem()) && !force) return;
        useItem = s;
        useItemRemaining = totalEatTimeTicks = getUseDuration(s);
        eatStartTime = System.nanoTime();
        usingHandIndex = hand;
        setLivingEntityFlag(1, true);
        setLivingEntityFlag(2, hand == 1);
        gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.ITEM_INTERACT_START);
    }

    /** LivingEntity.stopUsingItem: 사용 깃발을 끄고(쓰던 중이었으면 item_interact_finish) 쓰는 아이템·남은 틱을 비운다. */
    public void stopUsingItem() {
        boolean was = isUsingItem();
        setLivingEntityFlag(1, false);
        if (was) gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.ITEM_INTERACT_FINISH);
        useItem = ItemStack.EMPTY;
        useItemRemaining = totalEatTimeTicks = 0;
        eatStartTime = -1L;
    }

    /** 쓰는 중인 손(-1 없음). */
    public int usedHandOrNone() { return isUsingItem() ? getUsedItemHand() : -1; }

    /** 쓰는 아이템의 사용 시간(쓰는 중이 아니면 0). */
    public int useItemDuration() { return isUsingItem() ? getUseDuration(useItem) : 0; }

    /** 바닐라 completeUsingItem(플러그인 호출 통로). */
    public void completeUsingActiveItem() { completeUsingItem(); }

    public boolean isAutoSpinAttackFlag() { return (livingFlags() & 4) != 0; }

    public void setAutoSpinAttackFlag(boolean on) { setLivingEntityFlag(4, on); }

    /** LivingEntity.getTicksUsingItem: 쓰는 아이템의 사용 시간 − 남은 틱(쇠뇌처럼 놓을 때 쓰는 것은 0 아래로 내려가 계속 는다). */
    public int getTicksUsingItem() { return isUsingItem() ? getUseDuration(useItem) - useItemRemaining : 0; }

    /** ItemStack.getUseDuration(entity) — 아이템마다({@link MobItemUse#duration}). */
    protected int getUseDuration(ItemStack s) { return MobItemUse.duration(s); }

    /**
     * LivingEntity.completeUsingItem(플레이어가 아닌 생물): 쓰는 아이템이 손의 것이 아니면 releaseUsingItem. 아니면 finishUsingItem →
     * 돌려준 스택이 다르면 손에 둔다 → 사용 끝.
     * 차이: Paper 는 여기서 startUsingItem(hand, true) 를 한 번 더 불러 item_interact_start 를 다시 낸다 — 바닐라와 플레이어 경로(Consuming)처럼 부르지 않는다.
     */
    protected void completeUsingItem() {
        int hand = getUsedItemHand();
        if (!useItem.equals(handItem(hand))) {
            releaseUsingItem();
            return;
        }
        if (!useItem.isEmpty() && isUsingItem()) {
            ItemStack r = MobItemUse.finish(this, useItem);
            if (r != useItem) setItemSlot(hand == 0 ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND, r);
            stopUsingItem();
        }
    }

    /** LivingEntity.releaseUsingItem(플레이어가 아닌 생물): 놓을 때 쓰는 아이템(쇠뇌)이면 한 번 더 사용 틱, 그리고 사용 끝. 몹의 releaseUsing 효과는 목표가 맡는다. */
    public void releaseUsingItem() {
        ItemStack held = handItem(getUsedItemHand());
        if (!useItem.isEmpty() && sameItem(held, useItem)) {
            useItem = held;
            if (MobItemUse.useOnRelease(useItem)) updateUsingItem();
        }
        stopUsingItem();
    }

    /** LivingEntity.updatingUsingItem: 손의 아이템이 쓰는 아이템과 같은 종류면 그것으로 갱신해 사용 틱, 아니면 사용 끝. */
    private void updateUsingItem() {
        if (!isUsingItem()) return;
        ItemStack h = handItem(getUsedItemHand());
        if (sameItem(h, useItem)) {
            useItem = h;
            tickUsingItem(h);
        } else {
            stopUsingItem();
        }
    }

    /** ItemStack.isSameItem: 종류만 본다. 빈 스택은 공기(빈 것끼리 같다). */
    private static boolean sameItem(ItemStack a, ItemStack b) {
        if (a.isEmpty() || b.isEmpty()) return a.isEmpty() && b.isEmpty();
        return a.itemId() == b.itemId();
    }

    /**
     * LivingEntity.updateUsingItem(stack): (onUseTick 은 몹 목표가 맡는다) consumable 이면 입자·소리 때를 보고, 남은 틱을 하나 줄여 0 이 되고 놓을 때 쓰는 것이 아니면
     * completeUsingItem. Paper 의 실시간 먹기 보정(nanoTime)은 하지 않는다 — 틱 기준이 바닐라다.
     */
    private void tickUsingItem(ItemStack s) {
        if (this instanceof Mob mob && org.domi.furnace.server.item.ItemTools.itemName(s).equals("minecraft:crossbow")) {   // CrossbowItem.onUseTick: 다 당기면 장전
            Crossbow.releaseUsing(mob, getUsedItemHand() == 0 ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND, MobItemUse.duration(s) - useItemRemaining);
        }
        Consumables.useTick(ItemUser.of(this), s, useItemRemaining);
        if (--useItemRemaining == 0 && !MobItemUse.useOnRelease(s)) {
            useItemRemaining = 0;
            completeUsingItem();
        }
    }

    /** Consumable.OverrideConsumeSound: 먹고 마실 때 따로 내는 소리. null 이면 컴포넌트의 소리. */
    protected String consumeSound(ItemStack stack) { return null; }

    // ------------------------------------------------------------------ 상태 효과(LivingEntity.activeEffects)

    private final java.util.Map<org.domi.furnace.server.effect.MobEffect, org.domi.furnace.server.effect.MobEffectInstance> activeEffects = new java.util.LinkedHashMap<>();

    private final org.domi.furnace.server.effect.MobEffect.Host effectHost = new org.domi.furnace.server.effect.MobEffect.Host() {
        @Override public boolean effectTickAllowed(org.domi.furnace.server.effect.MobEffect effect, int amplifier) {
            return level == null || level.gameEvents().effectTick(LivingEntity.this, effect.name(), amplifier);
        }

        public float health() { return LivingEntity.this.health(); }

        public float maxHealth() { return LivingEntity.this.maxHealth(); }

        public void heal(float amount) { LivingEntity.this.heal(amount); }

        public void heal(float amount, org.domi.furnace.api.event.entity.EntityRegainHealthEvent.RegainReason reason) { LivingEntity.this.heal(amount, reason); }

        public boolean hurtBy(String key, float amount) {
            return LivingEntity.this.hurt(new Damage(key, false, false, false), amount);
        }

        public boolean isPlayer() { return false; }

        public void causeFoodExhaustion(float amount) {}

        public void eat(int nutrition, float saturationModifier) {}

        public float absorption() { return absorptionAmount; }

        public void setAbsorption(float amount) { setAbsorptionAmount(amount); }

        public boolean invertedHealAndHarm() { return type.is("minecraft:inverted_healing_and_harm"); }
    };

    public org.domi.furnace.server.effect.MobEffect.Host effectHost() { return effectHost; }

    public java.util.Collection<org.domi.furnace.server.effect.MobEffectInstance> getActiveEffects() { return activeEffects.values(); }

    public boolean hasEffect(org.domi.furnace.server.effect.MobEffect e) { return activeEffects.containsKey(e); }

    public org.domi.furnace.server.effect.MobEffectInstance getEffect(org.domi.furnace.server.effect.MobEffect e) { return activeEffects.get(e); }

    /** LivingEntity.isAffectedByPotions: 효과 구름이 건드리는가(방어구 거치대는 아니다). */
    public boolean isAffectedByPotions() { return !(health() <= 0.0F); }

    /** LivingEntity.canBeAffected: 되살아나지 않는 몹(언데드)은 재생·독에 안 걸린다. */
    public boolean canBeAffected(org.domi.furnace.server.effect.MobEffectInstance i) {
        if (type.is("minecraft:ignores_poison_and_regen")) {
            return i.effect() != org.domi.furnace.server.effect.MobEffect.REGENERATION && i.effect() != org.domi.furnace.server.effect.MobEffect.POISON;
        }
        return true;
    }

    /** 바닐라 addEffect(효과): 원인 UNKNOWN(Paper). */
    public boolean addEffect(org.domi.furnace.server.effect.MobEffectInstance incoming) { return addEffect(incoming, EntityPotionEffectEvent.Cause.UNKNOWN); }

    public boolean addEffect(org.domi.furnace.server.effect.MobEffectInstance incoming, EntityPotionEffectEvent.Cause cause) { return addEffect(incoming, cause, true); }

    /**
     * Paper LivingEntity.addEffect(효과, 원인, fireEvent): 효과를 돌리는 중(tickEffects)이면 큐에 넣고 true. 같은 종류가 있으면 복사본에 update 해
     * 덮을지(override) 정하고, 이벤트가 취소하면 false, 플러그인이 override 를 바꿀 수 있다. 덮지 않을 때도 바닐라처럼 update 를 불러
     * 약하고 긴 효과를 숨은 효과로 남긴다(Paper 는 남기지 않는다 — 바닐라 규칙을 따른다, 노트 2026-12-04-entity-potion-event).
     */
    public boolean addEffect(org.domi.furnace.server.effect.MobEffectInstance incoming, EntityPotionEffectEvent.Cause cause, boolean fireEvent) {
        if (isTickingEffects) {
            effectsToProcess.add(new ProcessableEffect(incoming, null, cause));
            return true;
        }
        if (!canBeAffected(incoming)) return false;
        var existing = activeEffects.get(incoming.effect());
        boolean computed = existing != null && new org.domi.furnace.server.effect.MobEffectInstance(existing).update(incoming);
        boolean override = computed;
        if (fireEvent) {
            int r = potionDecision(existing, incoming, cause, existing == null ? EntityPotionEffectEvent.Action.ADDED : EntityPotionEffectEvent.Action.CHANGED, computed);
            if (r == org.domi.furnace.server.plugin.GameEvents.POTION_CANCEL) return false;
            if (r >= 0) override = r == 1;
        }
        boolean changed;
        if (existing == null) {
            activeEffects.put(incoming.effect(), incoming);
            if (tracker != null) tracker.broadcast(org.domi.furnace.server.net.protocol.play.UpdateMobEffect.of(id(), incoming, true));
            onEffectAdded(incoming);
            String sound = incoming.effect().soundOnAdded();
            if (sound != null) level.playSound(null, x(), y(), z(), sound, soundSource(), 1.0F, 1.0F);
            changed = true;
        } else if (override) {
            existing.update(incoming);
            if (tracker != null) tracker.broadcast(org.domi.furnace.server.net.protocol.play.UpdateMobEffect.of(id(), existing, false));
            onEffectUpdated(existing);
            changed = true;
        } else {
            if (!computed) existing.update(incoming);   // 바뀐 것은 없고 숨은 효과만 남을 수 있다(바닐라)
            changed = false;
        }
        incoming.effect().onEffectStarted(effectHost, incoming.amplifier());
        return changed;
    }


    /**
     * LivingEntity.updateInvisibilityStatus: 효과가 바뀌면 투명 효과가 있을 때만 투명으로 두고(효과가 하나도 없으면 해제),
     * 몸에서 나는 효과 입자 목록을 맞춘다 — 입자는 클라이언트가 이 목록을 보고 스스로 뿌린다.
     */
    protected void updateInvisibilityStatus() {
        setInvisible(!activeEffects.isEmpty() && hasEffect(org.domi.furnace.server.effect.MobEffect.INVISIBILITY));
        updateEffectParticles();
    }

    /** 바닐라 effectsDirty: 효과가 바뀌면 켜지고, 투명·발광·입자 색은 다음 tickEffects 끝에서 맞춘다. */
    private boolean effectsDirty = true;

    public boolean effectsDirty() { return effectsDirty; }

    public void effectsDirty(boolean dirty) { effectsDirty = dirty; }

    /** 바닐라 updateSynchronizedMobEffectParticles / removeEffectParticles: 효과가 없으면 목록만 비우고 환경 표시는 그대로 둔다. */
    private void updateEffectParticles() {
        entityData.set(DATA_EFFECT_PARTICLES, org.domi.furnace.server.effect.MobEffectInstance.visibleParticles(activeEffects.values()));
        if (!activeEffects.isEmpty()) entityData.set(DATA_EFFECT_AMBIENT, org.domi.furnace.server.effect.MobEffectInstance.allAmbient(activeEffects.values()));
    }

    /** LivingEntity.isCurrentlyGlowing(서버): 발광 효과가 있거나 Glowing 태그. */
    @Override
    public boolean isCurrentlyGlowing() { return hasEffect(org.domi.furnace.server.effect.MobEffect.GLOWING) || super.isCurrentlyGlowing(); }

    /** 바닐라 forceAddEffect: 견주지 않고 갈아 끼운다(이벤트 없음). */
    public void forceAddEffect(org.domi.furnace.server.effect.MobEffectInstance i) {
        if (!canBeAffected(i)) return;
        if (activeEffects.put(i.effect(), i) == null) onEffectAdded(i);
        else onEffectUpdated(i);
    }

    protected void onEffectAdded(org.domi.furnace.server.effect.MobEffectInstance i) {
        effectsDirty = true;
        applyEffectAttributes(i);
    }

    protected void onEffectUpdated(org.domi.furnace.server.effect.MobEffectInstance i) {
        effectsDirty = true;
        applyEffectAttributes(i);
    }

    private void applyEffectAttributes(org.domi.furnace.server.effect.MobEffectInstance i) {
        for (Object[] m : i.effect().attributeModifiers()) {
            Attribute a = Attribute.byName((String) m[0]);
            if (a == null || attributes().get(a) == null) continue;
            var inst = attributes().get(a);
            inst.removeModifier((String) m[1]);
            // 바닐라 MobEffect.addAttributeModifiers = addPermanentModifier: 속성 NBT 에 저장돼 청크를 다시 불러와도 남는다(효과 자체는 효과 목록에서 되살아난다).
            inst.addOrReplaceModifier(new org.domi.furnace.server.attribute.AttributeModifier((String) m[1], ((Number) m[2]).doubleValue() * (i.amplifier() + 1), (Integer) m[3]));
        }
    }

    /** 바닐라 removeEffect: 원인 UNKNOWN(Paper). */
    public boolean removeEffect(org.domi.furnace.server.effect.MobEffect effect) { return removeEffect(effect, EntityPotionEffectEvent.Cause.UNKNOWN); }

    /** Paper removeEffect(종류, 원인): removeEffectNoUpdate 가 지웠으면 onEffectRemoved 하고 true. */
    public boolean removeEffect(org.domi.furnace.server.effect.MobEffect effect, EntityPotionEffectEvent.Cause cause) {
        var e = removeEffectNoUpdate(effect, cause);
        if (e == null) return false;
        onEffectsRemoved(java.util.List.of(e));
        return true;
    }

    /**
     * Paper removeEffectNoUpdate(종류, 원인): 효과를 돌리는 중이면 큐에 넣고 null. 있으면 EntityPotionEffectEvent(REMOVED)를 내고
     * 취소되지 않았으면 목록에서만 뺀다(알림·속성 정리는 부르는 쪽).
     */
    public org.domi.furnace.server.effect.MobEffectInstance removeEffectNoUpdate(org.domi.furnace.server.effect.MobEffect effect, EntityPotionEffectEvent.Cause cause) {
        if (isTickingEffects) {
            effectsToProcess.add(new ProcessableEffect(null, effect, cause));
            return null;
        }
        var e = activeEffects.get(effect);
        if (e == null) return null;
        if (firePotion(e, null, cause, EntityPotionEffectEvent.Action.REMOVED)) return null;
        return activeEffects.remove(effect);
    }

    /** 바닐라 removeAllEffects: 원인 UNKNOWN(Paper). */
    public int removeAllEffects() { return removeAllEffects(EntityPotionEffectEvent.Cause.UNKNOWN); }

    /**
     * Paper removeAllEffects(원인): 효과마다 EntityPotionEffectEvent(CLEARED)를 내고 취소되지 않은 것만 지운다(취소된 효과는 남는다).
     * 돌려줌: 지운 효과 수.
     */
    public int removeAllEffects(EntityPotionEffectEvent.Cause cause) {
        var removed = new java.util.ArrayList<org.domi.furnace.server.effect.MobEffectInstance>(activeEffects.size());
        for (var e : new java.util.ArrayList<>(activeEffects.values())) {
            if (activeEffects.get(e.effect()) != e) continue;   // 앞선 구독자가 이미 바꿨다
            if (firePotion(e, null, cause, EntityPotionEffectEvent.Action.CLEARED)) continue;
            activeEffects.remove(e.effect());
            removed.add(e);
        }
        if (!removed.isEmpty()) onEffectsRemoved(removed);
        return removed.size();
    }

    /** 효과를 없애는 변경의 EntityPotionEffectEvent(override 는 Paper 처럼 참). 취소면 true. */
    private boolean firePotion(org.domi.furnace.server.effect.MobEffectInstance old, org.domi.furnace.server.effect.MobEffectInstance neu,
                               EntityPotionEffectEvent.Cause cause, EntityPotionEffectEvent.Action action) {
        return potionDecision(old, neu, cause, action, true) == org.domi.furnace.server.plugin.GameEvents.POTION_CANCEL;
    }

    /** {@link #withPotionReplay} 가 건 결정 대기열(이 스레드). 있으면 이벤트를 내지 않고 그 대기열의 결정을 쓴다. */
    private static final ThreadLocal<java.util.ArrayDeque<Integer>> POTION_REPLAY = new ThreadLocal<>();

    /**
     * 월드 밖 엔티티의 기록한 효과 호출을 다시 재생할 때: 호출 때 이미 낸 이벤트를 다시 내지 않고 그때의 결정(-1 취소, 0/1 덮기)을 차례로 쓴다.
     * 대기열이 비면 그 뒤의 변경은 이벤트 없이 바닐라 규칙대로다.
     */
    public static <T> T withPotionReplay(java.util.List<Integer> decisions, java.util.function.Supplier<T> body) {
        var prev = POTION_REPLAY.get();
        POTION_REPLAY.set(new java.util.ArrayDeque<>(decisions));
        try {
            return body.get();
        } finally {
            if (prev == null) POTION_REPLAY.remove(); else POTION_REPLAY.set(prev);
        }
    }

    /** 효과 변경 이벤트의 결정: -1 취소, 1/0 덮기, -2 = 이벤트 없음(바닐라 규칙 그대로). */
    private int potionDecision(org.domi.furnace.server.effect.MobEffectInstance old, org.domi.furnace.server.effect.MobEffectInstance neu,
                               EntityPotionEffectEvent.Cause cause, EntityPotionEffectEvent.Action action, boolean override) {
        var replay = POTION_REPLAY.get();
        if (replay != null) {
            Integer d = replay.poll();
            return d == null ? -2 : d;
        }
        var ge = level.gameEvents();
        if (!ge.wantsPotionEffect()) return -2;
        return ge.potionEffect(this, old, neu, cause, action, override);
    }

    /** Paper LivingEntity.ProcessableEffect: 효과를 돌리는 중 들어온 걸기(effect)·지우기(type). */
    private record ProcessableEffect(org.domi.furnace.server.effect.MobEffectInstance effect, org.domi.furnace.server.effect.MobEffect type,
                                     EntityPotionEffectEvent.Cause cause) { }

    private boolean isTickingEffects;
    private final java.util.List<ProcessableEffect> effectsToProcess = new java.util.ArrayList<>();

    /** LivingEntity.onEffectsRemoved: 목록에서 이미 빠진 효과들의 속성 수정자를 떼고 알린 뒤, 바뀐 속성을 한 번만 반영한다. */
    protected void onEffectsRemoved(java.util.Collection<org.domi.furnace.server.effect.MobEffectInstance> removed) {
        effectsDirty = true;
        for (var e : removed) {
            for (Object[] m : e.effect().attributeModifiers()) {
                Attribute a = Attribute.byName((String) m[0]);
                if (a != null && attributes().get(a) != null) attributes().get(a).removeModifier((String) m[1]);
            }
            if (tracker != null) tracker.broadcast(new org.domi.furnace.server.net.protocol.play.RemoveMobEffect(id(), e.effect().registryId()));
        }
        if (health() > maxHealth()) setHealth(maxHealth());
    }

    /**
     * LivingEntity.tickEffects(Paper): 효과마다 적용·감소, 끝난 것은 EntityPotionEffectEvent(EXPIRATION)가 취소하지 않으면 지우고 600틱마다 알린다.
     * 도는 동안 들어온 걸기·지우기는 큐에 모았다가 끝난 뒤 그 원인으로 처리한다(Paper isTickingEffects).
     */
    protected void tickEffects() {
        if (!activeEffects.isEmpty()) {
            isTickingEffects = true;
            try {
                for (var e : new java.util.ArrayList<>(activeEffects.values())) {
                    if (activeEffects.get(e.effect()) != e) continue;
                    boolean alive = e.tick(effectHost, tickCount, () -> {
                        if (tracker != null) tracker.broadcast(org.domi.furnace.server.net.protocol.play.UpdateMobEffect.of(id(), e, false));
                    }, () -> { });
                    if (!alive) {
                        if (!firePotion(e, null, EntityPotionEffectEvent.Cause.EXPIRATION, EntityPotionEffectEvent.Action.REMOVED)) {
                            activeEffects.remove(e.effect());
                            onEffectsRemoved(java.util.List.of(e));
                        }
                    } else if (e.duration() % 600 == 0) {
                        if (tracker != null) tracker.broadcast(org.domi.furnace.server.net.protocol.play.UpdateMobEffect.of(id(), e, false));
                    }
                }
            } finally {
                isTickingEffects = false;
            }
            if (!effectsToProcess.isEmpty()) {   // Paper: 돌리는 중에 들어온 것은 여기서(색을 맞추기 앞)
                var queued = new java.util.ArrayList<>(effectsToProcess);
                effectsToProcess.clear();
                for (var q : queued) {
                    if (q.effect() != null) addEffect(q.effect(), q.cause());
                    else removeEffect(q.type(), q.cause());
                }
            }
        }
        if (effectsDirty) {
            updateInvisibilityStatus();
            syncGlowingFlag();
            effectsDirty = false;
        }
        drawEffectParticle();
    }

    /** tickEffects 끝의 효과 입자: 입자는 클라이언트가 그리지만 서버도 같은 엔티티 난수를 쓴다(뿌릴 차례면 종류 하나와 자리 셋). */
    private void drawEffectParticle() {
        var particles = (java.util.List<?>) entityData.get(DATA_EFFECT_PARTICLES);
        if (particles.isEmpty()) return;
        int chance = (isInvisible() ? 15 : 4) * ((Boolean) entityData.get(DATA_EFFECT_AMBIENT) ? 5 : 1);
        if (random.nextInt(chance) == 0) {
            random.nextInt(particles.size());
            for (int i = 0; i < 3; i++) random.nextDouble();
        }
    }

    // ------------------------------------------------------------------ 소리

    /** getFallSounds(): {작은 낙하 소리, 큰 낙하 소리}. 바닐라 LivingEntity 는 generic, 몬스터는 hostile, 갑옷 거치대는 armor_stand.fall 둘 다. */
    public String[] fallSounds() { return GENERIC_FALL_SOUNDS; }

    private static final String[] GENERIC_FALL_SOUNDS = {"minecraft:entity.generic.small_fall", "minecraft:entity.generic.big_fall"};

    protected String getHurtSound(Damage source) { return null; }

    /** Paper CraftLivingEntity#getHurtSound(): 바닐라 generic 피해로 getHurtSound 를 부른 소리 이름(없으면 null). */
    public final String hurtSoundOfGeneric() { return getHurtSound(new Damage("minecraft:generic", false, false, false)); }

    /** Paper CraftLivingEntity#getDeathSound(): 죽을 때 소리 이름(없으면 null). */
    public final String deathSoundName() { return getDeathSound(); }

    protected String getDeathSound() { return null; }

    protected String getAmbientSound() { return null; }

    protected void playHurtSound(Damage source) { makeSound(getHurtSound(source)); }

    protected float getSoundVolume() { return 1.0F; }

    /** getVoicePitch: 아기는 높게(약 1.5), 평소 약 1.0 — 엔티티 난수 두 번을 쓴다. */
    public float getVoicePitch() {
        return isBaby() ? (random.nextFloat() - random.nextFloat()) * 0.2F + 1.5F : (random.nextFloat() - random.nextFloat()) * 0.2F + 1.0F;
    }

    public boolean isBaby() { return false; }

    /** getAgeScale: 아기면 0.5. */
    public float getAgeScale() { return isBaby() ? 0.5F : 1.0F; }

    /** getScale(scale 속성) × 나이 배율 — 기본 몸 크기와 부착점의 배율. */
    @Override
    protected float dimensionScale() { return (float) attributeValue(Attribute.SCALE) * getAgeScale(); }

    // ------------------------------------------------------------------ 탑승(LivingEntity)

    /** LivingEntity.getPassengerRidingPosition: 배율은 getScale × getAgeScale. */
    @Override
    public Vec3 getPassengerRidingPosition(Rider r) {
        return new Vec3(x(), y(), z()).add(getPassengerAttachmentPoint(r, (float) attributeValue(Attribute.SCALE) * getAgeScale()));
    }

    /** LivingEntity.stopRiding: 탈것이 바뀌었으면 내릴 자리로 옮긴다(dismountVehicle). */
    @Override
    public void stopRiding() {
        Rider v = vehicle();
        super.stopRiding();
        if (v != null && v != vehicle()) dismountVehicle(v);
    }

    /** dismountVehicle: 지워졌으면 그 자리, 탈것이 있고 차원문 블록 위가 아니면 탈것이 정한 자리, 아니면 둘 중 높은 y. */
    protected void dismountVehicle(Rider v) {
        Vec3 p = dismountSpot(this, v);
        dismountTo(p.x(), p.y(), p.z());
    }

    /**
     * travelRidden(player, input): tickRidden 뒤, 서버에서는 조종이 클라이언트 쪽(isControlledByLocalInstance 거짓)이라
     * 스스로 움직이지 않고 속도만 지운다. 위치는 move_vehicle 이 정한다.
     */
    protected void travelRidden(Player p) {
        tickRidden(p);
        setDeltaMovement(0.0, 0.0, 0.0);
    }

    /** tickRidden(player, input): 탄 플레이어 쪽 회전 등(종류별). */
    protected void tickRidden(Player p) {}

    /** LivingEntity.rideTick: 탄 동안은 낙하 거리를 지운다. */
    @Override
    public void rideTick() {
        super.rideTick();
        resetFallDistance();
    }

    public void makeSound(String sound) {
        if (sound != null) playSound(sound, getSoundVolume(), getVoicePitch());
    }

    @Override
    protected boolean hurtBody(Damage source, float amount) { return hurtBy(source, amount, null); }

    /** LivingEntity.kill: generic_kill 피해 Float.MAX_VALUE(무적 무시, 죽음 처리·전리품은 피해 경로가 한다). */
    @Override
    public void kill() { hurt(Damage.GENERIC_KILL, Float.MAX_VALUE); }

    /**
     * 플러그인 API 의 setHealth(0): Paper CraftLivingEntity#setHealth 처럼 체력을 0 으로 하고 generic 피해로 죽는다(die). 피해 이벤트·토템·피해 무적을 거치지 않으므로
     * 피해 이벤트 처리기 안에서 불러도 피해 이벤트가 다시 나지 않는다.
     */
    public void dieFromApi() {
        setHealth(0f);
        dieFrom(new org.domi.furnace.server.entity.damage.DamageSource(DamageType.byKey(Damage.GENERIC.type()), null, null, null));
    }

    /**
     * 바닐라 {@code die(DamageSource)} 를 밖에서 직접 부른 것(NMS {@code LivingEntity#die}). 체력은 건드리지 않고 피해 이벤트·토템도 거치지 않는다.
     * 원인·직접 엔티티·위치는 이 죽음의 것만 보인다(바깥 피해가 처리 중이면 끝난 뒤 되돌린다). 사망 소리는 Paper playDeathSound 처럼 여기서도 난다.
     */
    public void dieFrom(org.domi.furnace.server.entity.damage.DamageSource src) {
        if (isRemoved() || dead || level == null) return;
        Targetable attacker = lastDamageAttacker;
        Entity direct = pendingDirect;
        int directId = pendingDirectId;
        double[] eventPos = pendingEventPos;
        Object[] deathSound = pendingDeathSound;
        lastDamageAttacker = src.attacker();
        pendingDirect = src.directEntity();
        pendingDirectId = src.direct() != null ? src.direct().id() : -2;
        pendingEventPos = src.position();
        pendingDeathSound = null;
        String ds = isSilent() ? null : getDeathSound();
        if (ds != null && level.gameEvents().wantsEntityDeath()) pendingDeathSound = new Object[] {ds, getSoundVolume(), getVoicePitch()};
        else makeSound(ds);
        try {
            // 바깥 피해의 덧붙임(블록·위치 …)이 이 죽음에 붙지 않게 비우고 돈다
            org.domi.furnace.server.entity.damage.DamageContext.run(null, () -> { die(Damage.of(src.type())); return true; });
        } finally {
            lastDamageAttacker = attacker;
            pendingDirect = direct;
            pendingDirectId = directId;
            pendingEventPos = eventPos;
            pendingDeathSound = deathSound;
        }
    }

    // ------------------------------------------------------------------ Targetable

    @Override public int id() { return super.id(); }

    @Override public boolean canBeSeenAsEnemy() { return !isInvulnerable() && canBeSeenByAnyone(); }

    /** getVisibilityPercent: 웅크림 ×0.8, 투명 ×0.7×방어구 가림, 같은 종류 머리 아이템 ×0.5. */
    @Override
    public double visibilityPercent(Entity looker) {
        ItemStack head = getItemBySlot(EquipmentSlot.HEAD);
        return Visibility.percent(isShiftKeyDown(), isInvisible(),
                Visibility.armorCoverPercentage(head, getItemBySlot(EquipmentSlot.CHEST), getItemBySlot(EquipmentSlot.LEGS), getItemBySlot(EquipmentSlot.FEET)), head, looker);
    }

    @Override public boolean isPlayer() { return false; }

    @Override
    public boolean hurtByMob(Damage source, float amount, Mob attacker) { return hurtBy(source, amount, attacker); }

    /** 마지막으로 이 엔티티를 때린 몹(100틱 지나거나 죽으면 비운다)과 맞은 때의 tickCount. */
    protected Targetable lastHurtByMob;
    protected int lastHurtByMobTimestamp;
    /** 마지막으로 이 엔티티가 때린 대상(죽으면 비운다). */
    protected Targetable lastHurtMob;

    /** 저장에서 읽었지만 아직 월드에서 찾지 못한 상대(바닐라 EntityReference 의 UUID). 새 상대가 생기면 버린다. */
    private java.util.UUID savedHurtByPlayer, savedHurtByMob;

    private void resolveSavedAttackers() {
        if (savedHurtByPlayer != null) {
            Player p = lastHurtByPlayer == null ? level.playerByUuid(savedHurtByPlayer) : null;
            if (p != null) lastHurtByPlayer = p;
            if (lastHurtByPlayer != null || lastHurtByPlayerTime <= 0) savedHurtByPlayer = null;
        }
        if (savedHurtByMob != null) {
            Targetable t = null;
            if (lastHurtByMob == null) {
                t = level.playerByUuid(savedHurtByMob);
                if (t == null && level.entityByUuid(savedHurtByMob) instanceof LivingEntity e) t = e;
                if (t != null) lastHurtByMob = t;
            }
            if (lastHurtByMob != null || tickCount - lastHurtByMobTimestamp > 100) savedHurtByMob = null;
        }
    }

    @Override public Targetable getLastHurtByMob() { return lastHurtByMob; }

    @Override public int getLastHurtByMobTimestamp() { return lastHurtByMobTimestamp; }

    public void setLastHurtByMob(Targetable e) {
        savedHurtByMob = null;
        lastHurtByMob = e;
        lastHurtByMobTimestamp = tickCount;
    }

    protected int lastHurtMobTimestamp;

    @Override public boolean isPickable() { return !isRemoved(); }

    public void setLastHurtByPlayer(Player p) {
        lastHurtByPlayer = p;
        lastHurtByPlayerTime = tickCount;
    }

    @Override public Targetable getLastHurtMob() { return lastHurtMob; }

    @Override public int getLastHurtMobTimestamp() { return lastHurtMobTimestamp; }

    public void setLastHurtMob(Targetable t) {
        lastHurtMob = t instanceof EnderDragonPart ? null : t;   // 바닐라: LivingEntity 가 아니면 null
        lastHurtMobTimestamp = tickCount;
    }

    /** 처리 중인 피해의 단계 값(Paper DamageModifier, DamagePreview 칸 순서) — hurtBy 가 actuallyHurt 동안만 둔다. */
    private double[] pendingModifiers;

    /** 처리 중인 피해의 단계 값(actuallyHurt 를 덮어쓴 하위 클래스용). hurtBy 밖이면 null. */
    protected final double[] pendingModifiers() { return pendingModifiers; }

    /**
     * Paper LivingEntity.actuallyHurt(source, f, event)의 몹 갈래. f 는 체력에서 뺄 값(단계 합).
     * 저항 통계 → 투구 내구도(f 로) → 갑옷 내구도(BASE+BLOCKING+HARD_HAT) → 흡수 체력에서 -ABSORPTION 만큼 → f 가 0 이하여도 전투 기록·체력 - f·흡수 체력 - f·ENTITY_DAMAGE.
     * 방패 단계는 없다(Paper 가 플레이어에게만 붙인다).
     * 체력을 건드리지 않고 끝내면(늑대 갑옷) false 를 돌려주고, hurt 도 false 로 끝난다.
     */
    protected boolean actuallyHurt(Damage source, float f) {
        double[] m = pendingModifiers;
        if (isInvulnerableTo(source)) return true;
        // Paper: 원인(source.getEntity())이 플레이어면 PlayerAttackEntityCooldownResetEvent → 공격 쿨다운 초기화(Player.attack 이 아니라 여기서)
        if (hurtAttacker instanceof Player ap && level != null) ap.resetAttackCooldownByDamage(level.gameEvents(), this);
        Rider causing = hurtAttacker instanceof Rider r ? r : null;
        Rider direct = pendingDirect != null ? pendingDirect : causing;
        if (m[org.domi.furnace.api.event.entity.DamagePreview.RESISTANCE] < 0.0) {
            awardDealtStat("minecraft:damage_dealt_resisted", (float) -m[org.domi.furnace.api.event.entity.DamagePreview.RESISTANCE]);
        }
        if (DamageType.keyHasTag(source.type(), "damages_helmet") && !getItemBySlot(EquipmentSlot.HEAD).isEmpty()) hurtHelmet(source, f);
        if (!DamageType.keyHasTag(source.type(), "bypasses_armor")) hurtArmor(source, (float) (m[org.domi.furnace.api.event.entity.DamagePreview.BASE] + m[org.domi.furnace.api.event.entity.DamagePreview.BLOCKING] + m[org.domi.furnace.api.event.entity.DamagePreview.HARD_HAT]));
        float absorbed = (float) -m[org.domi.furnace.api.event.entity.DamagePreview.ABSORPTION];
        setAbsorptionAmount(Math.max(absorptionAmount - absorbed, 0.0F));
        awardDealtStat("minecraft:damage_dealt_absorbed", absorbed);
        // alive 는 피해 전 isAlive()(바닐라와 같다). 낙하 위치는 CombatTracker.recordDamage 처럼 맞은 순간의 것
        recordCombat(new org.domi.furnace.server.entity.damage.DamageSource(DamageType.byKey(source.type()), causing, direct, null), f);
        setHealth(health() - f);
        setAbsorptionAmount(absorptionAmount - f);
        gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.ENTITY_DAMAGE);   // btn:1542
        return true;
    }

    /** 바닐라 LivingEntity: 원인 엔티티가 플레이어면 그가 입힌 흡수·저항 양을 Math.round(값 * 10) 으로(0 보다 크고 3.4028235E37 보다 작을 때). */
    private void awardDealtStat(String stat, float amount) {
        if (!(hurtAttacker instanceof Player p) || !(amount > 0.0F && amount < 3.4028235E37F)) return;
        int n = Math.round(amount * 10.0F);
        if (p.onOwnerThread()) p.awardStat(stat, n);   // 다른 region 의 플레이어면 그 스레드에서
        else p.runOnOwner(() -> p.awardStat(stat, n));
    }

    /**
     * 피해 시점 단계 식(Paper handleEntityDamage 의 식, Bukkit DamageModifier 와 같은 값). 식은 부를 때의 상태를 읽고 통계·내구도를 건드리지 않는다.
     * 저항은 바닐라 getDamageAfterMagicAbsorb 앞부분, 마법은 그 뒷부분(보호 인챈트) + 엔티티 고유(마녀) — Paper 가 나눈 그대로.
     */
    private final class LivingDamagePreview extends org.domi.furnace.server.entity.damage.ServerDamagePreview {
        private final Damage source;
        private final Shields.Source shield;

        private final float windowDamage;

        LivingDamagePreview(Damage source, Shields.Source shield, float windowDamage) {
            this.source = source;
            this.shield = shield;
            this.windowDamage = windowDamage;
        }

        @Override public float windowDamage() { return windowDamage; }
        @Override public boolean freezeType() { return DamageType.keyHasTag(source.type(), "is_freezing"); }
        @Override public boolean helmetType() { return DamageType.keyHasTag(source.type(), "damages_helmet"); }
        @Override public boolean human() { return false; }
        @Override public boolean freezeExtra() { return LivingEntity.this.freezeExtra(source); }
        @Override public boolean wearsHelmet() { return !getItemBySlot(EquipmentSlot.HEAD).isEmpty(); }
        @Override public boolean blocked() { return blockedAmount(1.0F) > 0.0F; }
        @Override public float blockedAmount(float amount) { return Shields.blockedAmount(getItemBlockingWith(), yHeadRot, x(), z(), shield, amount); }
        @Override public float afterArmor(float amount) { return getDamageAfterArmorAbsorb(source, amount); }
        @Override public boolean armorApplies() { return !DamageType.keyHasTag(source.type(), "bypasses_armor"); }

        @Override
        public boolean resistanceApplies() {
            return getEffect(org.domi.furnace.server.effect.MobEffect.RESISTANCE) != null && !DamageType.keyHasTag(source.type(), "bypasses_effects")
                    && !DamageType.keyHasTag(source.type(), "bypasses_resistance");
        }

        @Override
        public int resistanceAmplifier() {
            var e = getEffect(org.domi.furnace.server.effect.MobEffect.RESISTANCE);
            return e == null ? -1 : e.amplifier();
        }

        @Override
        public boolean enchantmentsApply() {
            return !DamageType.keyHasTag(source.type(), "bypasses_effects") && !DamageType.keyHasTag(source.type(), "bypasses_enchantments") && protection(source) > 0.0F;
        }

        @Override public float afterEnchantments(float amount) { return afterProtection(source, amount); }

        @Override
        public float armorFormula(float amount) {
            return org.domi.furnace.server.entity.damage.CombatRules.getDamageAfterAbsorb(amount,
                    (float) attributeValue(Attribute.ARMOR), (float) attributeValue(Attribute.ARMOR_TOUGHNESS), source.weapon());
        }

        @Override
        public float enchantmentFormula(float amount) {
            float prot = protection(source);
            return prot > 0.0F ? org.domi.furnace.server.entity.damage.CombatRules.getDamageAfterMagicAbsorb(amount, prot) : amount;
        }
        @Override public boolean entityApplies() { return entityStageApplies(source); }
        @Override public float afterEntity(float amount) { return entityStage(source, amount); }
        @Override public float absorption() { return absorptionAmount; }
    }

    /** 바닐라 getDamageAfterMagicAbsorb 의 저항 뒤: bypasses_effects 면 그대로, 0 이하면 0, bypasses_enchantments 면 그대로, 보호 인챈트(통계 없음). */
    private float afterProtection(Damage source, float amount) {
        if (DamageType.keyHasTag(source.type(), "bypasses_effects")) return amount;
        if (amount <= 0.0F) return 0.0F;
        if (DamageType.keyHasTag(source.type(), "bypasses_enchantments")) return amount;
        float prot = protection(source);
        return prot > 0.0F ? org.domi.furnace.server.entity.damage.CombatRules.getDamageAfterMagicAbsorb(amount, prot) : amount;
    }

    /** 장비 칸 전부의 보호 인챈트 값(EnchantmentHelper.getDamageProtection). */
    private float protection(Damage source) {
        return org.domi.furnace.server.entity.damage.CombatRules.damageProtection(source.type(),
                getItemBySlot(EquipmentSlot.HEAD), getItemBySlot(EquipmentSlot.CHEST), getItemBySlot(EquipmentSlot.LEGS), getItemBySlot(EquipmentSlot.FEET), getItemBySlot(EquipmentSlot.BODY));
    }

    /** LivingEntity.getDamageAfterArmorAbsorb: CombatRules.getDamageAfterAbsorb(damage, armor, toughness). */
    protected float getDamageAfterArmorAbsorb(Damage source, float amount) {
        if (DamageType.keyHasTag(source.type(), "bypasses_armor")) return amount;
        return org.domi.furnace.server.entity.damage.CombatRules.getDamageAfterAbsorb(amount,
                (float) attributeValue(Attribute.ARMOR), (float) attributeValue(Attribute.ARMOR_TOUGHNESS), source.weapon());
    }

    /** 엔티티 고유 경감이 이 피해에 적용되는가(보호 인챈트 뒤, 흡수 앞 — 바닐라에서는 마녀의 getDamageAfterMagicAbsorb 끝). 처리 중인 피해의 원인은 {@link #hurtAttacker()}. */
    protected boolean entityStageApplies(Damage source) { return false; }

    /** 엔티티 고유 경감 식. entityStageApplies 가 참일 때 불린다. */
    protected float entityStage(Damage source, float amount) { return amount; }

    /**
     * LivingEntity.checkTotemDeathProtection: bypasses_invulnerability 가 아니면 주 손 → 보조 손 순으로 death_protection 을 가진 아이템을 찾아
     * 하나 줄이고 체력 1, 그 컴포넌트의 효과, 엔티티 이벤트 35.
     */
    protected boolean checkTotemDeathProtection(Damage source) {
        if (DamageType.keyHasTag(source.type(), "bypasses_invulnerability")) return false;
        ItemStack used = null;
        EquipmentSlot usedSlot = null;
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND}) {
            ItemStack s = getItemBySlot(slot);
            if (Consumables.protectsFromDeath(s)) {
                used = s;   // 바닐라: 줄이기 전 스택 복사
                usedSlot = slot;
                break;
            }
        }
        // Paper EntityResurrectEvent: 토템이 없으면 처음부터 취소된 채 불리고, 취소되면 되살아나지 않는다. 토템은 이벤트 뒤에 줄인다
        if (!level.gameEvents().entityResurrect(this, used == null ? -1 : usedSlot == EquipmentSlot.MAINHAND ? 0 : 1)) return false;
        if (used != null) updateItemSlot(usedSlot, used.withCount(used.count() - 1));   // shrink(1): 제자리
        setHealth(1.0F);
        Consumables.applyDeathEffects(ItemUser.of(this), used);
        broadcastEntityEvent((byte) 35);
        return true;
    }

    @Override
    public void knockback(double strength, double dx, double dz) { knockback(strength, dx, dz, null, "UNKNOWN"); }

    /**
     * LivingEntity.knockback(strength, x, z): 방향(x,z)의 반대로 밀린다. Paper 처럼 저항이 1 이라 세기가 0 이어도 속도는 절반이 된다
     * (바닐라는 여기서 그만둔다).
     */
    @Override
    public void knockback(double strength, double dx, double dz, Rider attacker, String cause) {
        strength *= 1.0 - attributeValue(Attribute.KNOCKBACK_RESISTANCE);
        // 방향이 거의 0 이면 Math.random 으로 다시 뽑는다(엔티티 난수는 쓰지 않는다)
        while (dx * dx + dz * dz < 1.0E-5F) {
            dx = (Math.random() - Math.random()) * 0.01;
            dz = (Math.random() - Math.random()) * 0.01;
        }
        double len = Math.sqrt(dx * dx + dz * dz);
        double nx = len < 1.0E-5 ? 0.0 : dx / len * strength, nz = len < 1.0E-5 ? 0.0 : dz / len * strength;
        double[] v = {vx(), vy(), vz()};
        double[] n = knockedBack(level.gameEvents(), this, attacker, cause, strength, v,
                new double[] {v[0] / 2.0 - nx, onGround() ? Math.min(0.4, v[1] / 2.0 + strength) : v[1], v[2] / 2.0 - nz});
        if (n == null) return;
        hasImpulse = true;
        setDeltaMovement(n[0], n[1], n[2]);
    }

    /**
     * 밀림 이벤트(Paper CraftEventFactory.callEntityKnockbackEvent): next 는 밀린 뒤 속도. 듣는 곳이 없거나 바꾸지 않았으면 next 그대로,
     * 바꿨으면 지금 속도 + 바꾼 벡터, 취소면 null.
     */
    static double[] knockedBack(org.domi.furnace.server.plugin.GameEvents ge, Rider target, Rider attacker, String cause, double strength,
                                double[] velocity, double[] next) {
        if (!ge.listensKnockback()) return next;
        double[] d = {next[0] - velocity[0], next[1] - velocity[1], next[2] - velocity[2]};
        double[] k = ge.entityKnockedBack(target, attacker, cause, strength, velocity, d);
        if (k == null) return null;
        if (k[0] == d[0] && k[1] == d[1] && k[2] == d[2]) return next;
        return new double[] {velocity[0] + k[0], velocity[1] + k[1], velocity[2] + k[2]};
    }

    /** Paper hurt: 원인이 200칸 넘게 떨어져 있으면 그 축의 방향을 무작위로 바꾼다(플레이어가 피해 원인의 먼 위치를 알아내지 못하게). */
    static double hideFar(double d) { return d > 200.0 || d < -200.0 ? Math.random() - Math.random() : d; }

    /** 밀림의 원인 엔티티(Paper source.getEntity): 피해를 준 엔티티, 없으면 쏜 이 없는 화살·삼지창 자신. */
    static Rider knockbackAttacker(Targetable attacker, Object direct) {
        return attacker instanceof Rider r ? r : direct instanceof AbstractArrow a ? a : null;
    }

    /** LivingEntity.die: 전리품·경험치를 떨군 뒤 죽음 이벤트(3)를 알린다. */
    /** die 안에서: 죽인 피해의 원인 엔티티(damageSource.getEntity, 살아 있는 것만). hurtBy 가 die 직전에 기록한다. */
    protected Targetable damageSourceEntity() { return lastDamageAttacker; }

    public void die(Damage source) {
        if (isRemoved() || dead) return;
        if (hasCustomName() && PaperSettings.current().logNamedDeaths()) {   // Spigot settings.log-named-deaths
            DEATH_LOG.info("Named entity {} died: {}", this, combatDeathMessage().getString());
        }
        var ge = level.gameEvents();
        Targetable credit = getKillCredit();   // 바닐라는 드롭 앞에서 본다
        if (ge.wantsEntityDeath()) {
            dieWithEvent(source, ge, credit);
            return;
        }
        // getKillCredit().awardKillScore(this, deathScore, source): lastHurtByPlayer, 없으면 lastHurtByMob
        awardKillCredit(source);
        dead = true;
        // damageSource.getEntity().killedEntity: false 면 드롭 없음(좀비가 주민을 감염시킴). Player.killedEntity 는 killed:<종류> 통계 후 true.
        if (killedBySource()) {
            gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.ENTITY_DIE);   // 스컬크 촉매가 여기서 경험치를 가져간다
            dropAllDeathLoot(source);
        }
        afterDeath(credit);
    }

    /** 바닐라 die 의 끝: 위더 장미 → 엔티티 이벤트 3 → DYING 자세. */
    private void afterDeath(Targetable credit) {
        if (credit instanceof WitherBoss) createWitherRose();
        broadcastEntityEvent((byte) 3);
        setPose(POSE_DYING);
    }

    /**
     * LivingEntity.createWitherRose: 위더가 죽인 몹 자리에 위더 장미를 심고, 못 심으면(mobGriefing 끔·빈칸 아님·설 수 없음·이벤트 취소) 아이템으로 떨군다.
     * 플레이어는 Paper 에서 장미가 없다(ServerPlayer.die 가 dead 를 켜지 않아 createWitherRose 가 바로 끝난다).
     */
    private void createWitherRose() {
        if (level.gameRule("mobGriefing")) {
            var pos = blockPosition();
            int rose = org.domi.furnace.server.block.B.defaultState("minecraft:wither_rose");
            if (org.domi.furnace.server.block.B.isAir(level.getBlockState(pos)) && org.domi.furnace.server.block.B.canSurvive(rose, level, pos)
                    && org.domi.furnace.server.block.B.formBy(level, pos, rose, this)) return;
        }
        dropItemEntity(new ItemEntity(level, level.nextEntityId(), x(), y(), z(), new ItemStack(org.domi.furnace.server.item.ItemContext.id("minecraft:item", "wither_rose"), 1)));
    }

    private void awardKillCredit(Damage source) {
        Targetable credit = lastHurtByPlayer != null ? lastHurtByPlayer : lastHurtByMob;
        if (credit != null) {
            Rider causing = damageSourceEntity() instanceof Rider r ? r : null;
            Rider direct = pendingDirect != null ? pendingDirect : pendingDirectId == -2 ? null : causing;
            KillCredit.award(credit, this, KillCredit.source(source.type(), causing, direct));
        }
    }

    /** killed:<종류> 통계 + damageSource.getEntity().killedEntity — false 면 전리품이 없다. */
    private boolean killedBySource() {
        if (damageSourceEntity() instanceof Player pk) {
            String stat = "minecraft:killed:" + type.name();
            pk.runOnOwner(() -> pk.awardStat(stat, 1));
        }
        return !(damageSourceEntity() instanceof Mob killer) || killer.killedEntity(this);
    }

    /**
     * 플러그인 EntityDeathEvent 를 들을 때의 죽음(Paper 의 취소 가능한 사망과 같은 결과):
     * 전리품 표·특수 전리품·장비 드롭을 바닐라 순서대로 굴려 아이템 엔티티를 만들되 아직 넣지 않고(난수 순서는 바닐라 그대로),
     * 몹 장비 칸·상자 같은 몸 상태 정리는 미뤄 둔 채 이벤트를 부른다. 취소되면 미룬 정리를 버리고 체력을 reviveHealth 로 되돌린다
     * (드롭·경험치·사망 소리·엔티티 이벤트 3 없음). 아니면 소리 → 점수 → entity_die → 이벤트 목록대로 드롭 → 경험치.
     * 플러그인이 손대지 않은 아이템은 미리 만든 아이템 엔티티를 그대로 넣고, 바뀌거나 새로 넣은 아이템은 몸 위치에 새로 만든다.
     */
    private void dieWithEvent(Damage source, org.domi.furnace.server.plugin.GameEvents ge, Targetable credit) {
        Object[] sound = pendingDeathSound;
        pendingDeathSound = null;
        dead = true;
        java.util.List<ItemEntity> captured = new java.util.ArrayList<>();
        java.util.List<Runnable> afterDeath = new java.util.ArrayList<>();
        deathCapture = captured;
        deathCleanup = afterDeath;
        try {
            dropDeathItems(source);
        } finally {
            deathCapture = null;
            deathCleanup = null;
        }
        // CraftBukkit getExpReward: dropExperience 의 조건을 미리 본 값(바닐라와 같은 자리에서 굴린다)
        int exp = experienceDropAllowed() ? getExperienceReward() : 0;
        java.util.List<ItemStack> stacks = new java.util.ArrayList<>(captured.size());
        java.util.IdentityHashMap<ItemStack, java.util.ArrayDeque<ItemEntity>> byStack = new java.util.IdentityHashMap<>();
        for (ItemEntity ie : captured) {
            ItemStack st = ie.getItem();
            stacks.add(st);
            byStack.computeIfAbsent(st, k -> new java.util.ArrayDeque<>()).add(ie);
        }
        var killing = org.domi.furnace.server.entity.damage.DeathSource.of(source.type(), lastDamageAttacker instanceof Rider r ? r : null, pendingDirect, pendingEventPos);
        // Paper populateFields: 소리는 무적 창 안의 죽음(sound 가 없다)·조용한 엔티티면 꺼진 채로 이벤트에 실린다 — 처리기가 켜거나 바꿀 수 있다
        var ds = sound != null ? new org.domi.furnace.api.event.entity.DeathSound(!isSilent(), soundKey((String) sound[0]), soundSource(), (Float) sound[1], (Float) sound[2])
                : new org.domi.furnace.api.event.entity.DeathSound(false, soundKey(getDeathSound()), soundSource(), getSoundVolume(), getVoicePitch());
        var out = ge.entityDeath(this, stacks, exp, killing, ds);
        if (out.cancelled()) {
            dead = false;
            setHealth(out.reviveHealth());
            return;
        }
        ds = out.sound();
        if (ds.audible()) level.playSound(null, x(), y(), z(), ds.sound(), ds.category(), ds.volume(), ds.pitch());
        awardKillCredit(source);   // 장비를 비우기 전(바닐라·Paper 순서) — player_killed_entity 조건이 떨군 장비를 본다
        for (Runnable r : afterDeath) r.run();
        if (killedBySource()) {
            gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.ENTITY_DIE);   // 스컬크 촉매가 여기서 경험치를 가져간다
            java.util.List<ItemEntity> spawned = ge.wantsDeathDrops() ? new java.util.ArrayList<>() : null;
            for (ItemStack st : out.drops()) {
                var q = byStack.get(st);
                ItemEntity ie = q == null ? null : q.poll();
                if (ie == null) {
                    ie = new ItemEntity(level, level.nextEntityId(), x(), y(), z(), st);   // CraftWorld.dropItem(몸 위치)
                    ie.setDefaultPickUpDelay();
                }
                if (level.addFreshEntity(ie) && spawned != null) spawned.add(ie);
            }
            if (spawned != null) ge.deathDrops(this, spawned);
            if (!wasExperienceConsumed() && out.droppedExp() > 0) ExperienceOrb.award(level, x(), y(), z(), out.droppedExp(), ExperienceOrb.ENTITY_DEATH, ExperienceOrb.uuidOf(damageSourceEntity()), uuid());
        }
        afterDeath(credit);
    }

    /**
     * CraftBukkit callEntityDeathEvent 를 die 밖에서 부르는 곳(갑옷 거치대가 부서질 때, 갑옷 거치대·엔더 드래곤의 kill): 드롭 목록과 경험치로
     * EntityDeathEvent 를 부르고, 취소가 아니면 사망 소리를 낸다(듣는 쪽이 없어도 Paper 처럼 낸다). 드롭을 떨구는 일은 부른 쪽이 한다.
     */
    protected final org.domi.furnace.server.plugin.GameEvents.EntityDeathOutcome killEvent(Damage source, Targetable attacker, java.util.List<ItemStack> drops, boolean silent) {
        var ge = level.gameEvents();
        String name = getDeathSound();
        var ds = new org.domi.furnace.api.event.entity.DeathSound(!silent && !isSilent(), soundKey(name), soundSource(), getSoundVolume(), getVoicePitch());
        int exp = experienceDropAllowed() ? getExperienceReward() : 0;
        var out = !ge.wantsEntityDeath() ? new org.domi.furnace.server.plugin.GameEvents.EntityDeathOutcome(false, 0f, drops, exp, ds)
                : ge.entityDeath(this, drops, exp, org.domi.furnace.server.entity.damage.DeathSource.of(source.type(), attacker instanceof Rider r ? r : null, pendingDirect, pendingEventPos), ds);
        if (!out.cancelled() && out.sound().audible()) {
            var s = out.sound();
            level.playSound(null, x(), y(), z(), s.sound(), s.category(), s.volume(), s.pitch());
        }
        return out;
    }

    private static String soundKey(String name) { return name == null || name.indexOf(':') >= 0 ? name : "minecraft:" + name; }

    /** 사망 이벤트를 부르기 전 드롭을 모으는 중이면 그 목록(아니면 null) — spawnAtLocation 이 아이템 엔티티를 넣지 않고 여기에 둔다. */
    private java.util.List<ItemEntity> deathCapture;
    /** 드롭을 모으는 동안 미룬 몸 상태 정리(장비 칸 비우기 등) — 이벤트가 취소되지 않았을 때만 돈다. */
    private java.util.List<Runnable> deathCleanup;
    /** hurt 가 뽑아 둔 사망 소리(이름, 크기, 높이) — 이벤트가 취소되지 않았을 때 낸다. */
    private Object[] pendingDeathSound;

    /**
     * 장비 칸 비우기처럼 죽을 때 드롭과 함께 하는 몸 상태 정리. 사망 이벤트를 위해 드롭을 모으는 중이면 이벤트 뒤로 미루고(취소되면 하지 않는다 —
     * Paper clearedEquipmentSlots·postDeathDropItems), 아니면 바로 한다.
     */
    protected final void afterDeathDrop(Runnable r) {
        if (deathCleanup != null) deathCleanup.add(r);
        else r.run();
    }

    protected void dropAllDeathLoot(Damage source) {
        dropDeathItems(source);
        dropExperience();
    }

    /** dropAllDeathLoot 의 아이템 부분: 전리품 표·특수 전리품(doMobLoot 일 때) → 장비(안장·상자·주머니). */
    private void dropDeathItems(Damage source) {
        boolean byPlayer = lastHurtByPlayerTime > 0;
        if (shouldDropLoot() && level.gameRule("doMobLoot")) {
            dropFromLootTable(source, byPlayer);
            dropCustomDeathLoot(source, byPlayer);
        }
        dropEquipment();
    }

    protected boolean shouldDropLoot() { return true; }

    /** Paper Mob.lootTable(DeathLootTable): 정해 둔 표(없으면 null — 종류 기본 표를 쓴다). */
    public String deathLootTable() { return deathLootTable; }

    public void setDeathLootTable(String table) { deathLootTable = table; }

    public long deathLootTableSeed() { return deathLootTableSeed; }

    public void setDeathLootTableSeed(long seed) { deathLootTableSeed = seed; }

    /** 종류의 기본 표: minecraft:entities/<이름>. 표가 없는 종류는 null 이고 아무것도 떨구지 않는다. */
    public String lootTable() { return "minecraft:entities/" + type.name().substring("minecraft:".length()); }

    protected void dropFromLootTable(Damage source, boolean byPlayer) {
        String table = deathLootTable != null ? deathLootTable : lootTable();
        if (table == null) return;
        Rider causing = damageSourceEntity() instanceof Rider r ? r : null;
        Rider direct = pendingDirect != null ? pendingDirect : pendingDirectId == -2 ? null : causing;
        for (ItemStack s : level.entityDrops(table, lootEntity(), x(), y(), z(),
                LootEntities.source(source.type(), causing, direct), byPlayer ? lastHurtByPlayer : null, deathLootTableSeed)) spawnAtLocation(s);
    }

    protected void dropCustomDeathLoot(Damage source, boolean byPlayer) {}

    /** TODO(장비 드롭): 손·방어구 칸의 드롭 확률. */
    protected void dropEquipment() {}

    /** 경험치: 마지막으로 플레이어에게 맞았고 mob loot 규칙이 켜져 있으면 구슬로 낸다. */
    protected void dropExperience() {
        if (!wasExperienceConsumed() && experienceDropAllowed()) {
            ExperienceOrb.award(level, x(), y(), z(), getExperienceReward(), ExperienceOrb.ENTITY_DEATH, ExperienceOrb.uuidOf(damageSourceEntity()), uuid());   // Paper: 까닭·원인(죽인 엔티티)·출처(자기)
        }
    }

    private boolean experienceDropAllowed() {
        return isAlwaysExperienceDropper() || lastHurtByPlayerTime > 0 && shouldDropExperience() && level.gameRule("doMobLoot");
    }

    /** skipDropExperience: 스컬크 촉매가 경험치를 가져갔다. */
    private boolean skipDropExperience;

    public void skipDropExperience() { skipDropExperience = true; }

    public boolean wasExperienceConsumed() { return skipDropExperience; }

    /** getExperienceReward(level, killer) — 촉매 리스너용(난수를 쓸 수 있다). */
    public final int experienceReward() { return getExperienceReward(); }

    public final boolean dropsExperience() { return shouldDropExperience(); }

    protected boolean isAlwaysExperienceDropper() { return false; }

    /** LivingEntity.shouldDropExperience: 아기는 경험치(촉매 전하 포함)를 주지 않는다. */
    protected boolean shouldDropExperience() { return !isBaby(); }

    /** getExperienceReward: 종류별 기본 경험치. */
    protected int getExperienceReward() { return 0; }

    /** spawnAtLocation(stack): 몸 위치에 아이템 엔티티(줍기 지연 10). */
    public ItemEntity spawnAtLocation(ItemStack stack) { return spawnAtLocation(stack, 0.0F); }

    /** spawnAtLocation(stack, yOffset): 몸 위치 + yOffset 에 아이템 엔티티. */
    public ItemEntity spawnAtLocation(ItemStack stack, float yOffset) {
        if (stack.isEmpty()) return null;
        var ie = new ItemEntity(level, level.nextEntityId(), x(), y() + yOffset, z(), stack);
        ie.setDefaultPickUpDelay();
        if (deathCapture != null) {   // 사망 이벤트 앞: 만들기만 하고(난수는 지금 굴린다) 넣기는 이벤트 뒤에
            deathCapture.add(ie);
            return ie;
        }
        return dropItemEntity(ie);
    }

    /** 전리품 조건이 보는 이 엔티티. */
    public org.domi.furnace.server.loot.LootEntity lootEntity() { return LootEntities.of(this); }

    protected void tickDeath() {
        deathTime++;
        if (deathTime >= 20 && !isRemoved()) {
            broadcastEntityEvent((byte) 60);   // 사라질 때의 흰 연기
            remove(RemovalReason.KILLED, org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DEATH);
        }
    }

    /** LivingEntity.remove: 죽음·버림이면 효과마다 onMobRemoved(돌풍·거미줄·슬라임)를 부르고 효과를 비운 뒤(triggerOnDeathMobEffects) 뺀다. */
    @Override
    public void remove(RemovalReason reason, org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause cause) {
        if (reason == RemovalReason.KILLED || reason == RemovalReason.DISCARDED) triggerOnDeathMobEffects(reason);
        super.remove(reason, cause);
    }

    protected void triggerOnDeathMobEffects(RemovalReason reason) {
        if (activeEffects.isEmpty()) return;
        var t = org.domi.furnace.server.effect.MobEffectTriggers.Target.of(this);
        for (var e : java.util.List.copyOf(activeEffects.values())) org.domi.furnace.server.effect.MobEffectTriggers.onMobRemoved(t, e.effect(), e.amplifier(), reason);
        // Paper: removeAllEffects(DEATH) 로 효과마다 EntityPotionEffectEvent(CLEARED)를 낸 뒤 취소와 상관없이 비운다. 알림·속성 정리는
        // 바닐라처럼 하지 않는다(사라지는 엔티티라 보이지 않는다 — 노트 2026-12-04-entity-potion-event)
        if (level.gameEvents().wantsPotionEffect()) {
            for (var e : java.util.List.copyOf(activeEffects.values())) firePotion(e, null, EntityPotionEffectEvent.Cause.DEATH, EntityPotionEffectEvent.Action.CLEARED);
        }
        activeEffects.clear();
    }

    /** LivingEntity.calculateFallDamage(btn.e(FF)I): 맨 앞에서 #fall_damage_immune 종류는 0. */
    protected int calculateFallDamage(double distance, float multiplier) {
        if (typeInTag("minecraft:fall_damage_immune")) return 0;
        return (int) Math.ceil((distance - attributeValue(Attribute.SAFE_FALL_DISTANCE)) * multiplier * attributeValue(Attribute.FALL_DAMAGE_MULTIPLIER));
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, Damage source) {
        boolean flag = super.causeFallDamage(distance, multiplier, source);   // 승객에게도
        int dmg = calculateFallDamage(distance, multiplier);
        if (dmg > 0) {
            hurt(source, dmg);
            return true;
        }
        return flag;
    }

    /**
     * 플러그인이 끈 밀림(CraftBukkit LivingEntity.collides — Bukkit setCollidable). 저장되지 않는다. 바닐라 엔티티는 늘 true.
     * 소유 region 스레드에서만 바꾼다.
     */
    public boolean collides = true;

    /** 밀림 예외 목록(CraftBukkit LivingEntity.collidableExemptions). 비어 있으면 null. 바꿀 때 새 목록으로 갈아 끼운다. 저장되지 않는다. */
    private volatile java.util.Set<java.util.UUID> collisionExemptions;

    public java.util.Set<java.util.UUID> collisionExemptions() {
        var s = collisionExemptions;
        return s == null ? java.util.Set.of() : s;
    }

    /** 목록에 넣거나 뺀다. 바뀌었으면 true. */
    public synchronized boolean setCollisionExempt(java.util.UUID other, boolean exempt) {
        var now = new java.util.HashSet<>(collisionExemptions());
        if (!(exempt ? now.add(other) : now.remove(other))) return false;
        collisionExemptions = now.isEmpty() ? null : java.util.Set.copyOf(now);
        return true;
    }

    @Override
    public final boolean collisionExempt(Rider other) {
        var s = collisionExemptions;
        return s != null && s.contains(other.uuid());
    }

    /** LivingEntity.isPushable: 살아 있고 관전자가 아니며 사다리 등에 매달리지 않았다(+ CraftBukkit collides). */
    @Override
    public boolean isPushable() {
        return isAlive() && !isSpectator() && (!onClimbable() || level.game().bool(org.domi.furnace.server.config.game.GameKeys.CLIMBING_CRAMMING_FIX)) && collides;
    }

    // ------------------------------------------------------------------ 틱

    @Override
    public void baseTick() {
        oAttackAnim = attackAnim;
        int oldAir = getAirSupply();
        LocationEffects.tick(level, locationHost);
        super.baseTick();
        if (fireImmune()) clearFire();   // 바닐라 LivingEntity.baseTick: 불에 안 타는 생물은 불이 남지 않는다
        if (isAlive()) {
            if (isInWall()) hurt(new Damage("in_wall", false, false, false), 1.0F);
            if (isEyeInWater() && !B.is(level.getBlockState(new org.domi.furnace.server.block.Pos((int) Math.floor(x()), (int) Math.floor(eyeY()), (int) Math.floor(z()))), "minecraft:bubble_column")) {
                boolean drowns = !canBreatheUnderwater() && !hasWaterBreathing(this);
                if (drowns) {
                    setAirSupply(decreaseAirSupply(getAirSupply()));
                    if (getAirSupply() == -20) {
                        setAirSupply(0);
                        broadcastEntityEvent((byte) 67);   // 익사 거품
                        hurt(new Damage("drown", false, false, false), 2.0F);
                    }
                } else if (getAirSupply() < maxAirSupplyNow()) {   // 1.21.4: 숨을 쉴 수 있으면 물속에서도 차오른다
                    setAirSupply(increaseAirSupply(getAirSupply()));
                }
                // 바닐라 btn.aw 오프셋 487~512: 눈이 물에 잠긴 승객은 탈것이 dismounts_underwater(말·돼지·거미 등)면 내린다
                Entity v = vehicleEntity();   // 플레이어 종류는 이 태그에 없다
                if (v != null && v.dismountsUnderwaterEntry()) dismount(this, org.domi.furnace.api.event.entity.DismountReason.UNDERWATER);
            } else if (getAirSupply() < maxAirSupplyNow()) {
                setAirSupply(increaseAirSupply(getAirSupply()));
            }
            org.domi.furnace.server.block.Pos at = blockPosition();
            if (!at.equals(lastPos)) {
                lastPos = at;
                onChangedBlock();
            }
        }
        if (isDeadOrDying() && !isRemoved()) tickDeath();
        if (invulnerableTime > 0) invulnerableTime--;
        if (hurtTime > 0) hurtTime--;
        resolveSavedAttackers();
        if (lastHurtByPlayerTime > 0) lastHurtByPlayerTime--;
        else lastHurtByPlayer = null;
        if (lastHurtMob != null && !lastHurtMob.isAlive()) lastHurtMob = null;
        if (lastHurtByMob != null) {
            if (!lastHurtByMob.isAlive()) setLastHurtByMob(null);
            else if (tickCount - lastHurtByMobTimestamp > 100) setLastHurtByMob(null);
        }
        tickEffects();   // btn.aw 오프셋 765(eo): 무적 시간·사망 틱·마지막으로 때린 쪽 기록 뒤 — 효과 피해가 줄어든 무적 시간을 본다
        yBodyRotO = yBodyRot;
        yHeadRotO = yHeadRot;
    }

    /** 바닐라 lastPos: 지난번 위치 효과를 돌린 블록 칸. */
    private org.domi.furnace.server.block.Pos lastPos;
    /** 위치에 따라 켜지는 마법 부여의 상태(바닐라 activeLocationDependentEnchantments). region 스레드 전용. */
    private final LocationEffects locationEffects = new LocationEffects();
    private final LocationEffects.Host locationHost = new LocationHost();

    /** onChangedBlock: 블록 칸이 바뀌었거나 떨어진 뒤 땅에 닿았다. */
    protected void onChangedBlock() { locationEffects.run(level, locationHost); }

    /** 켜져 있는 효과의 비트(LocationEffects.active). */
    public int activeLocationEffects(String enchantment) { return locationEffects.active(locationHost, enchantment); }

    /** 켜진 효과(LocationEffects.describe) — 호환 계층의 activeLocationDependentEnchantments. */
    public java.util.List<String> activeLocationEffects() { return locationEffects.describe(locationHost); }

    private final class LocationHost implements LocationEffects.Host {
        @Override public Targetable self() { return LivingEntity.this; }
        @Override public Rider rider() { return LivingEntity.this; }
        @Override public ItemStack boots() { return getItemBySlot(EquipmentSlot.FEET); }
        @Override public boolean isPassenger() { return LivingEntity.this.isPassenger(); }
        @Override public boolean isFlying() { return isFallFlyingFlag(); }
        @Override public boolean onGround() { return LivingEntity.this.onGround(); }
        @Override public boolean onSoulBlock() { return B.isTag(level.getBlockState(getBlockPosBelowThatAffectsMyMovement()), "minecraft:soul_speed_blocks"); }

        @Override
        public boolean hasModifier(Attribute attr, String id) {
            var inst = attributes().get(attr);
            return inst != null && inst.hasModifier(id);
        }

        @Override
        public void addModifier(Attribute attr, org.domi.furnace.server.attribute.AttributeModifier modifier) {
            var inst = attributes().get(attr);
            if (inst != null) inst.addOrReplaceTransientModifier(modifier);
        }

        @Override
        public void removeModifier(Attribute attr, String id) {
            var inst = attributes().get(attr);
            if (inst != null) inst.removeModifier(id);
        }

        /** Entity.getKnownMovement: 플레이어가 조종하면 그 플레이어의 움직임. */
        @Override
        public double[] knownMovement() {
            return getControllingPassenger() instanceof Player p && isAlive() ? p.knownMovement() : new double[]{vx(), vy(), vz()};
        }

        @Override public int tickCount() { return tickCount; }
        @Override public org.domi.furnace.server.block.RandomSource random() { return random; }
        @Override public boolean isSilent() { return LivingEntity.this.isSilent(); }
        @Override public String soundSource() { return LivingEntity.this.soundSource(); }
    }

    /** LivingEntity.isInvulnerableTo: 마법 부여가 막는 피해(차가운 걸음 부츠의 마그마 블록·모닥불)도. */
    @Override
    public boolean isInvulnerableTo(Damage source) {
        return super.isInvulnerableTo(source) || EnchantEffects.immuneToDamage(getItemBySlot(EquipmentSlot.FEET), source.type());
    }

    public int removeArrowTime;

    /** 몸에 박힌 화살 수(DATA_ARROW_COUNT). */
    public int getArrowCount() { return (Integer) entityData.get(DATA_ARROW_COUNT); }

    /** 값만 바꾼다(이벤트 없음). */
    public void setArrowCount(int n) { entityData.set(DATA_ARROW_COUNT, n); }

    /** CraftBukkit setArrowCount(int, boolean): ArrowBodyCountChangeEvent 뒤에 바꾼다. */
    public void changeArrowCount(int n) {
        Integer now = level.gameEvents().arrowCountChange(this, getArrowCount(), n, false);
        if (now != null) setArrowCount(now);
    }

    /** 다음 벌침이 빠질 때까지 남은 틱(바닐라 removeStingerTime). */
    public int removeStingerTime;

    /** 몸에 박힌 벌침 수(DATA_STINGER_COUNT). */
    public int getStingerCount() { return (Integer) entityData.get(DATA_STINGER_COUNT); }

    public void setStingerCount(int n) { entityData.set(DATA_STINGER_COUNT, n); }

    /** LivingEntity.tick: 박힌 화살이 있으면 20 × (30 − 수) 틱마다 하나씩 빠진다. */
    private void tickArrowCount() {
        int n = getArrowCount();
        if (n > 0) {
            if (removeArrowTime <= 0) removeArrowTime = 20 * (30 - n);
            if (--removeArrowTime <= 0) changeArrowCount(n - 1);
        }
        int stingers = getStingerCount();
        if (stingers > 0) {
            if (removeStingerTime <= 0) removeStingerTime = 20 * (30 - stingers);
            if (--removeStingerTime <= 0) setStingerCount(stingers - 1);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (isRemoved()) return;
        updateUsingItem();
        updateSwimAmount();
        updateSwingTime();
        tickArrowCount();
        detectEquipmentUpdates();
        if (combatTracker != null && tickCount % 20 == 0) recheckCombat();
        if (isSleeping() && !checkBedExists()) stopSleeping();
        if (!isRemoved()) aiStep();
        double dx = x() - xo, dz = z() - zo;
        float f = (float) (dx * dx + dz * dz);
        float body = yBodyRot;
        if (f > 0.0025000002F) {
            float dir = (float) (Mth.atan2(dz, dx) * (double) (180.0F / (float) Math.PI)) - 90.0F;
            float diff = Math.abs(Mth.wrapDegrees(yRot()) - dir);
            body = 95.0F < diff && diff < 265.0F ? dir - 180.0F : dir;
        }
        if (attackAnim > 0.0F) body = yRot();
        tickHeadTurn(body);
        while (yRot() - yRotO < -180.0F) yRotO -= 360.0F;
        while (yRot() - yRotO >= 180.0F) yRotO += 360.0F;
        while (yBodyRot - yBodyRotO < -180.0F) yBodyRotO -= 360.0F;
        while (yBodyRot - yBodyRotO >= 180.0F) yBodyRotO += 360.0F;
        while (xRot() - xRotO < -180.0F) xRotO -= 360.0F;
        while (xRot() - xRotO >= 180.0F) xRotO += 360.0F;
        while (yHeadRot - yHeadRotO < -180.0F) yHeadRotO -= 360.0F;
        while (yHeadRot - yHeadRotO >= 180.0F) yHeadRotO += 360.0F;
        fallFlyTicks = isFallFlyingFlag() ? fallFlyTicks + 1 : 0;
        refreshDirtyAttributes();
        if (isSleeping()) setXRot(0.0F);
        var wp = level == null ? null : level.waypoints();
        if (wp != null) org.domi.furnace.server.world.waypoint.WaypointReports.living(wp, this);
    }

    /** 마지막으로 상태를 알린 위치 표시 관리자(월드마다). null 이면 아직. */
    public org.domi.furnace.server.world.waypoint.Waypoints waypoints;
    private volatile org.domi.furnace.server.world.waypoint.WaypointIcon waypointIcon = org.domi.furnace.server.world.waypoint.WaypointIcon.DEFAULT;

    public org.domi.furnace.server.world.waypoint.WaypointIcon waypointIcon() { return waypointIcon; }

    @Override
    public void waypointIcon(org.domi.furnace.server.world.waypoint.WaypointIcon icon) { this.waypointIcon = icon; }

    /** LivingEntity.refreshDirtyAttributes → onAttributeUpdated: 최대 체력이 바뀌어 체력이 넘치면 깎는다. (흡수 상한은 흡수 미구현) */
    protected void refreshDirtyAttributes() {
        for (Attribute a : attributes().takeToUpdate()) onAttributeUpdated(a);
    }

    protected void onAttributeUpdated(Attribute a) {
        if (a == Attribute.MAX_HEALTH) {
            float max = maxHealth();
            if (health() > max) setHealth(max);
        } else if (a == Attribute.MAX_ABSORPTION) {
            float max = (float) attributeValue(Attribute.MAX_ABSORPTION);
            if (absorptionAmount > max) setAbsorptionAmount(max);
        }
    }

    /** tickHeadTurn: 몸통 방향이 시선에서 최대 50도(Mob 은 maxBodyYRotDiff) 넘게 벌어지지 않게 끌어온다. */
    protected void tickHeadTurn(float targetBody) {
        float d = Mth.wrapDegrees(targetBody - yBodyRot);
        yBodyRot += d * 0.3F;
        float d2 = Mth.wrapDegrees(yRot() - yBodyRot);
        float max = 50.0F;
        if (Math.abs(d2) > max) yBodyRot += d2 - Math.signum(d2) * max;
    }

    /** LivingEntity.aiStep(vanilla m_) 의 서버 쪽: 작은 속도 지우기 → AI → 점프 → 이동. */
    protected void aiStep() {
        if (noJumpDelay > 0) noJumpDelay--;
        if (!isEffectiveAi()) setDeltaMovement(vx() * 0.98, vy() * 0.98, vz() * 0.98);   // 바닐라: AI 가 없으면 밀린 속도가 매 틱 줄어든다
        double vx = vx(), vy = vy(), vz = vz();
        if (Math.abs(vx) < 0.003) vx = 0.0;
        if (Math.abs(vy) < 0.003) vy = 0.0;
        if (Math.abs(vz) < 0.003) vz = 0.0;
        setDeltaMovement(vx, vy, vz);
        if (isImmobile()) {
            jumping = false;
            xxa = 0.0F;
            zza = 0.0F;
        } else if (isEffectiveAi()) {
            serverAiStep();
        }
        if (jumping && isAffectedByFluidsEntry()) {
            double d3 = isInLava() ? fluidHeight(false) : fluidHeight(true);
            boolean inWater = isInWater() && d3 > 0.0;
            double d4 = getFluidJumpThreshold();
            if (!inWater || onGround() && !(d3 > d4)) {
                if (!isInLava() || onGround() && !(d3 > d4)) {
                    if ((onGround() || inWater && d3 <= d4) && noJumpDelay == 0) {
                        if (level.gameEvents().entityJump(this)) {   // Paper EntityJumpEvent
                            jumpFromGround();
                            noJumpDelay = 10;
                        } else {
                            jumping = false;
                        }
                    }
                } else {
                    jumpInLiquid(true);
                }
            } else {
                jumpInLiquid(false);
            }
        } else {
            noJumpDelay = 0;
        }
        xxa *= 0.98F;
        zza *= 0.98F;
        if (isFallFlyingFlag()) updateFallFlying();
        // btn.m_ 오프셋 591~611: 슬로 폴링·부양 효과는 매 틱 낙하 거리를 지운다(생물 전체 — 플레이어는 PlayerVitals 쪽)
        if (hasEffect(org.domi.furnace.server.effect.MobEffect.SLOW_FALLING) || hasEffect(org.domi.furnace.server.effect.MobEffect.LEVITATION)) resetFallDistance();
        if (getControllingPassenger() instanceof Player p && isAlive()) travelRidden(p);
        else travel(xxa, yya, zza);   // btn.a(exc): isControlledByLocalInstance(→ isEffectiveAi = !NoAI)가 아니면 움직이지 않는다 — NoAI 몹은 떨어지지도 밀리지도 않는다
        applyEffectsFromBlocks();
        calculateEntityAnimation(this instanceof FlyingAnimal);
        tickFreezing();
        pushEntities();
        if (isSensitiveToWater() && isInWaterRainOrBubble()) hurt(new Damage("drown", false, false, false), 1.0F);
        if (level != null && level.gameEvents().listensEntityMove()) fireMove();
    }

    /** updateFallFlying: 낙하 거리를 줄이고, 더 활강할 수 없으면 깃발을 끈다. 10틱마다 활강 게임 이벤트, 20틱마다 활강 장비 하나가 닳는다. */
    private void updateFallFlying() {
        checkSlowFallDistance();
        if (!canGlide()) {
            if (level.gameEvents().entityToggleGlide(this, false)) setFallFlyingFlag(false);   // Paper EntityToggleGlideEvent
            return;
        }
        int t = fallFlyTicks + 1;
        if (t % 10 != 0) return;
        if (t / 10 % 2 == 0) {
            EquipmentSlot slot = ElytraFlight.randomGliderSlot(this::getItemBySlot, random);
            EnchantEffects.damageEquipment(level, this, slot, getItemBySlot(slot), 1, org.domi.furnace.api.event.entity.ItemDamageCause.ELYTRA_GLIDE, null);
        }
        gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.ELYTRA_GLIDE);
    }

    /** canGlide: 공중이고 타고 있지 않고 부양이 없으며 활강할 수 있는 장비를 입었다. */
    private boolean canGlide() {
        return !onGround() && !isPassenger() && !hasEffect(org.domi.furnace.server.effect.MobEffect.LEVITATION) && ElytraFlight.wearsGlider(this::getItemBySlot);
    }

    /** Paper EntityMoveEvent: 이 틱에 자리나 방향이 바뀌었으면. 취소면 틱 시작의 자리로, 바꿨으면 그 자리로(absMoveTo). */
    private void fireMove() {
        if (tracker == null || xo == x() && yo == y() && zo == z() && yRotO == yRot() && xRotO == xRot()) return;
        var to = level.gameEvents().entityMove(this, xo, yo, zo, yRotO, xRotO);
        if (to == null) return;
        setPos(to.x(), to.y(), to.z());
        setYRot(to.yaw() % 360.0F);
        setXRot(Math.clamp(to.pitch(), -90.0F, 90.0F) % 360.0F);
        xo = x();
        yo = y();
        zo = z();
        yRotO = yRot();
        xRotO = xRot();
    }

    /** 바닐라 SPEED_MODIFIER_POWDER_SNOW_ID: 얼어 있는 만큼 이동 속도를 깎는 수정자(transient — 저장하지 않는다). */
    public static final String POWDER_SNOW_SPEED_MODIFIER = "minecraft:powder_snow";

    /**
     * LivingEntity.aiStep 의 "freezing" 구간(btn.m_ 오프셋 678~807, travel 바로 뒤): 죽어 가지 않으면 가루눈 밖이거나 얼 수 없을 때 ticksFrozen
     * = max(0, −2)(늘리는 것은 칸 순회의 FREEZE). 얼음 속도 수정자를 지우고 다시 단다. 40틱마다 완전히 얼었고 얼 수 있으면 freeze 1 피해.
     */
    protected void tickFreezing() {
        if (!isDeadOrDying() && !freezeLocked) {   // Paper: 잠근 언 틱
            int i = getTicksFrozen();
            if (!isInPowderSnow() || !canFreeze()) setTicksFrozen(Math.max(0, i - 2));
        }
        removeFrost();
        tryAddFrost();
        if (tickCount % 40 == 0 && isFullyFrozen() && canFreeze()) hurt(FREEZE, 1.0F);
    }

    private static final Damage FREEZE = Damage.of(DamageType.byKey("freeze"));

    /** removeFrost(btn.dY): 이동 속도에 얼음 수정자가 있으면 뗀다. */
    protected void removeFrost() {
        var inst = attributes().get(Attribute.MOVEMENT_SPEED);
        if (inst != null) inst.materialize().removeModifier(POWDER_SNOW_SPEED_MODIFIER);   // 매 틱 getAttribute — 그래서 모든 생물이 이동 속도를 저장·전송한다
    }

    /** tryAddFrost(btn.dZ): 발밑(0.2 아래) 칸이 공기가 아니고 얼음 틱이 있으면 −0.05 × 언 비율(더하기)을 단다. */
    protected void tryAddFrost() {
        if (B.isAir(level.getBlockState(getOnPosLegacy()))) return;
        if (getTicksFrozen() <= 0) return;
        var inst = attributes().get(Attribute.MOVEMENT_SPEED);
        if (inst == null) return;
        float f = -0.05F * getPercentFrozen();
        inst.addOrReplaceTransientModifier(new org.domi.furnace.server.attribute.AttributeModifier(POWDER_SNOW_SPEED_MODIFIER, f, org.domi.furnace.server.attribute.AttributeModifier.ADD_VALUE));
    }

    /** LivingEntity.canFreeze(btn.dC): 관전자가 아니고, 머리·몸통·다리·발·몸(BODY) 칸에 #freeze_immune_wearables 를 하나도 입지 않았으며 종류가 면역이 아니다. */
    @Override
    public boolean canFreeze() {
        if (isSpectator()) return false;
        for (EquipmentSlot slot : FREEZE_ARMOR_SLOTS) {
            if (org.domi.furnace.server.item.ItemTags.is(getItemBySlot(slot), "minecraft:freeze_immune_wearables")) return false;
        }
        return super.canFreeze();
    }

    static final EquipmentSlot[] FREEZE_ARMOR_SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.BODY};

    /** MobEffectUtil.hasWaterBreathing(bsa.c): 물숨쉬기 또는 전도체의 힘. */
    public static boolean hasWaterBreathing(LivingEntity e) {
        return e.hasEffect(org.domi.furnace.server.effect.MobEffect.WATER_BREATHING) || e.hasEffect(org.domi.furnace.server.effect.MobEffect.CONDUIT_POWER);
    }

    /**
     * LivingEntity.pushEntities(서버): 몸통에 걸친 밀 수 있는 엔티티를 모아, maxEntityCramming 이 켜져 있고 수가 넘치면
     * 1/4 확률(nextInt(4))로 탈것에 안 탄 것 수를 세어 넘치면 cramming 6 피해, 그리고 후보마다 후보.push(나).
     * 난수는 목록이 비지 않고 규칙 > 0 이고 크기 > 규칙-1 일 때만 부른다.
     */
    protected void pushEntities() {
        if (level == null) return;
        // Paper "Don't run entity collision code if not needed"(collisions.skip-unpushable, 기본 켬 — T122-1): 밀 수 없으면 밀기·cramming 없음.
        // (같은 패치의 팀 NEVER·"cramming 과 상한 둘 다 0 이하" 조건은 바닐라에서도 결과가 같아 따로 두지 않는다.)
        if (!isPushable() && level.game().handles().skipUnpushableCollisions()) return;
        var s = level.pushScratch;
        s.collect(level, this, boundingBox());
        int n = s.size();
        if (n == 0) {
            s.clear();   // 다음 밀기가 없으면 사라진 나를 계속 쥔다
            return;
        }
        int rule = level.gameRuleInt("maxEntityCramming");
        if (rule > 0 && n > rule - 1 && random.nextInt(4) == 0) {
            if (s.countNonPassengers() > rule - 1) hurt(Damage.CRAMMING, 6.0F);
        }
        int max = level.game().handles().maxEntityCollisions();   // T-122: Paper 기본 8, -1 = 바닐라
        if (max < 0) s.pushAllBy(this);
        else s.pushCappedBy(this, max);
        s.clear();
    }

    /** LivingEntity.doPush(entity): 후보.push(나). 철 골렘·워든이 덮어쓴다. */
    protected void doPush(Entity e) { e.push(this); }

    /** doPush(플레이어) = player.push(나) — 플레이어 쪽 속도는 클라이언트 권위라 내 몫만 받는다. */
    protected void doPush(Player p) { pushByPlayer(p); }

    // ------------------------------------------------------------------ 장비

    private final java.util.EnumMap<EquipmentSlot, ItemStack> lastEquipmentItems = new java.util.EnumMap<>(EquipmentSlot.class);

    /** getItemBySlot: 종류별 장비 칸(기본: 없음). */
    public ItemStack getItemBySlot(EquipmentSlot slot) { return ItemStack.EMPTY; }

    /** setItemSlot: 칸을 다른 스택으로 바꾼다 — 바닐라처럼 onEquipItem(장착 소리·equip/unequip)을 부른다(몹·갑옷 거치대). */
    public void setItemSlot(EquipmentSlot slot, ItemStack stack) {}

    /**
     * 제자리 수정: 바닐라가 칸의 스택을 그 자리에서 고치는 곳(내구도 깎기·부서짐, 쇠뇌 장전·발사, 토템 하나 쓰기, 마법 부여)을 Furnace 는
     * 불변 ItemStack 때문에 새 스택으로 바꿔 넣는다. 그 경우는 이것을 써서 onEquipItem 을 부르지 않는다.
     */
    public void updateItemSlot(EquipmentSlot slot, ItemStack stack) {}

    /**
     * LivingEntity.onEquipItem(slot, old, new): 둘 다 비었거나 같은 아이템·컴포넌트이거나 첫 틱이면 없음. 관전자가 아니면,
     * 조용하지 않고 새 것이 이 칸에 입는 장착 아이템이면 그 장착 소리(엔티티 난수 씨앗), doesEmitEquipEvent 면 장착 아이템이면 equip, 아니면 unequip.
     */
    public void onEquipItem(EquipmentSlot slot, ItemStack oldItem, ItemStack newItem) {
        if (newItem.isEmpty() && oldItem.isEmpty() || org.domi.furnace.server.menu.Stacks.isSameItemSameComponents(oldItem, newItem) || firstTick) return;
        if (level == null || isSpectator()) return;
        var equip = org.domi.furnace.server.item.Equippable.of(newItem);
        if (!isSilent() && equip != null && equip.slot() == slot) {
            level.playSeededSound(null, x(), y(), z(), getEquipSound(slot, newItem, equip), soundSource(),
                    1.0F, 1.0F, random.nextLong());
        }
        if (doesEmitEquipEvent(slot)) {
            gameEvent(equip != null ? org.domi.furnace.server.world.gameevent.GameEvent.EQUIP : org.domi.furnace.server.world.gameevent.GameEvent.UNEQUIP);
        }
    }

    /** getEquipSound: 기본은 아이템의 장착 소리. 안장을 얹는 동물이 덮는다. */
    protected String getEquipSound(EquipmentSlot slot, ItemStack stack, org.domi.furnace.server.item.Equippable equip) { return equip.equipSound(); }

    /** canUseSlot: 기본은 모든 칸. */
    public boolean canUseSlot(EquipmentSlot slot) { return true; }

    /** isEquippableInSlot: 장착 아이템이 아니면 주 손만, 장착 아이템이면 그 칸이고 쓸 수 있고 입어도 되는 종류여야 한다. */
    public final boolean isEquippableInSlot(ItemStack stack, EquipmentSlot slot) {
        var eq = org.domi.furnace.server.item.Equippable.of(stack);
        if (eq == null) return slot == EquipmentSlot.MAINHAND && canUseSlot(slot);
        return slot == eq.slot() && canUseSlot(slot) && eq.canBeEquippedBy(type().name());
    }

    /** doesEmitEquipEvent: 몹·거치대는 모든 칸(플레이어만 방어구 칸 — ConnectionHandler 쪽). */
    protected boolean doesEmitEquipEvent(EquipmentSlot slot) { return true; }

    public ItemStack getMainHandItem() { return getItemBySlot(EquipmentSlot.MAINHAND); }

    private static boolean sameStack(ItemStack a, ItemStack b) { return a.itemId() == b.itemId() && a.count() == b.count() && a.patch().equals(b.patch()) || a.isEmpty() && b.isEmpty(); }

    /**
     * detectEquipmentUpdates → collectEquipmentChanges: 바뀐 칸의 속성 수정자(방어·공격력 …)를 갈아 끼우고 장비 패킷을 보낸다.
     * 수정자 id 가 같은 것은 먼저 지우고 다시 단다(transient).
     */
    protected void detectEquipmentUpdates() {
        java.util.List<org.domi.furnace.server.net.protocol.play.SetEquipment.Entry> changes = null;
        java.util.List<ItemStack> removed = null;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack cur = getItemBySlot(slot);
            ItemStack last = lastEquipmentItems.getOrDefault(slot, ItemStack.EMPTY);
            if (sameStack(cur, last)) continue;
            if (changes == null) changes = new java.util.ArrayList<>();
            changes.add(new org.domi.furnace.server.net.protocol.play.SetEquipment.Entry(slot, cur));
            if (removed == null) removed = new java.util.ArrayList<>();
            removed.add(last);
            lastEquipmentItems.put(slot, cur);
            if (last.isEmpty()) continue;
            for (var e : org.domi.furnace.server.item.ItemTools.attributeEntries(last)) {
                if (!org.domi.furnace.server.item.ItemTools.slotGroupMatches(e.slot(), slot.slotName())) continue;
                Attribute a = Attribute.byName(e.type());
                var inst = a == null ? null : attributes().get(a);
                if (inst != null) inst.removeModifier(e.id());
            }
            // ItemStack.forEachModifier 의 인챈트 속성 효과(화염 보호의 burning_time 등) — 몹 장비에도 걸린다
            EnchantAttributes.forEachModifier(last, slot, (a, m) -> {
                var inst = attributes().get(a);
                if (inst != null) inst.removeModifier(m.id());
            });
            if (slot == EquipmentSlot.FEET) locationEffects.stop(locationHost, last);
        }
        if (changes == null) return;
        // 바뀐 칸의 옛 수정자를 모두 지운 뒤에 새것을 단다(두 칸이 같은 id 를 쓰면 섞어서 할 때와 결과가 다르다)
        for (int i = 0; i < changes.size(); i++) {
            EquipmentSlot slot = changes.get(i).slot();
            ItemStack cur = changes.get(i).stack();
            if (cur.isEmpty() || org.domi.furnace.server.item.ItemTools.isBroken(cur)) continue;   // 다 닳은 아이템은 아무것도 주지 않는다
            for (var e : org.domi.furnace.server.item.ItemTools.attributeEntries(cur)) {
                if (!org.domi.furnace.server.item.ItemTools.slotGroupMatches(e.slot(), slot.slotName())) continue;
                Attribute a = Attribute.byName(e.type());
                var inst = a == null ? null : attributes().get(a);
                if (inst != null) {
                    inst.removeModifier(e.id());
                    inst.addOrReplaceTransientModifier(new org.domi.furnace.server.attribute.AttributeModifier(e.id(), e.amount(),
                            org.domi.furnace.server.attribute.AttributeModifier.operationOf(e.operation())));
                }
            }
            EnchantAttributes.forEachModifier(cur, slot, (a, m) -> {
                var inst = attributes().get(a);
                if (inst != null) inst.addOrReplaceTransientModifier(m);
            });
            if (slot == EquipmentSlot.FEET) locationEffects.run(level, locationHost);
        }
        if (level != null && level.gameEvents().wantsEquipmentChanged()) {
            var slots = new java.util.ArrayList<EquipmentSlot>(changes.size());
            var news = new java.util.ArrayList<ItemStack>(changes.size());
            for (var c : changes) {
                slots.add(c.slot());
                news.add(c.stack());
            }
            level.gameEvents().equipmentChanged(this, slots, java.util.List.copyOf(removed), news);
        }
        if (takeHandSwap(changes, removed)) broadcastEntityEvent(HAND_SWAP_EVENT);
        if (!changes.isEmpty() && tracker != null) tracker.broadcast(new org.domi.furnace.server.net.protocol.play.SetEquipment(id(),
                changes));
    }

    /** 두 손이 서로 바뀌었을 뿐이라는 엔티티 이벤트 — 클라이언트가 두 손을 맞바꾼다. */
    static final byte HAND_SWAP_EVENT = 55;

    /** handleHandSwap: 두 손이 서로의 옛 아이템으로 바뀌었으면 두 칸을 목록에서 빼고 참(장비 패킷 대신 이벤트를 보낸다). lasts 는 changes 와 같은 순서의 옛 아이템. */
    static boolean takeHandSwap(java.util.List<org.domi.furnace.server.net.protocol.play.SetEquipment.Entry> changes, java.util.List<ItemStack> lasts) {
        int main = -1, off = -1;
        for (int i = 0; i < changes.size(); i++) {
            if (changes.get(i).slot() == EquipmentSlot.MAINHAND) main = i;
            else if (changes.get(i).slot() == EquipmentSlot.OFFHAND) off = i;
        }
        if (main < 0 || off < 0 || !sameStack(changes.get(main).stack(), lasts.get(off)) || !sameStack(changes.get(off).stack(), lasts.get(main))) return false;
        changes.removeIf(c -> c.slot() == EquipmentSlot.MAINHAND || c.slot() == EquipmentSlot.OFFHAND);
        return true;
    }

    /** LivingEntity.igniteForTicks: 태우는 시간 속성(burning_time)을 곱해 올림한다(불 보호 인챈트가 줄인다). */
    @Override
    public void igniteForTicks(int ticks) { super.igniteForTicks((int) Math.ceil(ticks * attributeValue(Attribute.BURNING_TIME))); }

    // ------------------------------------------------------------------ 휘두르기

    protected boolean swinging;

    public boolean isSwinging() { return swinging; }
    protected int swingTime;
    protected int swingingArm;

    /** 바닐라 swingingArm(0 주 손, 1 보조 손). */
    public int swingingArmIndex() { return swingingArm; }
    public float attackAnim;

    /** LivingEntity.setSprinting: 달리는 동안 이동 속도 30% 수정자를 단다. */
    @Override
    public void setSprinting(boolean v) {
        super.setSprinting(v);
        var speed = attributes().get(Attribute.MOVEMENT_SPEED);
        if (speed == null) return;
        if (speed.getModifier(PlayerAttributes.SPRINT.id()) != null) speed.removeModifier(PlayerAttributes.SPRINT.id());
        if (v) speed.addOrReplaceTransientModifier(PlayerAttributes.SPRINT);
    }

    /** 바닐라 oAttackAnim(지난 틱의 휘두름)·swimAmount(헤엄 자세로 기우는 정도 0~1)·fallFlyTicks. 서버 계산에는 안 쓰이고 플러그인이 읽는다. */
    public float oAttackAnim, swimAmount, swimAmountO;
    public int fallFlyTicks;

    /** 바닐라 updateSwimAmount: 헤엄 자세면 틱마다 0.09 씩 1 까지, 아니면 0 까지. */
    private void updateSwimAmount() {
        swimAmountO = swimAmount;
        swimAmount = getPose() == POSE_SWIMMING ? Math.min(1.0F, swimAmount + 0.09F) : Math.max(0.0F, swimAmount - 0.09F);
    }

    /** 호환 계층(바닐라 lastHand·Armor·BodyItemStack 의 한 칸): 마지막으로 알린 장비. */
    public ItemStack lastEquipment(EquipmentSlot slot) { return lastEquipmentItems.getOrDefault(slot, ItemStack.EMPTY); }

    public void lastEquipment(EquipmentSlot slot, ItemStack value) { lastEquipmentItems.put(slot, value); }

    /** getCurrentSwingDuration: 성급함·전달체 힘이면 6−(1+증폭), 채굴 피로면 6+(1+증폭)×2, 아니면 6. */
    protected int getCurrentSwingDuration() {
        var haste = activeEffects.get(org.domi.furnace.server.effect.MobEffect.HASTE);
        var conduit = activeEffects.get(org.domi.furnace.server.effect.MobEffect.CONDUIT_POWER);
        if (haste != null || conduit != null) {
            int amp = Math.max(haste != null ? haste.amplifier() : 0, conduit != null ? conduit.amplifier() : 0);
            return 6 - (1 + amp);
        }
        var fatigue = activeEffects.get(org.domi.furnace.server.effect.MobEffect.MINING_FATIGUE);
        return fatigue != null ? 6 + (1 + fatigue.amplifier()) * 2 : 6;
    }

    public void swing(int hand) {
        if (!swinging || swingTime >= getCurrentSwingDuration() / 2 || swingTime < 0) {
            swingTime = -1;
            swinging = true;
            swingingArm = hand;
            if (tracker != null) tracker.broadcast(new org.domi.furnace.server.net.protocol.play.Animate(id(), hand == 0 ? 0 : 3));
        }
    }

    /** 바닐라 CombatTracker.recordDamage(source, amount). */
    public void recordCombat(org.domi.furnace.server.entity.damage.DamageSource s, float amount) {
        getCombatTracker().recordDamage(s.type(), amount, currentFallLocation(), (float) fallDistance, tickCount, health() > 0.0F,
                org.domi.furnace.server.entity.damage.DamageSource.nameOf(s.causing()), org.domi.furnace.server.entity.damage.DamageSource.nameOf(s.direct()),
                org.domi.furnace.server.entity.damage.DamageSource.mainHandOf(s.causing()));
    }

    /** 바닐라 CombatTracker.getDeathMessage. */
    public org.domi.furnace.api.text.Text combatDeathMessage() {
        return getCombatTracker().getDeathMessage(displayName(), getKillCredit() == null ? null : getKillCredit().displayName());
    }

    /** 바닐라 CombatTracker.recheckStatus. */
    public void recheckCombat() { getCombatTracker().recheckStatus(tickCount, isAlive()); }

    protected void updateSwingTime() {
        int duration = getCurrentSwingDuration();
        if (swinging) {
            swingTime++;
            if (swingTime >= duration) {
                swingTime = 0;
                swinging = false;
            }
        } else {
            swingTime = 0;
        }
        attackAnim = (float) swingTime / duration;
    }

    /** 새 AI 한 걸음(Mob 이 목표·제어를 돌린다). */
    protected void serverAiStep() {}

    @Override
    public void moveTo(double nx, double ny, double nz, float yr, float xr) {
        super.moveTo(nx, ny, nz, yr, xr);
        yBodyRot = yHeadRot = yRot();
        yBodyRotO = yHeadRotO = yRot();
    }

    public boolean isImmobile() { return isDeadOrDying(); }

    // ------------------------------------------------------------------ 잠자기(바닐라 LivingEntity.startSleeping/stopSleeping)

    public java.util.Optional<org.domi.furnace.server.block.Pos> getSleepingPos() {
        int[] p = (int[]) entityData.get(DATA_SLEEPING_POS);
        return p == null ? java.util.Optional.empty() : java.util.Optional.of(new org.domi.furnace.server.block.Pos(p[0], p[1], p[2]));
    }

    public void setSleepingPos(org.domi.furnace.server.block.Pos p) { entityData.set(DATA_SLEEPING_POS, new int[] {p.x(), p.y(), p.z()}); }

    public void clearSleepingPos() { entityData.set(DATA_SLEEPING_POS, null); }

    public boolean isSleeping() { return getSleepingPos().isPresent(); }

    /** startSleeping: 타고 있으면 내리고, 침대를 점유 상태로, 자는 자세, 침대 위(0.5, 0.6875, 0.5)로 옮기고 멈춘다. */
    public void startSleeping(org.domi.furnace.server.block.Pos pos) {
        if (isPassenger()) dismount(this, org.domi.furnace.api.event.entity.DismountReason.SLEEP);
        int st = level.getBlockState(pos);
        if (B.isTag(st, "minecraft:beds")) level.setBlock(pos, B.prop("occupied").with(st, true), 3, 512);
        setPose(POSE_SLEEPING);
        setPos(pos.x() + 0.5, pos.y() + 0.6875, pos.z() + 0.5);
        setSleepingPos(pos);
        setDeltaMovement(0.0, 0.0, 0.0);
        hasImpulse = true;
    }

    /** stopSleeping: 침대 점유를 풀고 일어설 자리(BedBlock.findStandUpPosition, 없으면 침대 위 칸)로 옮겨 침대를 바라본다. */
    public void stopSleeping() {
        getSleepingPos().ifPresent(pos -> {
            int st = level.getBlockState(pos);
            if (B.isTag(st, "minecraft:beds")) {
                int facing = org.domi.furnace.server.block.Dir.byName(B.prop("facing").valueName(st));
                level.setBlock(pos, B.prop("occupied").with(st, false), 3, 512);
                Vec3 v = DismountHelper.bedStandUpPosition(this, pos, facing, yRot());
                if (v == null) v = new Vec3(pos.x() + 0.5, pos.y() + 1 + 0.1, pos.z() + 0.5);
                double dx = pos.x() + 0.5 - v.x(), dy = pos.y() - v.y(), dz = pos.z() + 0.5 - v.z();
                double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (len < 1.0E-4) dx = dz = 0.0;
                else {
                    dx /= len;
                    dz /= len;
                }
                float yr = (float) Mth.wrapDegrees((float) (Mth.atan2(dz, dx) * (double) (180.0F / (float) Math.PI) - 90.0));
                setPos(v.x(), v.y(), v.z());
                setYRot(yr);
                setXRot(0.0F);
            }
        });
        setPose(POSE_STANDING);
        setPos(x(), y(), z());
        clearSleepingPos();
    }

    /** checkBedExists: 자는 자리가 아직 침대인가. */
    protected boolean checkBedExists() { return getSleepingPos().map(p -> B.isTag(level.getBlockState(p), "minecraft:beds")).orElse(false); }

    protected boolean isAffectedByFluids() { return true; }

    /** 바닐라가 {@code isAffectedByFluids()} 를 묻는 자리(이동의 유체 처리·유체 속 점프)의 입구: 플러그인 하위 클래스가 재정의했으면 그것(T-237). */
    protected final boolean isAffectedByFluidsEntry() {
        var o = overrides;
        return o != null && o.has(EntityHooks.AFFECTED_BY_FLUIDS) ? o.isAffectedByFluids() : isAffectedByFluids();
    }

    @Override
    public Object defaultCall(int hook, java.util.List<Object> args) {
        if (hook == EntityHooks.AFFECTED_BY_FLUIDS) {
            noArgs(hook, args);
            return isAffectedByFluids();
        }
        return super.defaultCall(hook, args);
    }

    /** getBlockJumpFactor: 칸 → 1.0 이면 아래 칸의 점프 계수. */
    protected float getBlockJumpFactor() {
        float f = org.domi.furnace.server.block.BlockInfo.get().jumpFactor(org.domi.furnace.server.block.B.block(level.getBlockState(blockPosition())));
        return (double) f == 1.0 ? org.domi.furnace.server.block.BlockInfo.get().jumpFactor(org.domi.furnace.server.block.B.block(level.getBlockState(getBlockPosBelowThatAffectsMyMovement()))) : f;
    }

    protected float getJumpPower() { return getJumpPower(1.0F); }

    protected float getJumpPower(float multiplier) { return (float) attributeValue(Attribute.JUMP_STRENGTH) * multiplier * getBlockJumpFactor() + getJumpBoostPower(); }

    public boolean isJumping() { return jumping; }

    @Override
    public void virtualCall(String method) {
        switch (method) {
            case "aiStep" -> aiStep();
            case "jumpFromGround" -> jumpFromGround();
            case "tickEffects" -> tickEffects();
            default -> super.virtualCall(method);
        }
    }

    public void jumpFromGround() {
        float power = getJumpPower();
        if (power <= 1.0E-5F) return;
        setDeltaMovement(vx(), Math.max(power, vy()), vz());
        hasImpulse = true;
    }

    /**
     * LivingEntity.travel(input): 유체·활강·땅과 공중 이동. 계산은 플레이어와 같이 쓴다.
     */
    protected void travel(float inX, float inY, float inZ) {
        if (isControlledByLocalInstance()) org.domi.furnace.server.entity.motion.Travel.travel(motionBody, inX, inY, inZ);   // 몹·플레이어 공용(설계 player-server-velocity 1단계)
    }

    /** 바닐라 LivingEntity.walkAnimation: 걷기 애니메이션 상태(서버에서는 calculateEntityAnimation 만 갱신한다). */
    public final WalkAnimationState walkAnimation = new WalkAnimationState();

    /** calculateEntityAnimation(flying): 이동과 블록 효과 뒤에 aiStep 이 부른다. 지난 틱 이후 움직인 거리(날면 y 포함)로 걷기 애니메이션을 갱신한다. */
    public void calculateEntityAnimation(boolean flying) {
        double dx = x() - xo;
        double dy = flying ? y() - yo : 0.0;
        double dz = z() - zo;
        float moved = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (!isPassenger() && isAlive()) updateWalkAnimation(moved);
        else walkAnimation.stop();
    }

    /** updateWalkAnimation(distance): 기본은 min(거리×4, 1) 쪽으로 0.4. 낙타·개구리가 덮는다. */
    protected void updateWalkAnimation(float distance) {
        walkAnimation.update(Math.min(distance * 4.0F, 1.0F), 0.4F, isBaby() ? 3.0F : 1.0F);
    }

    /** 호환 계층(NMS shim)이 부르는 공개 입구 — 서버 몹의 {@link #updateWalkAnimation}. */
    public final void updateWalkAnimationPublic(float distance) { updateWalkAnimation(distance); }

    /** {@link org.domi.furnace.server.entity.motion.MotionBody} 로 보는 이 몸 — 공용 travel 이 protected 상태도 읽도록 안쪽 클래스로 둔다. */
    private final org.domi.furnace.server.entity.motion.MotionBody motionBody = new org.domi.furnace.server.entity.motion.MotionBody() {
        @Override public ChunkLevel level() { return level; }
        @Override public double y() { return LivingEntity.this.y(); }
        @Override public float yRot() { return LivingEntity.this.yRot(); }
        @Override public float xRot() { return LivingEntity.this.xRot(); }
        @Override public double vx() { return LivingEntity.this.vx(); }
        @Override public double vy() { return LivingEntity.this.vy(); }
        @Override public double vz() { return LivingEntity.this.vz(); }
        @Override public void setDeltaMovement(double x, double y, double z) { LivingEntity.this.setDeltaMovement(x, y, z); }
        @Override public void addDeltaMovement(double x, double y, double z) { LivingEntity.this.addDeltaMovement(x, y, z); }
        @Override public void moveSelf(double dx, double dy, double dz) { move(MOVER_SELF, dx, dy, dz); }
        @Override public boolean onGround() { return LivingEntity.this.onGround(); }
        @Override public boolean horizontalCollision() { return horizontalCollision; }
        @Override public boolean jumping() { return jumping; }
        @Override public float speed() { return speed; }
        @Override public boolean isSprinting() { return LivingEntity.this.isSprinting(); }
        @Override public boolean isInWater() { return LivingEntity.this.isInWater(); }
        @Override public boolean isInLava() { return LivingEntity.this.isInLava(); }
        @Override public boolean isAffectedByFluids() { return LivingEntity.this.isAffectedByFluidsEntry(); }
        @Override public boolean canStandOnFluidHere() { return LivingEntity.this instanceof Mob m && m.canStandOnFluid(level.getFluidState(blockPosition())); }
        @Override public double fluidHeight(boolean water) { return LivingEntity.this.fluidHeight(water); }
        @Override public double getFluidJumpThreshold() { return LivingEntity.this.getFluidJumpThreshold(); }
        @Override public float getWaterSlowDown() { return LivingEntity.this.getWaterSlowDown(); }
        @Override public double attributeValue(Attribute a) { return LivingEntity.this.attributeValue(a); }
        @Override public boolean hasEffect(org.domi.furnace.server.effect.MobEffect e) { return LivingEntity.this.hasEffect(e); }
        @Override public org.domi.furnace.server.effect.MobEffectInstance getEffect(org.domi.furnace.server.effect.MobEffect e) { return LivingEntity.this.getEffect(e); }
        @Override public boolean isNoGravity() { return LivingEntity.this.isNoGravity(); }
        @Override public boolean isFallFlying() { return isFallFlyingFlag(); }
        @Override public void stopFallFlying() { setFallFlyingFlag(false); }
        @Override public boolean isFlyingAnimal() { return LivingEntity.this instanceof FlyingAnimal; }
        @Override public void hitWallFallFlying(float damage) {
            playSound(fallSounds()[(int) damage > 4 ? 1 : 0], 1.0F, 1.0F);
            hurt(Damage.of(DamageType.byKey("fly_into_wall")), damage);
        }
        @Override public boolean shouldDiscardFriction() { return LivingEntity.this.shouldDiscardFriction(); }
        @Override public boolean suppressSlidingDownLadder() { return false; }   // "this instanceof Player" 갈래 — 몹은 아니다
        @Override public boolean inWalkablePowderSnow() {
            return wasInPowderSnow() && org.domi.furnace.server.block.types.PowderSnowBlock.canEntityWalkOnPowderSnow(LivingEntity.this);
        }
        @Override public boolean onClimbable() { return LivingEntity.this.onClimbable(); }
        @Override public void resetFallDistance() { LivingEntity.this.resetFallDistance(); }
        @Override public org.domi.furnace.server.block.Pos getBlockPosBelowThatAffectsMyMovement() { return LivingEntity.this.getBlockPosBelowThatAffectsMyMovement(); }
        @Override public boolean isFree(double dx, double dy, double dz) {
            AABB bb = boundingBox().move(dx, dy, dz);
            return level.noCollision(LivingEntity.this, bb) && !level.containsAnyLiquid(bb);
        }
    };

    /** LivingEntity.getJumpBoostPower: 점프 강화 효과 0.1 × (레벨+1). */
    public float getJumpBoostPower() {
        var e = getEffect(org.domi.furnace.server.effect.MobEffect.JUMP_BOOST);
        return e == null ? 0.0F : 0.1F * (e.amplifier() + 1.0F);
    }

    static final String[] FRICTION_NAMES = {"NOT_SET", "FALSE", "TRUE"};

    private boolean discardFriction;

    /** Paper Frictional.frictionState(0 NOT_SET, 1 FALSE, 2 TRUE) — 저장 키 Paper.FrictionState. */
    public int frictionState;

    /** Paper: !frictionState.toBooleanOrElse(!discardFriction). */
    public boolean shouldDiscardFriction() { return frictionState == 0 ? discardFriction : frictionState == 1; }

    public void setDiscardFriction(boolean v) { discardFriction = v; }

    protected float getWaterSlowDown() { return 0.8F; }

    public boolean canBreatheUnderwater() { return type.is("minecraft:can_breathe_under_water"); }

    protected int decreaseAirSupply(int air) {
        var bonus = attributes().get(Attribute.OXYGEN_BONUS);
        if (bonus != null) bonus.materialize();   // 바닐라 getAttribute(OXYGEN_BONUS)
        return air - 1;
    }

    protected int increaseAirSupply(int air) { return Math.min(air + 4, maxAirSupplyNow()); }

    /** Entity.isInWall: 눈 높이 칸이 질식시키는 블록 안이다. */
    public boolean isInWall() {
        if (noPhysics) return false;
        return isInWall(level, x(), eyeY(), z(), bbWidth());
    }

    /**
     * Entity.isInWall 의 블록 검사: 눈 위치 둘레 폭×0.8, 높이 1e-6 상자가 질식 블록(공기 아님·isSuffocating)의 충돌 모양과 겹친다.
     * 플레이어(엔티티 계층 밖)도 같은 식을 쓴다. noPhysics(관전자) 검사는 호출자가 한다.
     */
    public static boolean isInWall(ChunkLevel level, double ex, double ey, double ez, float width) {
        float f = width * 0.8F;
        double x0 = ex - f / 2.0, x1 = ex + f / 2.0, y0 = ey - 5.0E-7, y1 = ey + 5.0E-7, z0 = ez - f / 2.0, z1 = ez + f / 2.0;
        for (int bx = (int) Math.floor(x0); bx <= (int) Math.floor(x1); bx++) {
            for (int by = (int) Math.floor(y0); by <= (int) Math.floor(y1); by++) {
                for (int bz = (int) Math.floor(z0); bz <= (int) Math.floor(z1); bz++) {
                    int st = level.getBlockState(new org.domi.furnace.server.block.Pos(bx, by, bz));
                    if (!B.isAir(st) && org.domi.furnace.server.block.BlockInfo.get().suffocating(st)
                            && org.domi.furnace.server.block.BlockInfo.get().collisionShape(st).move(bx, by, bz).intersects(x0, y0, z0, x1, y1, z1)) return true;
                }
            }
        }
        return false;
    }

    /** LivingEntity.randomTeleport(x, y, z, particleEffects): 발밑이 단단한 곳까지 내려가 몸이 들어가는지 보고 옮긴다. 실패하면 제자리. */
    public boolean randomTeleport(double nx, double ny, double nz, boolean particleEffects) {
        return Boolean.TRUE.equals(tryRandomTeleport(nx, ny, nz, particleEffects));
    }

    /** 위와 같고 EntityTeleportEvent 가 취소됐으면(도착을 비워도) null — 후렴과는 그때 더 시도하지 않는다(Paper Optional.empty). */
    public Boolean tryRandomTeleport(double nx, double ny, double nz, boolean particleEffects) {
        double ox = x(), oy = y(), oz = z();
        double d3 = ny;
        boolean ok = false;
        org.domi.furnace.server.block.Pos pos = new org.domi.furnace.server.block.Pos((int) Math.floor(nx), (int) Math.floor(ny), (int) Math.floor(nz));
        if (level.hasChunkAt(pos)) {
            boolean found = false;
            while (!found && pos.y() > level.minBuildHeight()) {
                org.domi.furnace.server.block.Pos below = pos.below();
                if (org.domi.furnace.server.block.BlockInfo.get().blocksMotion(level.getBlockState(below))) {
                    found = true;
                } else {
                    d3--;
                    pos = below;
                }
            }
            if (found) {
                setPos(nx, d3, nz);
                if (level.noCollision(this, boundingBox()) && !level.containsAnyLiquid(boundingBox())) ok = true;
                setPos(ox, oy, oz);   // Paper: 자리만 재 보고 되돌린 뒤 정말 옮길 때만 teleportTo(속도가 지워진다)
            }
        }
        if (!ok) return false;
        var to = level.gameEvents().entityTeleport(this, new org.domi.furnace.server.plugin.GameEvents.TeleportTarget(dimensionKey(), nx, d3, nz, yRot(), xRot()));
        if (to == null) return null;
        teleportTo(to.x(), to.y(), to.z());   // Paper: 자리만 쓴다(월드·시선은 버린다)
        if (particleEffects) broadcastEntityEvent((byte) 46);
        if (this instanceof PathfinderMob m) m.getNavigation().stop();
        return true;
    }

    /** 물·비에 피해를 받는 몹인가(LivingEntity.isSensitiveToWater): 엔더맨. */
    public boolean isSensitiveToWater() { return false; }

    /** LivingEntity.jumpInLiquid: 유체 안에서 점프하면 위로 0.04 만큼 밀어 올린다. */
    protected void jumpInLiquid(boolean lava) { setDeltaMovement(vx(), vy() + 0.04F, vz()); }

    public double getFluidJumpThreshold() { return dimEye < 0.4 ? 0.0 : 0.4; }

    // ---- 사다리 오르기(onClimbable)
    private org.domi.furnace.server.block.Pos lastClimbablePos;

    /** NMS shim(Paper {@code LivingEntity.lastClimbablePos})용 쓰기(읽기는 아래 접근자). 소유 region 스레드만. */
    public void lastClimbablePos(org.domi.furnace.server.block.Pos p) { this.lastClimbablePos = p; }

    /**
     * LivingEntity.onClimbable: 관전자가 아니고 사다리·덩굴 같은 #climbable 블록 안이거나,
     * 열린 다락문이고 바로 아래가 같은 방향 사다리다(trapdoorUsableAsLadder).
     */
    public boolean onClimbable() {
        if (isSpectator()) return false;
        int st = inBlockState();   // 바닐라 getInBlockState(틱·칸 바뀜마다 다시 읽는 캐시) — 밀기 후보마다 불려 블록 조회를 아낀다
        boolean climbable = org.domi.furnace.server.block.B.isTag(st, "minecraft:climbable");
        if (!climbable && !org.domi.furnace.server.block.types.TrapDoorBlock.isTrapDoor(st)) return false;
        org.domi.furnace.server.block.Pos pos = blockPosition();
        if (climbable || org.domi.furnace.server.block.types.TrapDoorBlock.usableAsLadder(st, level.getBlockState(pos.below()))) {
            lastClimbablePos = pos;
            return true;
        }
        return false;
    }

    /** LivingEntity.getLastClimbablePos: 마지막으로 매달렸던 칸(땅에 닿으면 지워진다), 없으면 null. */
    public org.domi.furnace.server.block.Pos lastClimbablePos() { return lastClimbablePos; }

    /**
     * FallLocation.getCurrentFallLocation: 마지막으로 매달렸던 칸이 있으면 그 칸의 <b>지금</b> 블록으로 이름을 정하고
     * (부서져 공기가 됐으면 other_climbable), 없고 물속이면 water, 아니면 null.
     */
    public String currentFallLocation() {
        if (lastClimbablePos != null) return fallLocationOf(level.getBlockState(lastClimbablePos));
        return isInWater() ? "water" : null;
    }

    /** FallLocation.blockToFallLocation: 사다리·다락문 → ladder, 덩굴 → vines, … 그 밖 → other_climbable. */
    public static String fallLocationOf(int state) {
        if (B.is(state, "minecraft:ladder") || B.isTag(state, "minecraft:trapdoors")) return "ladder";
        if (B.is(state, "minecraft:vine")) return "vines";
        if (B.is(state, "minecraft:weeping_vines") || B.is(state, "minecraft:weeping_vines_plant")) return "weeping_vines";
        if (B.is(state, "minecraft:twisting_vines") || B.is(state, "minecraft:twisting_vines_plant")) return "twisting_vines";
        if (B.is(state, "minecraft:scaffolding")) return "scaffolding";
        return "other_climbable";
    }

    /** LivingEntity.checkFallDamage: 땅에 닿으면 착지 블록 입자(onChangedBlock 은 아직 없다), 끝에서 lastClimbablePos 를 지운다. */
    @Override
    protected void checkFallDamage(double dy, boolean ground, int state, org.domi.furnace.server.block.Pos pos) {
        // 바닐라: 이번 이동으로 물에 들어왔으면 여기서 한 번 더 물살에 밀린다(다음 baseTick 보다 앞).
        if (!isInWater()) updateInWaterStateAndDoWaterCurrentPushing();
        if (ground && fallDistance > 0.0) {
            onChangedBlock();
            LandingParticles.spawn(level, x(), y(), z(), blockPosition(), pos, state, fallDistance, attributeValue(Attribute.SAFE_FALL_DISTANCE));
        }
        super.checkFallDamage(dy, ground, state, pos);
        if (ground) lastClimbablePos = null;
    }

    protected boolean isSuppressingSlidingDownLadder() { return isShiftKeyDown(); }

    /** Entity.moveRelative(speed, input): 입력을 바라보는 방향으로 돌려 속도에 더한다(길이가 1을 넘으면 정규화). */
    public void moveRelative(float speed, float ix, float iy, float iz) {
        org.domi.furnace.server.entity.motion.Travel.moveRelative(motionBody, speed, ix, iy, iz);
    }

    // ------------------------------------------------------------------ 저장

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        if (frictionState != 0) tag.putString("Paper.FrictionState", FRICTION_NAMES[frictionState]);
        tag.putFloat("Health", health());
        tag.putShort("HurtTime", (short) hurtTime);
        tag.putInt("HurtByTimestamp", hurtByTimestamp);
        tag.putShort("DeathTime", (short) deathTime);
        tag.putFloat("AbsorptionAmount", absorptionAmount);
        tag.putList("attributes", attributes().save());   // transient 수정자(얼음·장비 …)는 AttributeMap 이 뺀다
        tag.putCompound("Brain", emptyBrain());   // 바닐라는 모든 생물이 Brain 을 적는다(기억 없는 것은 빈 memories). Mob 이 기억이 있으면 덮어쓴다
        if (!activeEffects.isEmpty()) {
            var list = new org.domi.furnace.server.net.io.nbt.NbtList(org.domi.furnace.server.net.io.nbt.NbtIo.TAG_COMPOUND);
            for (var e : activeEffects.values()) list.add(e.save());
            tag.putList("active_effects", list);
        }
        tag.putBoolean("FallFlying", isFallFlyingFlag());
        java.util.UUID byPlayer = lastHurtByPlayer != null ? lastHurtByPlayer.uuid() : savedHurtByPlayer;
        if (byPlayer != null) {
            tag.putIntArray("last_hurt_by_player", uuidToInts(byPlayer));
            tag.putInt("last_hurt_by_player_memory_time", lastHurtByPlayerTime);
        }
        java.util.UUID byMob = lastHurtByMob instanceof Rider r ? r.uuid() : savedHurtByMob;
        if (byMob != null) {
            tag.putIntArray("last_hurt_by_mob", uuidToInts(byMob));
            tag.putInt("ticks_since_last_hurt_by_mob", tickCount - lastHurtByMobTimestamp);
        }
        waypointIcon.save(tag);
        getSleepingPos().ifPresent(p -> {
            tag.putIntArray("sleeping_pos", new int[]{p.x(), p.y(), p.z()});
        });
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        // 바닐라: internalSetAbsorptionAmount(자르지 않고 그대로)
        absorptionAmount = tag.getFloat("AbsorptionAmount");
        waypointIcon = org.domi.furnace.server.world.waypoint.WaypointIcon.load(tag);
        attributes().load(tag.tags().get("attributes") instanceof org.domi.furnace.server.net.io.nbt.NbtList l ? l : null);
        if (tag.tags().get("active_effects") instanceof org.domi.furnace.server.net.io.nbt.NbtList effects) {
            for (Object o : effects.items()) {
                if (o instanceof NbtCompound c) {
                    var e = org.domi.furnace.server.effect.MobEffectInstance.load(c);
                    if (e != null) activeEffects.put(e.effect(), e);
                }
            }
        }
        if (tag.tags().get("Team") instanceof String teamName && level != null && level.scoreboard() != null) {
            // 바닐라: 팀이 없으면 경고만 남기고 넘어간다
            var board = level.scoreboard();
            var team = board.getPlayerTeam(teamName);
            if (team != null) board.addPlayerToTeam(uuid.toString(), team);
        }
        if (tag.contains("Paper.FrictionState")) {
            frictionState = java.util.Arrays.asList(FRICTION_NAMES).indexOf(tag.getString("Paper.FrictionState"));
            if (frictionState < 0) frictionState = 0;   // Paper: valueOf 실패는 경고만 남기고 그대로
        }
        if (tag.contains("Health")) setHealth(tag.getFloat("Health"));
        hurtTime = tag.getShort("HurtTime");
        hurtByTimestamp = tag.getIntOr0("HurtByTimestamp");
        if (tag.getBoolean("FallFlying")) setFallFlyingFlag(true);
        deathTime = tag.getShort("DeathTime");
        if (tag.contains("Health")) setHealth(tag.getFloat("Health"));
        lastHurtByPlayer = null;
        lastHurtByMob = null;
        savedHurtByPlayer = tag.tags().get("last_hurt_by_player") instanceof int[] u && u.length == 4 ? uuidFromInts(u) : null;
        lastHurtByPlayerTime = tag.getIntOr0("last_hurt_by_player_memory_time");
        savedHurtByMob = tag.tags().get("last_hurt_by_mob") instanceof int[] u && u.length == 4 ? uuidFromInts(u) : null;
        lastHurtByMobTimestamp = tag.getIntOr0("ticks_since_last_hurt_by_mob") + tickCount;
        if (tag.tags().get("sleeping_pos") instanceof int[] at && at.length == 3) {
            var p = new org.domi.furnace.server.block.Pos(at[0], at[1], at[2]);
            setSleepingPos(p);
            setPose(POSE_SLEEPING);
            if (!firstTick) setPos(p.x() + 0.5, p.y() + 0.6875, p.z() + 0.5);
        }
    }
}
