package org.domi.furnace.compat.nms;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.AbsoptionMobEffect;
import net.minecraft.world.effect.AttackDamageMobEffect;
import net.minecraft.world.effect.HealthBoostMobEffect;
import net.minecraft.world.effect.InstantenousMobEffect;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.domi.furnace.api.Furnace;

/**
 * 상태 효과 레지스트리 shim(easy-nms E4c-1b). 번호 순서는 서버 내장 레지스트리 목록({@code builtIn("minecraft:mob_effect")}, 33개)이고,
 * 분류·색·즉시 여부는 바닐라 1.20.1 MobEffects 정의 값이다(서버 effect.MobEffect 와 같은지 시험이 본다). 기본값 없는 레지스트리다.
 */
public final class NmsMobEffects {

    private NmsMobEffects() {}

    private record Row(MobEffectCategory category, int color, boolean instant) {}

    private static final Map<String, Row> ROWS = new HashMap<>();

    private static void row(String name, MobEffectCategory category, int color, boolean instant) {
        ROWS.put("minecraft:" + name, new Row(category, color, instant));
    }

    static {   // 바닐라 1.20.1 MobEffects 정의(이름, 분류, 색, 즉시 효과인가)
        row("speed", MobEffectCategory.BENEFICIAL, 3402751, false);
        row("slowness", MobEffectCategory.HARMFUL, 9154528, false);
        row("haste", MobEffectCategory.BENEFICIAL, 14270531, false);
        row("mining_fatigue", MobEffectCategory.HARMFUL, 4866583, false);
        row("strength", MobEffectCategory.BENEFICIAL, 16762624, false);
        row("instant_health", MobEffectCategory.BENEFICIAL, 16262179, true);
        row("instant_damage", MobEffectCategory.HARMFUL, 11101546, true);
        row("jump_boost", MobEffectCategory.BENEFICIAL, 16646020, false);
        row("nausea", MobEffectCategory.HARMFUL, 5578058, false);
        row("regeneration", MobEffectCategory.BENEFICIAL, 13458603, false);
        row("resistance", MobEffectCategory.BENEFICIAL, 9520880, false);
        row("fire_resistance", MobEffectCategory.BENEFICIAL, 16750848, false);
        row("water_breathing", MobEffectCategory.BENEFICIAL, 10017472, false);
        row("invisibility", MobEffectCategory.BENEFICIAL, 16185078, false);
        row("blindness", MobEffectCategory.HARMFUL, 2039587, false);
        row("night_vision", MobEffectCategory.BENEFICIAL, 12779366, false);
        row("hunger", MobEffectCategory.HARMFUL, 5797459, false);
        row("weakness", MobEffectCategory.HARMFUL, 4738376, false);
        row("poison", MobEffectCategory.HARMFUL, 8889187, false);
        row("wither", MobEffectCategory.HARMFUL, 7561558, false);
        row("health_boost", MobEffectCategory.BENEFICIAL, 16284963, false);
        row("absorption", MobEffectCategory.BENEFICIAL, 2445989, false);
        row("saturation", MobEffectCategory.BENEFICIAL, 16262179, true);
        row("glowing", MobEffectCategory.NEUTRAL, 9740385, false);
        row("levitation", MobEffectCategory.HARMFUL, 13565951, false);
        row("luck", MobEffectCategory.BENEFICIAL, 5882118, false);
        row("unluck", MobEffectCategory.HARMFUL, 12624973, false);
        row("slow_falling", MobEffectCategory.BENEFICIAL, 15978425, false);
        row("conduit_power", MobEffectCategory.BENEFICIAL, 1950417, false);
        row("dolphins_grace", MobEffectCategory.BENEFICIAL, 8954814, false);
        row("bad_omen", MobEffectCategory.NEUTRAL, 745784, false);
        row("hero_of_the_village", MobEffectCategory.BENEFICIAL, 4521796, false);
        row("darkness", MobEffectCategory.HARMFUL, 2696993, false);
    }

    private static volatile NmsMappedRegistry<MobEffect> registry;

    public static Registry<MobEffect> registry() { return mapped(); }

