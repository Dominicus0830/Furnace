// 바닐라 MobEffect(상태 효과) 정의: 이름·분류·색, 틱 때 하는 일. 효과 33종(minecraft:mob_effect 레지스트리, 번호는 1부터)을 레지스트리 순서대로 둔다.
package org.domi.furnace.server.effect;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.attribute.AttributeModifier;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.VanillaPort;

@VanillaPort({"net.minecraft.world.effect.MobEffect", "net.minecraft.world.effect.MobEffects"})
public final class MobEffect {

    public enum Category { BENEFICIAL, HARMFUL, NEUTRAL }

    /** 틱/시작 때의 서버 동작 종류. */
    public enum Kind { PLAIN, REGENERATION, POISON, WITHER, HUNGER, SATURATION, ABSORPTION, HEALTH_BOOST, INSTANT_HEALTH, INSTANT_DAMAGE }

    private static final Map<String, MobEffect> BY_NAME = new LinkedHashMap<>();

    private final String name;
    private final Category category;
    private final int color;
    private final Kind kind;

    private MobEffect(String name, Category category, int color, Kind kind) {
        this.name = name;
        this.category = category;
        this.color = color;
        this.kind = kind;
        BY_NAME.put(name, this);
    }

    private static MobEffect of(String n, Category c, int color, Kind k) { return new MobEffect("minecraft:" + n, c, color, k); }

    private static MobEffect of(String n, Category c, int color) { return of(n, c, color, Kind.PLAIN); }

    public static final MobEffect SPEED = of("speed", Category.BENEFICIAL, 3402751);
    public static final MobEffect SLOWNESS = of("slowness", Category.HARMFUL, 9154528);
    public static final MobEffect HASTE = of("haste", Category.BENEFICIAL, 14270531);
    public static final MobEffect MINING_FATIGUE = of("mining_fatigue", Category.HARMFUL, 4866583);
    public static final MobEffect STRENGTH = of("strength", Category.BENEFICIAL, 16762624);
    public static final MobEffect INSTANT_HEALTH = of("instant_health", Category.BENEFICIAL, 16262179, Kind.INSTANT_HEALTH);
    public static final MobEffect INSTANT_DAMAGE = of("instant_damage", Category.HARMFUL, 11101546, Kind.INSTANT_DAMAGE);
    public static final MobEffect JUMP_BOOST = of("jump_boost", Category.BENEFICIAL, 16646020);
    public static final MobEffect NAUSEA = of("nausea", Category.HARMFUL, 5578058);
    public static final MobEffect REGENERATION = of("regeneration", Category.BENEFICIAL, 13458603, Kind.REGENERATION);
    public static final MobEffect RESISTANCE = of("resistance", Category.BENEFICIAL, 9520880);
    public static final MobEffect FIRE_RESISTANCE = of("fire_resistance", Category.BENEFICIAL, 16750848);
    public static final MobEffect WATER_BREATHING = of("water_breathing", Category.BENEFICIAL, 10017472);
    public static final MobEffect INVISIBILITY = of("invisibility", Category.BENEFICIAL, 16185078);
    public static final MobEffect BLINDNESS = of("blindness", Category.HARMFUL, 2039587);
    public static final MobEffect NIGHT_VISION = of("night_vision", Category.BENEFICIAL, 12779366);
    public static final MobEffect HUNGER = of("hunger", Category.HARMFUL, 5797459, Kind.HUNGER);
    public static final MobEffect WEAKNESS = of("weakness", Category.HARMFUL, 4738376);
    public static final MobEffect POISON = of("poison", Category.HARMFUL, 8889187, Kind.POISON);
    public static final MobEffect WITHER = of("wither", Category.HARMFUL, 7561558, Kind.WITHER);
    public static final MobEffect HEALTH_BOOST = of("health_boost", Category.BENEFICIAL, 16284963, Kind.HEALTH_BOOST);
    public static final MobEffect ABSORPTION = of("absorption", Category.BENEFICIAL, 2445989, Kind.ABSORPTION);
    public static final MobEffect SATURATION = of("saturation", Category.BENEFICIAL, 16262179, Kind.SATURATION);
    public static final MobEffect GLOWING = of("glowing", Category.NEUTRAL, 9740385);
    public static final MobEffect LEVITATION = of("levitation", Category.HARMFUL, 13565951);
    public static final MobEffect LUCK = of("luck", Category.BENEFICIAL, 5882118);
    public static final MobEffect UNLUCK = of("unluck", Category.HARMFUL, 12624973);
    public static final MobEffect SLOW_FALLING = of("slow_falling", Category.BENEFICIAL, 15978425);
    public static final MobEffect CONDUIT_POWER = of("conduit_power", Category.BENEFICIAL, 1950417);
    public static final MobEffect DOLPHINS_GRACE = of("dolphins_grace", Category.BENEFICIAL, 8954814);
    public static final MobEffect BAD_OMEN = of("bad_omen", Category.NEUTRAL, 745784);
    public static final MobEffect HERO_OF_THE_VILLAGE = of("hero_of_the_village", Category.BENEFICIAL, 4521796);
    public static final MobEffect DARKNESS = of("darkness", Category.HARMFUL, 2696993);

