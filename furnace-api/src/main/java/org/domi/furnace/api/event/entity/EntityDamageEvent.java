// 엔티티가 피해를 받기 직전에 맞는 엔티티를 가진 region 스레드에서 불린다. 취소하면 피해를 받지 않는다.
// damage 는 방어력과 인챈트를 적용하기 전의 원본 피해다. 생물이면 단계 값(얼음·투구·방패·방어력·저항·마법·흡수, Paper DamageModifier)도 있고
// 체력에서 빠지는 값은 그 합(finalDamage)이다 — Paper 1.21.1 과 같다. setDamage 는 Paper 처럼 각 단계를 식이 낸 차이만큼 옮긴다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class EntityDamageEvent extends EntityEvent implements Cancellable, org.domi.furnace.api.event.cause.Caused {

    private final String cause;
    private float damage;
    private boolean cancelled;
    private org.domi.furnace.api.event.cause.CauseChain causeChain = org.domi.furnace.api.event.cause.CauseChain.NONE;
    private Entity directEntity;
    private Entity causingEntity;
    private DamagePreview preview;
    /** 생물 피해의 단계 값 일곱 칸(DamagePreview 칸 순서), 아니면 null. BASE 칸이 damage 다. 서버가 준 배열을 그대로 고친다. */
    private double[] modifiers;
    private String damagerWorld;
    private org.domi.furnace.api.world.Location damageLocation;
    private org.domi.furnace.api.world.BlockPos damagerBlock;
    private org.domi.furnace.api.world.BlockPos damagerStatePos;
    private org.domi.furnace.api.world.BlockData damagerState;
    private Entity customDamager;
    private int flags;
    private java.util.function.Supplier<org.domi.furnace.api.item.ItemStack> weaponSource;
    private org.domi.furnace.api.item.ItemStack weapon;

    /** {@link #withSource} 의 표시: 휩쓸기 공격. */
    public static final int SWEEP = 1;
    /** 치명타(근접·화살). */
    public static final int CRITICAL = 2;
    /** 독 효과 피해. */
    public static final int POISON = 4;
    /** 눈 골렘이 녹는 피해. */
    public static final int MELTING = 8;
    /** 피해 종류가 #is_explosion 태그에 든다. */
    public static final int EXPLOSION = 16;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    public EntityDamageEvent(Entity entity, String cause, float damage) {
        super(entity);
        this.cause = cause;
        this.damage = damage;
    }

    public EntityDamageEvent(Entity entity, String cause, float damage, org.domi.furnace.api.event.cause.CauseChain causeChain) {
        this(entity, cause, damage);
        if (causeChain != null) this.causeChain = causeChain;
    }

    /**
     * @param directEntity  직접 맞힌 엔티티(화살, TNT, 때린 몹, 플레이어. 바닐라 DamageSource.getDirectEntity), 없으면 null
     * @param causingEntity 그 피해의 주인(화살을 쏜 쪽, TNT 를 켠 쪽. 바닐라 DamageSource.getEntity), 없으면 null
     */
    public EntityDamageEvent(Entity entity, String cause, float damage, org.domi.furnace.api.event.cause.CauseChain causeChain,
                             Entity directEntity, Entity causingEntity) {
        this(entity, cause, damage, causeChain);
        this.directEntity = directEntity;
        this.causingEntity = causingEntity;
    }

    /**
     * 서버 전용: 생물 피해의 단계 식과 처음 단계 값 일곱 칸({@link DamagePreview#initial})을 붙인다. 이벤트는 이 배열을 그대로 고치고(복사하지 않는다),
     * 서버는 이벤트가 끝난 뒤 같은 배열을 읽는다. damage 는 BASE 칸이 된다.
     */
    public EntityDamageEvent withPreview(DamagePreview preview, double[] modifiers) {
        if (modifiers.length != DamagePreview.COUNT) throw new IllegalArgumentException("need " + DamagePreview.COUNT + " modifier values: " + modifiers.length);
        this.preview = java.util.Objects.requireNonNull(preview, "preview");
        this.modifiers = modifiers;
        return this;
    }

    /** 피해 시점 단계 식(호환 계층용). 생물이 아닌 엔티티·서버가 붙이지 않은 이벤트면 null. */
    public DamagePreview preview() { return preview; }

    /** 단계 값이 있는가(생물 피해). 없으면 단계 메서드는 BASE 만 안다. */
    public boolean hasModifiers() { return modifiers != null; }

    /** 그 단계가 이 피해에 붙는가(Bukkit isApplicable). 단계 값이 없으면 BASE 만. */
    public boolean isApplicable(int slot) {
        if (slot < 0 || slot >= DamagePreview.COUNT) throw new IllegalArgumentException("no such damage modifier: " + slot);
        return modifiers != null ? preview.included(slot) : slot == DamagePreview.BASE;
    }

    /** 그 단계의 값(줄이면 음수, 붙지 않으면 0). 칸 번호는 {@link DamagePreview#BASE} 등. */
    public double modifier(int slot) {
        if (modifiers == null) return isApplicable(slot) ? damage : 0.0;
        return modifiers[slot];
    }

    /**
     * 그 단계의 값을 그대로 정한다(Bukkit setDamage(DamageModifier, double)) — 다른 단계는 옮기지 않는다. 붙지 않는 단계면 UnsupportedOperationException.
     * BASE 를 이렇게 바꾸면 다른 단계는 그대로다(식대로 옮기려면 {@link #setDamage}).
     */
    public void setModifier(int slot, double value) {
        if (!isApplicable(slot)) throw new UnsupportedOperationException("damage modifier " + slot + " is not applicable to this damage");
        if (modifiers == null) {
            if (!(value >= 0.0)) throw new IllegalArgumentException("damage must be at least 0: " + value);
            damage = (float) value;
            return;
        }
        modifiers[slot] = value;
    }

    /** 단계 값 일곱 칸 복사본(생물 피해가 아니면 null). */
    public double[] modifiers() { return modifiers == null ? null : modifiers.clone(); }

    /** 호환 계층 전용: 단계 값 일곱 칸을 그대로 덮어쓴다(Bukkit 이벤트가 이미 Paper 규칙으로 옮긴 값). 생물 피해가 아니면 BASE 만 쓴다. */
    public void setModifiers(double[] values) {
        if (values.length != DamagePreview.COUNT) throw new IllegalArgumentException("need " + DamagePreview.COUNT + " modifier values: " + values.length);
        if (modifiers == null) {
            setDamage((float) values[DamagePreview.BASE]);
            return;
        }
        System.arraycopy(values, 0, modifiers, 0, DamagePreview.COUNT);
    }

    /** 체력에서 빠질 피해(Paper getFinalDamage = 단계 값의 합). 생물 피해가 아니면 damage. */
    public double finalDamage() { return modifiers == null ? damage : DamagePreview.finalDamage(modifiers); }

    /** 직접 맞힌 엔티티의 이벤트 시점 스냅샷(화살, TNT, 때린 몹, 플레이어). 환경 피해·블록 피해면 null. */
    public Entity directEntity() { return directEntity; }

    /** 피해의 주인(쏜 쪽·켠 쪽)의 이벤트 시점 스냅샷. 근접 공격이면 directEntity 와 같은 엔티티, 모르면 null. */
    public Entity causingEntity() { return causingEntity; }

    /**
     * 누가 또는 무엇이 피해를 줬는지를 나타낸다. 맨 앞이 직접 맞힌 것(action damage, 화살·TNT·때린 몹)이고, 그 뒤가 그것의 원인(쏜 쪽, 켠 플레이어)이다.
     * 환경 피해(낙하, 용암, 굶주림 등)는 NONE 이다. 종류는 {@link #cause()} 로 알 수 있다.
     */
    @Override
    public org.domi.furnace.api.event.cause.CauseChain causeChain() { return causeChain; }

    /** 피해 종류 키(minecraft:fall, minecraft:player_attack 등). */
    public String cause() { return cause; }

    /** 원본 피해(BASE). */
    public float damage() { return modifiers == null ? damage : (float) modifiers[DamagePreview.BASE]; }

    /** 원본 피해를 바꾼다. 생물이면 Paper setDamage(double) 처럼 다른 단계도 식이 낸 차이만큼 옮긴다(최종 피해가 새 값에 맞게 다시 계산된다). */
    public void setDamage(float damage) {
        if (!(damage >= 0f)) throw new IllegalArgumentException("damage must be at least 0: " + damage);
        if (modifiers != null) DamagePreview.rebase(preview, modifiers, damage);
        else this.damage = damage;
    }

    /**
     * 서버 전용: 피해를 준 블록과 이벤트용 때린 엔티티·표시(Paper DamageSource 의 directBlock·directBlockState·customEventDamager·sweep·critical·poison·melting).
     * block 은 그 블록이 있는 칸(없으면 null), statePos·state 는 이미 사라진 블록의 상태(침대·정박기 폭발, 없으면 null).
     */
    public EntityDamageEvent withSource(String world, org.domi.furnace.api.world.BlockPos block, org.domi.furnace.api.world.BlockPos statePos,
                                        org.domi.furnace.api.world.BlockData state, Entity customDamager, int flags) {
        this.damagerWorld = world;
        this.damagerBlock = block;
        this.damagerStatePos = statePos;
        this.damagerState = state;
        this.customDamager = customDamager;
        this.flags = flags;
        return this;
    }

    /**
     * 서버 전용: 피해를 준 무기. 처리기가 {@link #weapon()} 을 부를 때에만 바꾼다(피해마다 아이템을 바꾸지 않게).
     */
    public EntityDamageEvent withWeapon(java.util.function.Supplier<org.domi.furnace.api.item.ItemStack> source) {
        this.weaponSource = source;
        return this;
    }

    /**
     * 이 피해를 준 무기(바닐라 DamageSource.getWeaponItem): 때린 생물·플레이어의 주 손 아이템, 화살이면 쏜 활·쇠뇌, 던진 삼지창이면 그 삼지창.
     * 무기가 없으면(환경 피해, 맨손, 무기 없이 생긴 화살) 빈 아이템. 값은 복사본이라 바꿔도 손의 아이템은 그대로다.
     */
    public org.domi.furnace.api.item.ItemStack weapon() {
        var w = weapon;
        if (w == null) weapon = w = weaponSource == null ? org.domi.furnace.api.item.ItemStack.EMPTY : weaponSource.get();
        return w;
    }

    /** 서버 전용: 피해의 명시 위치(바닐라 DamageSource 의 damageSourcePosition — 침대·리스폰 정박기 폭발 중심, /damage … at). */
    public EntityDamageEvent withLocation(org.domi.furnace.api.world.Location location) {
        this.damageLocation = location;
        return this;
    }

    /** 피해의 명시 위치(Paper DamageSource.getDamageLocation — 직접 엔티티 위치로 대신하지 않는다). 없으면 null. */
    public org.domi.furnace.api.world.Location damageLocation() { return damageLocation; }

    /** 피해를 준 블록의 월드(블록·블록 상태가 있을 때). */
    public String damagerWorld() { return damagerWorld; }

    /** 피해를 준 블록 칸(선인장, 달콤한 열매 덤불, 마그마, 모닥불, 석순, 전달체, 용암). 없으면 null. */
    public org.domi.furnace.api.world.BlockPos damagerBlock() { return damagerBlock; }

    /** 터져 사라진 블록의 칸(침대·리스폰 정박기 폭발). 없으면 null. */
    public org.domi.furnace.api.world.BlockPos damagerStatePos() { return damagerStatePos; }

    /** 터져 사라진 블록의 상태(침대·리스폰 정박기 폭발). 없으면 null. */
    public org.domi.furnace.api.world.BlockData damagerState() { return damagerState; }

    /** 피해를 준 쪽으로 알릴 엔티티가 직접 엔티티와 다를 때(번개, 주인 없는 위더 해골·소환사 송곳니, 엔더 진주 낙하). 없으면 null. */
    public Entity customDamager() { return customDamager; }

    public boolean isSweep() { return (flags & SWEEP) != 0; }

    public boolean isCritical() { return (flags & CRITICAL) != 0; }

    public boolean isPoison() { return (flags & POISON) != 0; }

    public boolean isMelting() { return (flags & MELTING) != 0; }

    /** 피해 종류가 폭발(#is_explosion: 폭발, 플레이어 폭발, 폭죽, 리스폰 지점 폭발)이다. */
    public boolean isExplosion() { return (flags & EXPLOSION) != 0; }
}
