package net.minecraft.world.damagesource;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * 피해의 출처(Paper 1.21.4 DamageSource 와 같은 필드·규칙). 형식 손잡이 + 원인 엔티티(causing, 책임자) + 직접 엔티티(direct, 실제로 맞힌 것) + 명시 위치,
 * 그리고 Paper 가 더한 이벤트용 표시(knownCause·critical, 이벤트 가해 블록·엔티티, 원인 블록 상태). 값 객체라 아무 스레드에서 만들고 읽어도 된다.
 * sweep·melting·poison·directBlock·customEventDamager 는 호환 계층 손 코드가 쓰는 1.21.3 이름이며 위 필드에 그대로 얹혀 있다.
 * 엔티티·아이템 쪽을 읽는 {@code getWeaponItem}·{@code getLocalizedDeathMessage} 는 아직 손 구현이 없다(껍데기가 던진다).
 */
public class DamageSource {

    private final Holder<DamageType> type;
    private final Entity causingEntity;
    private final Entity directEntity;
    private final Vec3 damageSourcePosition;
    // Paper 이벤트용 표시
    private org.bukkit.event.entity.EntityDamageEvent.DamageCause knownCause;
    private Entity eventEntityDamager;
    private org.bukkit.block.Block eventBlockDamager;
    private org.bukkit.block.BlockState fromBlockSnapshot;
    private boolean critical;
    // Furnace: 서버 피해 걸개가 만든 출처의 원래 서버 값(T-237 — 같은 출처로 super.hurt 하면 그대로 쓴다)
    private Object furnaceOrigin;

    public DamageSource(Holder<DamageType> type, Entity directEntity, Entity causingEntity, Vec3 position) {
        this.type = type;
        this.causingEntity = causingEntity;
        this.directEntity = directEntity;
        this.damageSourcePosition = position;
    }

    public DamageSource(Holder<DamageType> type, Entity directEntity, Entity causingEntity) {
        this(type, directEntity, causingEntity, null);
    }

    public DamageSource(Holder<DamageType> type, Vec3 position) {
        this(type, null, null, position);
    }

    public DamageSource(Holder<DamageType> type, Entity entity) {
        this(type, entity, entity);
    }

    public DamageSource(Holder<DamageType> type) {
        this(type, null, null, null);
    }

    public DamageSource knownCause(org.bukkit.event.entity.EntityDamageEvent.DamageCause cause) {
        DamageSource copy = copy();
        copy.knownCause = cause;
        return copy;
    }

    public org.bukkit.event.entity.EntityDamageEvent.DamageCause knownCause() { return knownCause; }

    public Entity eventEntityDamager() { return eventEntityDamager; }

    public DamageSource eventEntityDamager(Entity entity) {
        if (directEntity != null) throw new IllegalStateException("Cannot set an event damager when a direct entity is already set (report a bug to Paper)");
        DamageSource copy = copy();
        copy.eventEntityDamager = entity;
        return copy;
    }

    public org.bukkit.block.Block eventBlockDamager() { return eventBlockDamager; }

    public DamageSource eventBlockDamager(net.minecraft.world.level.LevelAccessor level, net.minecraft.core.BlockPos pos) {
        if (pos == null) return this;
        DamageSource copy = copy();
        copy.eventBlockDamager = org.bukkit.craftbukkit.block.CraftBlock.at(level, pos);
        return copy;
    }

    public org.bukkit.block.BlockState causingBlockSnapshot() { return fromBlockSnapshot; }

    public DamageSource causingBlockSnapshot(org.bukkit.block.BlockState state) {
        if (eventBlockDamager != null) throw new IllegalStateException("Cannot set a block snapshot when an event block damager is already set (report a bug to Paper)");
        DamageSource copy = copy();
        copy.fromBlockSnapshot = state;
        return copy;
    }

    // 아래는 1.21.3 이름: 호환 계층 손 코드가 쓴다(1.21.4 에서는 knownCause 와 위 메서드로 바뀌었다).
    public DamageSource sweep() {
        this.knownCause = org.bukkit.event.entity.EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK;
        return this;
    }

    public boolean isSweep() { return knownCause == org.bukkit.event.entity.EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK; }