    /** 효과가 거는 속성 수정자 하나. amount 는 단계마다 곱하는 양. */
    public record EffectModifier(Attribute attribute, UUID id, double amount, int operation) {}

    /** 효과가 거는 속성 수정자(바닐라 MobEffect.addAttributeModifier). */
    private static final Map<MobEffect, List<EffectModifier>> MODIFIERS = Map.of(
            SPEED, modifier(Attribute.MOVEMENT_SPEED, "91AEAA56-376B-4498-935B-2F7F68070635", 0.2F, AttributeModifier.ADD_MULTIPLIED_TOTAL),
            SLOWNESS, modifier(Attribute.MOVEMENT_SPEED, "7107DE5E-7CE8-4030-940E-514C1F160890", -0.15F, AttributeModifier.ADD_MULTIPLIED_TOTAL),
            HASTE, modifier(Attribute.ATTACK_SPEED, "AF8B6E3F-3328-4C0A-AA36-5BA2BB9DBEF3", 0.1F, AttributeModifier.ADD_MULTIPLIED_TOTAL),
            MINING_FATIGUE, modifier(Attribute.ATTACK_SPEED, "55FCED67-E92A-486E-9800-B47F202C4386", -0.1F, AttributeModifier.ADD_MULTIPLIED_TOTAL),
            STRENGTH, modifier(Attribute.ATTACK_DAMAGE, "648D7064-6A60-4F59-8ABE-C2C23A6DD7A9", 3.0, AttributeModifier.ADD_VALUE),
            WEAKNESS, modifier(Attribute.ATTACK_DAMAGE, "22653B89-116E-49DC-9B6B-9971489B5BE5", -4.0, AttributeModifier.ADD_VALUE),
            HEALTH_BOOST, modifier(Attribute.MAX_HEALTH, "5D6F0BA2-1186-46AC-B896-C61C5CEE99CC", 4.0, AttributeModifier.ADD_VALUE),
            LUCK, modifier(Attribute.LUCK, "03C3C89D-7037-4B42-869F-B146BCB64D2E", 1.0, AttributeModifier.ADD_VALUE),
            UNLUCK, modifier(Attribute.LUCK, "CC5AF142-2BD2-4215-B636-2605AED11727", -1.0, AttributeModifier.ADD_VALUE));

    private static List<EffectModifier> modifier(Attribute a, String id, double amount, int op) { return List.of(new EffectModifier(a, UUID.fromString(id), amount, op)); }

    public List<EffectModifier> attributeModifiers() { return MODIFIERS.getOrDefault(this, List.of()); }

