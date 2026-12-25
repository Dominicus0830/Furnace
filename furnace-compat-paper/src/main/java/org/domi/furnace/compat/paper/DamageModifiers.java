package org.domi.furnace.compat.paper;

import com.google.common.base.Function;
import java.util.EnumMap;
import java.util.Map;
import org.bukkit.event.entity.EntityDamageEvent.DamageModifier;
import org.domi.furnace.api.event.entity.DamagePreview;

/**
 * Bukkit EntityDamageEvent 의 단계 값·식을 Paper 1.21.1 과 같게 만든다(LivingEntity.handleEntityDamage + CraftEventFactory.handleLivingEntityDamageEvent).
 *
 * <ul>
 * <li>식은 Paper 의 익명 Function 과 같은 double 계산(안에서 float 로 바꾸는 자리도 같다, {@link DamagePreview#stage})이고, 부를 때의 엔티티 상태를 읽는다.
 * <li>처음 값은 서버가 Paper 처럼 단계마다 식을 float 로 잘라 앞 단계 결과에 float 로 더해 가며 구해 이벤트에 싣는다({@link DamagePreview#initial}).
 * <li>BASE·INVULNERABILITY_REDUCTION·ARMOR·RESISTANCE·MAGIC·ABSORPTION 은 늘, FREEZING 은 #is_freezing 피해만, HARD_HAT 은 #damages_helmet 피해만, BLOCKING 은 플레이어만 담는다.
 * </ul>
 */
final class DamageModifiers {

    /** Paper CraftEventFactory.ZERO(BASE 식): 늘 -0.0. */
    static final Function<? super Double, Double> ZERO = com.google.common.base.Functions.constant(-0.0);

    final Map<DamageModifier, Double> values = new EnumMap<>(DamageModifier.class);
    final Map<DamageModifier, Function<? super Double, Double>> functions = new EnumMap<>(DamageModifier.class);

    private DamageModifiers() {}

    /** 생물 피해: 값은 서버가 정한(앞 처리기가 바꾼) 단계 값, 식은 서버 단계 식(Paper 와 같은 double 식). 붙지 않는 단계는 담지 않는다. */
    static DamageModifiers living(DamagePreview p, double[] values) {
        DamageModifiers m = new DamageModifiers();
        for (DamageModifier k : DamageModifier.values()) {
            int slot = k.ordinal();
            if (!p.included(slot)) continue;
            m.put(k, values[slot], slot == DamagePreview.BASE ? ZERO : (Function<Double, Double>) f -> p.stage(slot, f));
        }
        return m;
    }

    /** 생물이 아닌 엔티티(Paper callNonLivingEntityDamageEvent): BASE 하나. */
    static DamageModifiers base(float raw) {
        DamageModifiers m = new DamageModifiers();
        m.put(DamageModifier.BASE, raw, ZERO);
        return m;
    }

    private void put(DamageModifier k, double v, Function<? super Double, Double> fn) {
        values.put(k, v);
        functions.put(k, fn);
    }

    /** Furnace 피해 이벤트의 출처 → Bukkit DamageSource(피해 유형·원인·직접 엔티티·명시 위치). 모르는 유형은 generic. */
    static org.bukkit.damage.DamageSource source(org.domi.furnace.api.event.entity.EntityDamageEvent f) {
        return source(f.cause(), f.causingEntity(), f.directEntity(), f.damageLocation());
    }

    /** 죽인 피해(사망 이벤트의 killingDamage) → Bukkit DamageSource. Paper 는 die(DamageSource) 의 출처를 그대로 싣는다. */
    static org.bukkit.damage.DamageSource source(org.domi.furnace.api.event.entity.KillingDamage k) {
        return source(k.cause(), k.causingEntity(), k.directEntity(), k.damageLocation());
    }

    private static org.bukkit.damage.DamageSource source(String cause, org.domi.furnace.api.entity.Entity causingEntity, org.domi.furnace.api.entity.Entity directEntity,
                                                         org.domi.furnace.api.world.Location at) {
        org.bukkit.damage.DamageType type = null;
        var key = org.bukkit.NamespacedKey.fromString(cause);
        if (key != null) type = org.bukkit.Registry.DAMAGE_TYPE.get(key);
        if (type == null) type = org.bukkit.damage.DamageType.GENERIC;
        var causing = causingEntity == null ? null : Compat.entity(causingEntity);
        var direct = directEntity == null ? null : Compat.entity(directEntity);   // Paper getDirectEntity(원인만 있으면 없음)
        // 명시 위치(침대·정박기 폭발, /damage … at) — 월드는 CraftDamageSource 가 원인 엔티티 월드로(Paper)
        return new org.bukkit.craftbukkit.damage.CraftDamageSource(type, causing, direct, at == null ? null : new org.bukkit.Location(null, at.x(), at.y(), at.z()));
    }
}
