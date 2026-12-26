// 플레이어 속성 저장·복원(바닐라 LivingEntity "attributes"): 기본값·/attribute 수정자·효과 수정자(permanent)는 남고, 장비·달리기 수정자(transient)는 빠진다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.attribute.AttributeModifier;
import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.effect.MobEffectInstance;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.junit.jupiter.api.Test;

class PlayerAttributeSaveTest {

    private static Player player(PlayerVitalsTest.TestEnv env) {
        var p = new Player(5, UUID.randomUUID(), "A", new EmbeddedChannel());
        p.vitals().env(env);
        return p;
    }

    private static NbtCompound entry(NbtList list, Attribute a) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i) instanceof NbtCompound t && a.name().equals(t.tags().get("Name"))) return t;
        }
        return null;
    }

    private static boolean hasModifier(NbtCompound entry, java.util.UUID id) {
        if (!(entry.tags().get("Modifiers") instanceof NbtList mods)) return false;
        for (int i = 0; i < mods.size(); i++) {
            if (mods.get(i) instanceof NbtCompound m && id.equals(org.domi.furnace.server.attribute.AttributeModifier.load(m).id())) return true;
        }
        return false;
    }

    @Test
    void savesBaseAndCommandModifiersButNotTransientOnes() {
        var env = new PlayerVitalsTest.TestEnv();
        var p = player(env);
        p.attributes().get(Attribute.MAX_HEALTH).setBaseValue(40.0);
        p.attributes().get(Attribute.ATTACK_DAMAGE).addOrReplaceModifier(org.domi.furnace.server.attribute.TestModifiers.of("test:cmd", 2.5, AttributeModifier.ADD_VALUE));
        p.vitals().addEffect(new MobEffectInstance(MobEffect.SPEED, 600, 1));
        p.sprinting(true);
        p.syncAttributes();

        NbtCompound out = new NbtCompound();
        p.saveAttributes(out);
        NbtList list = (NbtList) out.tags().get("Attributes");
        assertNotNull(list);
        assertEquals(40.0, ((Number) entry(list, Attribute.MAX_HEALTH).tags().get("Base")).doubleValue());
        assertTrue(hasModifier(entry(list, Attribute.ATTACK_DAMAGE), org.domi.furnace.server.attribute.TestModifiers.id("test:cmd")));
        NbtCompound speed = entry(list, Attribute.MOVEMENT_SPEED);
        assertFalse(hasModifier(speed, PlayerAttributes.SPRINT.id()), "달리기는 transient");
        assertTrue(hasModifier(speed, java.util.UUID.fromString("91AEAA56-376B-4498-935B-2F7F68070635")), "바닐라 MobEffect 는 addPermanentModifier 라 효과 수정자는 저장한다");
    }

    @Test
    void notSyncedYetLeavesFileValueAlone() {
        var p = player(new PlayerVitalsTest.TestEnv());
        NbtCompound out = new NbtCompound();
        p.saveAttributes(out);
        assertFalse(out.tags().containsKey("Attributes"));
    }

    @Test
    void reloadRestoresBaseModifiersAndHealthAboveTwenty() {
        var env = new PlayerVitalsTest.TestEnv();
        var a = player(env);
        a.attributes().get(Attribute.MAX_HEALTH).setBaseValue(40.0);
        a.attributes().get(Attribute.KNOCKBACK_RESISTANCE).addOrReplaceModifier(org.domi.furnace.server.attribute.TestModifiers.of("test:big", 1.0, AttributeModifier.ADD_VALUE));
        a.syncAttributes();
        NbtCompound saved = new NbtCompound();
        a.saveAttributes(saved);
        saved.putFloat("Health", 35.0f);

        var b = player(new PlayerVitalsTest.TestEnv());
        b.loadAttributes(saved);
        b.vitals().load(saved);   // 접속 순서와 같다: 속성 → 체력
        assertEquals(40.0, b.attributes().baseValue(Attribute.MAX_HEALTH));
        assertEquals(1.0, b.attributes().value(Attribute.KNOCKBACK_RESISTANCE));
        assertEquals(35.0f, b.vitals().health(), "최대 체력 40 이 먼저 들어가 20 으로 잘리지 않는다");
        b.syncAttributes();
        NbtCompound again = new NbtCompound();
        b.saveAttributes(again);
        assertTrue(hasModifier(entry((NbtList) again.tags().get("Attributes"), Attribute.KNOCKBACK_RESISTANCE), org.domi.furnace.server.attribute.TestModifiers.id("test:big")), "다시 저장해도 남는다");
    }
}