    /** 이 단계의 수정자. 바닐라처럼 이름은 번역 키 + 단계, 양은 단계마다 곱한다. */
    public AttributeModifier modifierFor(EffectModifier m, int amplifier) {
        return new AttributeModifier(m.id(), translationKey() + " " + amplifier, m.amount() * (amplifier + 1), m.operation());
    }

    /** 이름("minecraft:speed")으로 찾는다(없으면 null). */
    public static MobEffect byName(String name) {
        if (name != null && name.indexOf(':') < 0) name = "minecraft:" + name;
        return BY_NAME.get(name);
    }

    /** 레지스트리 번호로 찾는다(없으면 null). */
    public static MobEffect byId(int id) {
        String n = id <= 0 ? null : ItemContext.name("minecraft:mob_effect", id);
        return n == null ? null : BY_NAME.get(n);
    }

    public static List<MobEffect> all() { return List.copyOf(BY_NAME.values()); }

    public String name() { return name; }

    public Category category() { return category; }

    public int color() { return color; }

    public Kind kind() { return kind; }

    public boolean isBeneficial() { return category == Category.BENEFICIAL; }

    /** 바닐라 InstantenousMobEffect 를 잇는 효과: 즉시 치유·즉시 피해와 포화(SaturationMobEffect). */
    public boolean isInstantaneous() { return kind == Kind.INSTANT_HEALTH || kind == Kind.INSTANT_DAMAGE || kind == Kind.SATURATION; }

    /** 레지스트리 번호(update_mob_effect·remove_mob_effect 에 실린다). */
    public int registryId() {
        Integer id = ItemContext.id("minecraft:mob_effect", name);
        return id == null ? 0 : id;
    }

    /** 바닐라 createFactorData: 어둠만 있다. */
    MobEffectInstance.FactorData createFactorData() { return this == DARKNESS ? new MobEffectInstance.FactorData(22) : null; }

    /** 번역 키(effect.minecraft.speed → "effect.minecraft.speed"). */
    public String translationKey() { return "effect." + name.replace(':', '.'); }

    /** 서버에서 쓰는 효과 대상. 플레이어(와 앞으로 몹)가 구현한다. */
    public interface Host {
        float health();

        float maxHealth();

        void heal(float amount);

        void setHealth(float health);

        /** Paper heal(amount, reason): 재생은 MAGIC_REGEN, 즉시 치유는 MAGIC. */
        default void heal(float amount, org.domi.furnace.api.event.entity.EntityRegainHealthEvent.RegainReason reason) { heal(amount); }

        /** 마법·위더 피해(type 은 DamageType 키 "magic"/"wither"). */
        boolean hurtBy(String damageKey, float amount);

        boolean isPlayer();

        void causeFoodExhaustion(float amount);

        void eat(int nutrition, float saturationModifier);

        float absorption();

        void setAbsorption(float amount);

        /** 언데드는 치유/피해가 뒤집힌다(지금은 없음). */
        default boolean invertedHealAndHarm() { return false; }
    }