    private static NmsMappedRegistry<MobEffect> mapped() {
        NmsMappedRegistry<MobEffect> r = registry;
        if (r == null) {
            synchronized (NmsMobEffects.class) {
                r = registry;
                if (r == null) {
                    r = new NmsMappedRegistry<>(Registries.MOB_EFFECT);
                    // 레지스트리 객체를 먼저 두고 값은 처음 읽을 때 만든다 — 값 클래스의 초기화가 BuiltInRegistries 필드를 읽어도 빈 값이 아니게(바닐라 부트스트랩 순서)
                    r.fillOnFirstRead(reg -> {
                        var ids = Furnace.server().gameRegistries().builtIn("minecraft:mob_effect");
                        if (ids.isEmpty()) throw new IllegalStateException("the server did not provide the effect registry list");
                        int no = 0;
                        for (String id : ids) {
                            Row row = ROWS.get(id);
                            if (row == null) throw new IllegalStateException("server effect without a definition: " + id);
                            MobEffect effect = make(id, row);
                            reg.put(++no, new ResourceLocation(id), effect);   // 바닐라 번호는 1부터
                        }
                    });
                    registry = r;
                }
            }
        }
        return r;
    }

    /** 바닐라 MobEffects 정의의 클래스와 속성 수정자(UUID·양·연산). */
    private static MobEffect make(String id, Row row) {
        MobEffectCategory c = row.category();
        int color = row.color();
        if (row.instant()) return new InstantenousMobEffect(c, color);
        return switch (id.substring("minecraft:".length())) {
            case "speed" -> plain(row).addAttributeModifier(Attributes.MOVEMENT_SPEED, "91AEAA56-376B-4498-935B-2F7F68070635", 0.20000000298023224, Operation.MULTIPLY_TOTAL);
            case "slowness" -> plain(row).addAttributeModifier(Attributes.MOVEMENT_SPEED, "7107DE5E-7CE8-4030-940E-514C1F160890", -0.15000000596046448, Operation.MULTIPLY_TOTAL);
            case "haste" -> plain(row).addAttributeModifier(Attributes.ATTACK_SPEED, "AF8B6E3F-3328-4C0A-AA36-5BA2BB9DBEF3", 0.10000000149011612, Operation.MULTIPLY_TOTAL);
            case "mining_fatigue" -> plain(row).addAttributeModifier(Attributes.ATTACK_SPEED, "55FCED67-E92A-486E-9800-B47F202C4386", -0.10000000149011612, Operation.MULTIPLY_TOTAL);
            case "strength" -> new AttackDamageMobEffect(c, color, 3.0) {}
                    .addAttributeModifier(Attributes.ATTACK_DAMAGE, "648D7064-6A60-4F59-8ABE-C2C23A6DD7A9", 0.0, Operation.ADDITION);
            case "weakness" -> new AttackDamageMobEffect(c, color, -4.0) {}
                    .addAttributeModifier(Attributes.ATTACK_DAMAGE, "22653B89-116E-49DC-9B6B-9971489B5BE5", 0.0, Operation.ADDITION);
            case "health_boost" -> new HealthBoostMobEffect(c, color)
                    .addAttributeModifier(Attributes.MAX_HEALTH, "5D6F0BA2-1186-46AC-B896-C61C5CEE99CC", 4.0, Operation.ADDITION);
            case "absorption" -> new AbsoptionMobEffect(c, color) {};
            case "luck" -> plain(row).addAttributeModifier(Attributes.LUCK, "03C3C89D-7037-4B42-869F-B146BCB64D2E", 1.0, Operation.ADDITION);
            case "unluck" -> plain(row).addAttributeModifier(Attributes.LUCK, "CC5AF142-2BD2-4215-B636-2605AED11727", -1.0, Operation.ADDITION);
            case "darkness" -> plain(row).setFactorDataFactory(() -> new MobEffectInstance.FactorData(22));
            default -> plain(row);
        };
    }

    private static MobEffect plain(Row row) { return new MobEffect(row.category(), row.color()) {}; }

    /** MobEffects 상수용: 이름의 등록된 효과. */
    public static MobEffect effect(String id) {
        MobEffect e = mapped().get(new ResourceLocation(id));
        if (e == null) throw new IllegalStateException("name missing from the server effect registry: " + id);
        return e;
    }

    /** 효과의 이름("minecraft:speed"). 등록되지 않은 효과면 IllegalArgumentException. */
    public static String name(MobEffect effect) {
        ResourceLocation id = mapped().getKey(effect);
        if (id == null) throw new IllegalArgumentException("effect not registered on the server: " + effect.getDescriptionId());
        return id.toString();
    }
}
