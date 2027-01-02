package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.flag.FeatureFlags;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * MobEffect 의 속성 수정자 표·섞기 시간·추가 소리·필요 기능 플래그. 기대값은 Paper 1.21.1 MobEffects 정의(javap)이고,
 * 속성 수정자는 서버 효과 데이터에서 온다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsMobEffectModifiersTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    private static MobEffect effect(Holder<MobEffect> h) { return h.value(); }

    @Test
    void speedHasOneMultipliedTotalModifierAndScalesWithAmplifier() {
        MobEffect speed = effect(MobEffects.MOVEMENT_SPEED);
        assertEquals(1, speed.attributeModifiers.size());
        var t = speed.attributeModifiers.get(Attributes.MOVEMENT_SPEED);
        assertEquals(ResourceLocation.parse("minecraft:effect.speed"), t.id());
        assertEquals((double) 0.2F, t.amount());
        assertEquals(AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, t.operation());
        List<AttributeModifier> out = new ArrayList<>();
        speed.createModifiers(2, (a, m) -> out.add(m));
        assertEquals(1, out.size());
        assertEquals((double) 0.2F * 3, out.get(0).amount());
    }

    @Test
    void twelveVanillaEffectsCarryModifiersAndOthersNone() {
        int withModifiers = 0;
        for (MobEffect e : BuiltInRegistries.MOB_EFFECT) if (!e.attributeModifiers.isEmpty()) withModifiers++;
        assertEquals(12, withModifiers);   // 1.21.6 부터 투명 효과도 위치 표시 범위를 바꾼다
        assertTrue(effect(MobEffects.NIGHT_VISION).attributeModifiers.isEmpty());
        assertTrue(effect(MobEffects.HEAL).attributeModifiers.isEmpty());
        assertTrue(effect(MobEffects.JUMP).attributeModifiers.containsKey(Attributes.SAFE_FALL_DISTANCE));
        assertEquals(-4.0, effect(MobEffects.WEAKNESS).attributeModifiers.get(Attributes.ATTACK_DAMAGE).amount());
        assertEquals(-1.0, effect(MobEffects.UNLUCK).attributeModifiers.get(Attributes.LUCK).amount());
    }

    @Test
    void everyServerModifierMatchesTheShimTable() {
        for (var id : Furnace.server().gameRegistries().builtIn("minecraft:mob_effect")) {
            var list = Furnace.server().gameRegistries().mobEffectAttributeModifiers(id);
            MobEffect e = BuiltInRegistries.MOB_EFFECT.getValue(ResourceLocation.parse(id));
            assertEquals(list.size(), e.attributeModifiers.size(), id);
            for (var m : list) {
                Holder<Attribute> a = NmsAttributes.holder("minecraft:" + m.attribute());
                var t = e.attributeModifiers.get(a);
                assertEquals(m.id(), t.id().toString(), id);
                assertEquals(m.amount(), t.amount(), id);
                assertEquals(m.operation(), t.operation().id(), id);
            }
        }
    }

    @Test
    void blendDurationSoundAndFeatures() {
        assertEquals(22, effect(MobEffects.DARKNESS).getBlendDurationTicks());
        assertEquals(0, effect(MobEffects.MOVEMENT_SPEED).getBlendDurationTicks());
        for (MobEffect e : BuiltInRegistries.MOB_EFFECT) assertSame(FeatureFlags.VANILLA_SET, e.requiredFeatures());
        assertEquals(22, new MobEffectProbe().setBlendDuration(22).getBlendDurationTicks());
    }

    @Test
    void omenEffectsPlayTheirAddedSound() throws Exception {
        var f = MobEffect.class.getDeclaredField("soundOnAdded");
        f.setAccessible(true);
        assertEquals(java.util.Optional.of(SoundEvents.APPLY_EFFECT_BAD_OMEN), f.get(effect(MobEffects.BAD_OMEN)));
        assertEquals(java.util.Optional.of(SoundEvents.APPLY_EFFECT_TRIAL_OMEN), f.get(effect(MobEffects.TRIAL_OMEN)));
        assertEquals(java.util.Optional.of(SoundEvents.APPLY_EFFECT_RAID_OMEN), f.get(effect(MobEffects.RAID_OMEN)));
        assertEquals(java.util.Optional.empty(), f.get(effect(MobEffects.DARKNESS)));
    }

    private static final class MobEffectProbe extends MobEffect {
        MobEffectProbe() { super(net.minecraft.world.effect.MobEffectCategory.NEUTRAL, 0); }
    }
}