    /** 틱마다 효과를 적용할 차례인가(바닐라 isDurationEffectTick). */
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return switch (kind) {
            case REGENERATION -> {
                int i = 50 >> amplifier;
                yield i > 0 ? duration % i == 0 : true;
            }
            case POISON -> {
                int i = 25 >> amplifier;
                yield i > 0 ? duration % i == 0 : true;
            }
            case WITHER -> {
                int i = 40 >> amplifier;
                yield i > 0 ? duration % i == 0 : true;
            }
            case HUNGER -> true;
            // 바닐라 InstantenousMobEffect: 남은 지속시간이 1 이상인 틱마다 적용(/effect give 는 지속시간만큼 매 틱 건다)
            case SATURATION, INSTANT_HEALTH, INSTANT_DAMAGE -> duration >= 1;
            default -> false;
        };
    }

    public void applyEffectTick(Host h, int amplifier) {
        switch (kind) {
            case REGENERATION -> {
                if (h.health() < h.maxHealth()) h.heal(1.0F, org.domi.furnace.api.event.entity.EntityRegainHealthEvent.RegainReason.MAGIC_REGEN);
            }
            case POISON -> {
                if (h.health() > 1.0F) org.domi.furnace.server.entity.damage.DamageContext.run(org.domi.furnace.server.entity.damage.DamageContext.Extras.flags(org.domi.furnace.server.entity.damage.DamageContext.POISON), () -> h.hurtBy("magic", 1.0F));   // Paper poison()
            }
            case WITHER -> h.hurtBy("wither", 1.0F);
            case HUNGER -> {
                if (h.isPlayer()) h.causeFoodExhaustion(0.005F * (amplifier + 1));
            }
            case SATURATION -> {
                if (h.isPlayer()) h.eat(amplifier + 1, 1.0F);
            }
            case INSTANT_HEALTH -> {
                if (!h.invertedHealAndHarm()) h.heal(Math.max(4 << amplifier, 0), org.domi.furnace.api.event.entity.EntityRegainHealthEvent.RegainReason.MAGIC);
                else h.hurtBy("magic", 6 << amplifier);
            }
            case INSTANT_DAMAGE -> {
                if (h.invertedHealAndHarm()) h.heal(Math.max(4 << amplifier, 0), org.domi.furnace.api.event.entity.EntityRegainHealthEvent.RegainReason.MAGIC);
                else h.hurtBy("magic", 6 << amplifier);
            }
            default -> { }
        }
    }

    /**
     * applyInstantenousEffect(근접도): 마시면 1.0, 투척이면 거리에 따라. 바닐라 HealOrHarmMobEffect 처럼 치유 쪽이면 4 << 단계,
     * 피해 쪽이면 6 << 단계 — 언데드는 치유 효과가 피해 쪽(6)이 되고 피해 효과가 치유 쪽(4)이 된다.
     */
    public void applyInstantenousEffect(Host h, int amplifier, double proximity) {
        if (kind == Kind.INSTANT_HEALTH || kind == Kind.INSTANT_DAMAGE) {
            boolean heals = (kind == Kind.INSTANT_HEALTH) != h.invertedHealAndHarm();
            if (heals) h.heal((int) (proximity * (4 << amplifier) + 0.5), org.domi.furnace.api.event.entity.EntityRegainHealthEvent.RegainReason.MAGIC);
            else h.hurtBy("magic", (int) (proximity * (6 << amplifier) + 0.5));
        } else {
            applyEffectTick(h, amplifier);
        }
    }

    /** 즉시 피해(치유/피해 효과가 대상에게 해로울 때)의 피해량. 해당하지 않으면 -1. 투척 물약이 indirectMagic 으로 직접 때릴 때 쓴다. */
    public int instantHarmAmount(Host h, int amplifier, double proximity) {
        if (kind != Kind.INSTANT_HEALTH && kind != Kind.INSTANT_DAMAGE) return -1;
        boolean heals = (kind == Kind.INSTANT_HEALTH) != h.invertedHealAndHarm();
        return heals ? -1 : (int) (proximity * (6 << amplifier) + 0.5);
    }

    /** addAttributeModifiers 의 흡수(AbsoptionMobEffect): 걸릴 때 흡수량을 더한다. 속성 수정자는 호출자가 단다. */
    public void onModifiersAdded(Host h, int amplifier) {
        if (kind == Kind.ABSORPTION) h.setAbsorption(h.absorption() + 4 * (amplifier + 1));
    }

    /** removeAttributeModifiers 의 흡수·체력 강화: 흡수는 더했던 만큼 빼고, 체력 강화는 넘친 체력을 깎는다(속성 수정자를 뗀 뒤에 부른다). */
    public void onModifiersRemoved(Host h, int amplifier) {
        if (kind == Kind.ABSORPTION) h.setAbsorption(h.absorption() - 4 * (amplifier + 1));
        else if (kind == Kind.HEALTH_BOOST && h.health() > h.maxHealth()) h.setHealth(h.maxHealth());
    }
}
