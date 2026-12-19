package org.domi.furnace.compat.nms;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.InstantenousMobEffect;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.domi.furnace.api.Furnace;

/**
 * 상태 효과 레지스트리 shim(easy-nms E4c-1b). 번호 순서는 서버 내장 레지스트리 목록({@code builtIn("minecraft:mob_effect")}, 39개)이고,
 * 분류·색·즉시 여부는 바닐라 1.21.1 MobEffects 정의 값이다(서버 effect.MobEffect 와 같은지 시험이 본다). 기본값 없는 레지스트리다.
 */
public final class NmsMobEffects {

    private NmsMobEffects() {}

    private record Row(MobEffectCategory category, int color, boolean instant) {}

    private static final Map<String, Row> ROWS = new HashMap<>();

    private static void row(String name, MobEffectCategory category, int color, boolean instant) {
        ROWS.put("minecraft:" + name, new Row(category, color, instant));
    }

    static {   // 바닐라 1.21.1 MobEffects 정의(이름, 분류, 색, 즉시 효과인가)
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
        row("trial_omen", MobEffectCategory.NEUTRAL, 1484454, false);
        row("raid_omen", MobEffectCategory.NEUTRAL, 14565464, false);
        row("wind_charged", MobEffectCategory.HARMFUL, 12438015, false);
        row("weaving", MobEffectCategory.HARMFUL, 7891290, false);
        row("oozing", MobEffectCategory.HARMFUL, 10092451, false);
        row("infested", MobEffectCategory.HARMFUL, 9214860, false);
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
                        for (String id : ids) {
                            Row row = ROWS.get(id);
                            if (row == null) throw new IllegalStateException("server effect without a definition: " + id);
                            MobEffect effect = row.instant() ? new InstantenousMobEffect(row.category(), row.color()) : new MobEffect(row.category(), row.color()) {};
                            // 속성 수정자는 서버 효과 데이터(바닐라 MobEffects 의 addAttributeModifier 줄)에서
                            for (var m : Furnace.server().gameRegistries().mobEffectAttributeModifiers(id)) {
                                effect.addAttributeModifier(NmsAttributes.holder("minecraft:" + m.attribute()), ResourceLocation.parse(m.id()), m.amount(),
                                        AttributeModifier.Operation.BY_ID.apply(m.operation()));
                            }
                            if (id.equals("minecraft:darkness")) effect.setBlendDuration(22);   // 바닐라 MobEffects.DARKNESS
                            switch (id) {   // 바닐라 MobEffects 의 withSoundOnAdded
                                case "minecraft:bad_omen" -> effect.withSoundOnAdded(SoundEvents.APPLY_EFFECT_BAD_OMEN);
                                case "minecraft:trial_omen" -> effect.withSoundOnAdded(SoundEvents.APPLY_EFFECT_TRIAL_OMEN);
                                case "minecraft:raid_omen" -> effect.withSoundOnAdded(SoundEvents.APPLY_EFFECT_RAID_OMEN);
                                default -> { }
                            }
                            reg.add(ResourceLocation.parse(id), effect);
                        }
                    });
                    registry = r;
                }
            }
        }
        return r;
    }

    /** MobEffects 상수용: 이름의 등록된 손잡이. */
    public static Holder<MobEffect> holder(String id) {
        return mapped().getHolder(ResourceLocation.parse(id)).orElseThrow(() -> new IllegalStateException("name missing from the server effect registry: " + id));
    }
}
