package net.minecraft.world.damagesource;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * 피해의 출처(Paper 1.20.1 DamageSource 와 같은 필드·규칙). 형식 손잡이 + 원인 엔티티(causing, 책임자) + 직접 엔티티(direct, 실제로 맞힌 것) + 명시 위치,
 * 그리고 Paper 가 더한 이벤트용 표시(sweep·melting·poison·critical, 직접 블록, 이벤트 가해자). 값 객체라 아무 스레드에서 만들고 읽어도 된다.
 * 엔티티·아이템 쪽을 읽는 {@code getLocalizedDeathMessage} 는 아직 손 구현이 없다(껍데기가 던진다).
 */
public class DamageSource {

    private final Holder<DamageType> type;
    private final Entity causingEntity;
    private final Entity directEntity;
    private final Vec3 damageSourcePosition;
    // Paper 이벤트용 표시
    private org.bukkit.block.Block directBlock;
    public org.bukkit.block.BlockState explodedBlockState;   // Paper: 터진 침대·정박기의 상태
    private boolean sweep = false;
    private boolean melting = false;
    private boolean poison = false;
    private Entity customEventDamager = null;
    private boolean critical;
    // Furnace: 서버 피해 걸개가 만든 출처의 원래 서버 값(T-237 — 같은 출처로 super.hurt 하면 그대로 쓴다)
    private Object furnaceOrigin;

    private DamageSource(Holder<DamageType> type, Entity directEntity, Entity causingEntity, Vec3 position) {
        this.type = type;
        this.causingEntity = causingEntity;
        this.directEntity = directEntity;
        this.damageSourcePosition = position;
    }

    /** 호환 모듈 전용: 엔티티와 명시 위치를 함께 든 서버 출처. */
    public static DamageSource furnaceOf(Holder<DamageType> type, Entity directEntity, Entity causingEntity, Vec3 position) {
        return new DamageSource(type, directEntity, causingEntity, position);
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

    public DamageSource sweep() {
        this.sweep = true;
        return this;
    }

    public boolean isSweep() { return sweep; }

    public DamageSource melting() {
        this.melting = true;
        return this;
    }

    public boolean isMelting() { return melting; }

    public DamageSource poison() {
        this.poison = true;
        return this;
    }

    public boolean isPoison() { return poison; }

    /**
     * 호환 모듈 전용: 이벤트에 때린 것으로 적을 엔티티. 1.20.1 의 Paper 는 출처가 아니라 {@code CraftEventFactory.entityDamage} 로 넘기므로, 출처에 없으면
     * 플러그인이 그 칸에 넣은 것을 본다.
     */
    public Entity furnaceEventDamager() {
        if (customEventDamager != null) return customEventDamager;
        return directEntity != null ? directEntity : org.bukkit.craftbukkit.event.CraftEventFactory.entityDamage;
    }

    /** 호환 모듈 전용: 서버가 아는 때린 엔티티를 실은 사본(직접 엔티티가 있는 출처에는 못 싣는다). */
    public DamageSource furnaceWithEventDamager(Entity entity) {
        if (directEntity != null) throw new IllegalStateException("the source already has a direct entity");
        DamageSource copy = cloneInstance();
        copy.customEventDamager = entity;
        return copy;
    }

    /** 호환 모듈 전용: 피해를 준 블록. 출처에 없으면 플러그인이 {@code CraftEventFactory.blockDamage} 에 넣은 것. */
    public org.bukkit.block.Block furnaceDirectBlock() { return directBlock != null ? directBlock : org.bukkit.craftbukkit.event.CraftEventFactory.blockDamage; }

    public DamageSource furnaceWithDirectBlock(org.bukkit.block.Block block) {
        if (block == null) return this;
        DamageSource copy = cloneInstance();
        copy.directBlock = block;
        return copy;
    }

    /** Paper: 형식·엔티티·위치와 직접 블록·sweep·poison·melting 만 옮긴다(critical·이벤트 가해자는 옮기지 않는다). */
    private DamageSource cloneInstance() {
        DamageSource copy = new DamageSource(type, directEntity, causingEntity, damageSourcePosition);
        copy.directBlock = directBlock;
        copy.explodedBlockState = explodedBlockState;
        copy.sweep = isSweep();
        copy.poison = isPoison();
        copy.melting = isMelting();
        return copy;
    }

    @Override
    public String toString() { return "DamageSource (" + type().msgId() + ")"; }

    public float getFoodExhaustion() { return type().exhaustion(); }

    public boolean isIndirect() { return causingEntity != directEntity; }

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

    public DamageSource critical() { return critical(true); }

    public DamageSource critical(boolean critical) {
        this.critical = critical;
        return this;
    }
}