    public DamageSource melting() {
        this.knownCause = org.bukkit.event.entity.EntityDamageEvent.DamageCause.MELTING;
        return this;
    }

    public boolean isMelting() { return knownCause == org.bukkit.event.entity.EntityDamageEvent.DamageCause.MELTING; }

    public DamageSource poison() {
        this.knownCause = org.bukkit.event.entity.EntityDamageEvent.DamageCause.POISON;
        return this;
    }

    public boolean isPoison() { return knownCause == org.bukkit.event.entity.EntityDamageEvent.DamageCause.POISON; }

    public Entity getCustomEventDamager() { return eventEntityDamager != null ? eventEntityDamager : directEntity; }

    public DamageSource customEventDamager(Entity entity) { return eventEntityDamager(entity); }

    public org.bukkit.block.Block getDirectBlock() { return eventBlockDamager; }

    public DamageSource directBlock(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos) {
        if (pos == null || level == null) return this;
        return directBlock(org.bukkit.craftbukkit.block.CraftBlock.at(level, pos));
    }

    public DamageSource directBlock(org.bukkit.block.Block block) {
        if (block == null) return this;
        DamageSource copy = copy();
        copy.eventBlockDamager = block;
        return copy;
    }

    public org.bukkit.block.BlockState getDirectBlockState() { return fromBlockSnapshot; }

    public DamageSource directBlockState(org.bukkit.block.BlockState state) {
        if (state == null) return this;
        DamageSource copy = copy();
        copy.fromBlockSnapshot = state;
        return copy;
    }

    /** Paper 1.21.4 {@code copy}: 형식·엔티티·위치와 이벤트용 표시를 모두 옮긴다. */
    private DamageSource copy() {
        DamageSource copy = new DamageSource(type, directEntity, causingEntity, damageSourcePosition);
        copy.knownCause = knownCause;
        copy.eventEntityDamager = eventEntityDamager;
        copy.eventBlockDamager = eventBlockDamager;
        copy.fromBlockSnapshot = fromBlockSnapshot;
        copy.critical = critical;
        return copy;
    }

    @Override
    public String toString() { return "DamageSource (" + type().msgId() + ")"; }

    public float getFoodExhaustion() { return type().exhaustion(); }

    public boolean isDirect() { return causingEntity == directEntity; }

    public Entity getDirectEntity() { return directEntity; }

    public Entity getEntity() { return causingEntity; }

    public String getMsgId() { return type().msgId(); }

    public boolean scalesWithDifficulty() {
        return switch (type().scaling()) {
            case NEVER -> false;
            case WHEN_CAUSED_BY_LIVING_NON_PLAYER -> causingEntity instanceof LivingEntity && !(causingEntity instanceof Player);
            case ALWAYS -> true;
        };
    }

    public boolean isCreativePlayer() {
        // 호환 계층의 Player 는 늘 ServerPlayer 다(능력치는 그 shim 에 있다)
        return getEntity() instanceof net.minecraft.server.level.ServerPlayer p && p.getAbilities().instabuild;
    }

    public Vec3 getSourcePosition() {
        if (damageSourcePosition != null) return damageSourcePosition;
        return directEntity != null ? directEntity.position() : null;
    }

    public Vec3 sourcePositionRaw() { return damageSourcePosition; }

    public boolean is(TagKey<DamageType> tag) { return type.is(tag); }

    public boolean is(ResourceKey<DamageType> key) { return type.is(key); }

    public DamageType type() { return type.value(); }

    public Holder<DamageType> typeHolder() { return type; }

    /** 호환 모듈 전용: 서버 피해 걸개가 만든 출처면 원래 서버 값, 아니면 null. */
    public Object furnaceOrigin() { return furnaceOrigin; }

    /** 호환 모듈 전용: 서버 피해 걸개가 만든 출처에 원래 서버 값을 단다. */
    public DamageSource furnaceOrigin(Object origin) {
        this.furnaceOrigin = origin;
        return this;
    }

    public boolean isCritical() { return critical; }

    /** Paper 1.21.4: 복사본에 싣는다. */
    public DamageSource critical() { return copy().critical(true); }

    public DamageSource critical(boolean critical) {
        this.critical = critical;
        return this;
    }
}
