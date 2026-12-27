package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** MobEffect 의 속성 수정자 표. 기대값은 바닐라 1.20.1 MobEffects 정의이고, 수정자는 서버 효과 데이터에서 온 것과 같은지도 본다. */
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

    @Test
    void speedHasOneMultipliedTotalModifierAndScalesWithAmplifier() {
        MobEffect speed = MobEffects.MOVEMENT_SPEED;
        assertEquals(1, speed.getAttributeModifiers().size());
        var t = speed.getAttributeModifiers().get(Attributes.MOVEMENT_SPEED);
        assertEquals(UUID.fromString("91AEAA56-376B-4498-935B-2F7F68070635"), t.getId());
        assertEquals((double) 0.2F, t.getAmount());
        assertEquals(AttributeModifier.Operation.MULTIPLY_TOTAL, t.getOperation());
        assertEquals((double) 0.2F * 3, speed.getAttributeModifierValue(2, t));
    }

    /** 바닐라 1.20.1 MobEffects 의 addAttributeModifier 는 아홉 효과에 있다. 힘·약화의 값은 AttackDamageMobEffect 가 정한다. */
    @Test
    void nineVanillaEffectsCarryModifiersAndOthersNone() {
        int withModifiers = 0;
        for (MobEffect e : BuiltInRegistries.MOB_EFFECT) if (!e.getAttributeModifiers().isEmpty()) withModifiers++;
        assertEquals(9, withModifiers);
        assertTrue(MobEffects.NIGHT_VISION.getAttributeModifiers().isEmpty());
        assertTrue(MobEffects.JUMP.getAttributeModifiers().isEmpty());
        var weakness = MobEffects.WEAKNESS.getAttributeModifiers().get(Attributes.ATTACK_DAMAGE);
        assertEquals(-4.0, MobEffects.WEAKNESS.getAttributeModifierValue(0, weakness));
        var strength = MobEffects.DAMAGE_BOOST.getAttributeModifiers().get(Attributes.ATTACK_DAMAGE);
        assertEquals(6.0, MobEffects.DAMAGE_BOOST.getAttributeModifierValue(1, strength));
        assertEquals(-1.0, MobEffects.UNLUCK.getAttributeModifiers().get(Attributes.LUCK).getAmount());
    }

    @Test
    void everyServerModifierMatchesTheShimTable() {
        for (var id : Furnace.server().gameRegistries().builtIn("minecraft:mob_effect")) {
            var list = Furnace.server().gameRegistries().mobEffectAttributeModifiers(id);
            MobEffect e = BuiltInRegistries.MOB_EFFECT.get(new ResourceLocation(id));
            assertEquals(list.size(), e.getAttributeModifiers().size(), id);
            for (var m : list) {
                Attribute a = BuiltInRegistries.ATTRIBUTE.get(new ResourceLocation("minecraft:" + m.attribute()));
                var t = e.getAttributeModifiers().get(a);
                assertEquals(m.id(), t.getId(), id);
                assertEquals(m.amount(), e.getAttributeModifierValue(0, t), id);
                assertEquals(m.operation(), t.getOperation().toValue(), id);
            }
        }
    }

    /** 1.20.1: 어둠만 섞기 값(FactorData)을 만든다. */
    @Test
    void onlyDarknessCreatesFactorData() {
        assertTrue(MobEffects.DARKNESS.createFactorData().isPresent());
        assertTrue(MobEffects.MOVEMENT_SPEED.createFactorData().isEmpty());
    }
}
