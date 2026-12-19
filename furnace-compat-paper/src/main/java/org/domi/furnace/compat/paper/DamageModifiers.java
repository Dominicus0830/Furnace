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
 * <li>식은 Paper 의 익명 Function 과 같은 double 계산(안에서 float 로 바꾸는 자리도 같다)이고, 부를 때의 엔티티 상태를 서버 {@link DamagePreview} 로 읽는다.
 * <li>처음 값은 Paper 처럼 단계마다 식을 float 로 잘라 앞 단계 결과에 float 로 더해 가며 구한다.
 * <li>BASE·ARMOR·RESISTANCE·MAGIC·ABSORPTION 은 늘, FREEZING 은 minecraft:freeze 피해만, HARD_HAT 은 #damages_helmet 피해만, BLOCKING 은 플레이어만 담는다.
 * </ul>
 */
final class DamageModifiers {

    /** Paper CraftEventFactory.ZERO(BASE 식): 늘 -0.0. */
    static final Function<? super Double, Double> ZERO = com.google.common.base.Functions.constant(-0.0);

    final Map<DamageModifier, Double> values = new EnumMap<>(DamageModifier.class);
    final Map<DamageModifier, Function<? super Double, Double>> functions = new EnumMap<>(DamageModifier.class);

    private DamageModifiers() {}

    /** 생물 피해(서버 식이 있다). raw 는 이벤트에 들어온 피해(BASE). */
    static DamageModifiers living(DamagePreview p, float raw) {
        Function<Double, Double> freezing = f -> p.freezeExtra() ? -(f - f * 5.0) : -0.0;
        Function<Double, Double> hardHat = f -> p.helmetType() && p.wearsHelmet() ? -(f - f * 0.75) : -0.0;
        Function<Double, Double> blocking = f -> -(p.blocked() ? f : 0.0);
        Function<Double, Double> armor = f -> -(f - (double) p.afterArmor(f.floatValue()));
        Function<Double, Double> resistance = f -> {
            if (!p.resistanceApplies()) return -0.0;
            int i = (p.resistanceAmplifier() + 1) * 5;
            int j = 25 - i;
            float f1 = f.floatValue() * (float) j;
            return -(f - (double) (f1 / 25.0F));
        };
        Function<Double, Double> magic = f -> -(f - (double) p.afterMagic(f.floatValue()));
        Function<Double, Double> absorption = f -> -Math.max(f - Math.max(f - (double) p.absorption(), 0.0), 0.0);

        // Paper handleEntityDamage: 단계마다 float 로 잘라 float 로 더한다(흡수 식은 앞 단계 합에)
        float a = raw;
        float freezingModifier = freezing.apply((double) a).floatValue();
        a += freezingModifier;
        float hardHatModifier = hardHat.apply((double) a).floatValue();
        a += hardHatModifier;
        float blockingModifier = blocking.apply((double) a).floatValue();
        a += blockingModifier;
        float armorModifier = armor.apply((double) a).floatValue();
        a += armorModifier;
        float resistanceModifier = resistance.apply((double) a).floatValue();
        a += resistanceModifier;
        float magicModifier = magic.apply((double) a).floatValue();
        a += magicModifier;
        float absorptionModifier = absorption.apply((double) a).floatValue();

        DamageModifiers m = new DamageModifiers();
        m.put(DamageModifier.BASE, raw, ZERO);
        if (p.freezeType()) m.put(DamageModifier.FREEZING, freezingModifier, freezing);
        if (p.helmetType()) m.put(DamageModifier.HARD_HAT, hardHatModifier, hardHat);
        if (p.human()) m.put(DamageModifier.BLOCKING, blockingModifier, blocking);
        m.put(DamageModifier.ARMOR, armorModifier, armor);
        m.put(DamageModifier.RESISTANCE, resistanceModifier, resistance);
        m.put(DamageModifier.MAGIC, magicModifier, magic);
        m.put(DamageModifier.ABSORPTION, absorptionModifier, absorption);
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

    /** Furnace 피해 이벤트의 출처 → Bukkit DamageSource(피해 유형·원인·직접 엔티티). 모르는 유형은 generic. */
    static org.bukkit.damage.DamageSource source(org.domi.furnace.api.event.entity.EntityDamageEvent f) {
        org.bukkit.damage.DamageType type = null;
        var key = org.bukkit.NamespacedKey.fromString(f.cause());
        if (key != null) type = org.bukkit.Registry.DAMAGE_TYPE.get(key);
        if (type == null) type = org.bukkit.damage.DamageType.GENERIC;
        var causing = f.causingEntity() == null ? null : Compat.entity(f.causingEntity());
        var direct = f.directEntity() == null ? causing : Compat.entity(f.directEntity());
        return new org.bukkit.craftbukkit.damage.CraftDamageSource(type, causing, direct, null);
    }
}
