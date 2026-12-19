// 생물 피해를 Paper 1.21.1 LivingEntity.hurt/actuallyHurt 대로 끝내는지(플러그인이 없어도): 단계 합, 무적 창, 마녀 자기 물약, 늑대 갑옷,
// 피해 이벤트에서 단계를 바꾼 뒤의 Furnace 피해 계산 이벤트. 기대값은 Paper 빌드 133 바이트코드를 손으로 따라 계산했다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.event.entity.DamagePreview;
import org.domi.furnace.api.event.entity.DamageRules;
import org.domi.furnace.api.event.entity.DamageStage;
import org.domi.furnace.api.event.entity.EntityDamageCalculateEvent;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.LevelServices;
import org.domi.furnace.server.entity.damage.CombatRules;
import org.domi.furnace.server.entity.damage.ServerDamagePreview;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PaperDamageFlowTest {

    @BeforeAll
    static void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static final class EventLevel extends BlockPlacementTest.TestLevel {
        GameEvents events = GameEvents.NONE;

        @Override
        protected LevelServices services() {
            return new LevelServices.Delegating(LevelServices.DEFAULT) {
                @Override public GameEvents gameEvents() { return events; }
            };
        }
    }

    private static Zombie zombie(EventLevel level, float armor) {
        var z = new Zombie(level, level.nextEntityId());
        z.moveTo(0.5, -60, 0.5, 0, 0);
        z.attributes().get(Attribute.ARMOR).setBaseValue(armor);
        return z;
    }

    /** Paper handleEntityDamage 의 방어력만 있는 몹 최종 피해: raw + (float) -(raw - 방어 뒤). */
    private static float paperArmorOnly(float raw, float armor) {
        float a = raw;
        a += (float) -(raw - (double) CombatRules.getDamageAfterAbsorb(raw, armor, 0f));
        return a;
    }

    @Test
    void mobHealthLosesTheSumOfPaperStages() {
        var z = zombie(new EventLevel(), 12f);
        float hp = z.health();
        assertTrue(z.hurt(new Entity.Damage("mob_attack", false, false, false), 7.3f));
        assertEquals(hp - paperArmorOnly(7.3f, 12f), z.health(), 0f, "체력 = 처음 - 단계 합(비트 단위)");
    }

    @Test
    void windowHitWithLessThanLastHurtLeftDoesNotHealByDefault() {
        var z = zombie(new EventLevel(), 20f);
        assertTrue(z.hurt(new Entity.Damage("mob_attack", false, false, false), 5f));
        float afterFirst = z.health();
        assertTrue(z.invulnerableTime > 10, "무적 창 안");
        // 창 검사는 받은 값(7 > lastHurt 5)으로 통과, (방어 뒤 최종 7) - lastHurt 5 는 음수 — 기본 설정은 0 으로 막아 체력이 그대로
        assertTrue(paperArmorOnly(7f, 20f) - 5f < 0f);
        assertTrue(z.hurt(new Entity.Damage("mob_attack", false, false, false), 7f));
        assertEquals(afterFirst, z.health(), 0f, "damage.invulnerable-window-heal 꺼짐: 체력이 늘지 않는다");
        assertFalse(z.hurt(new Entity.Damage("mob_attack", false, false, false), 7f), "lastHurt 7 이하는 이벤트 앞에서 끝");
    }

    @Test
    void windowHealSettingFollowsPaperAndHeals() {
        var before = org.domi.furnace.server.config.EntityHandleSettings.current();
        var d = before;
        org.domi.furnace.server.config.EntityHandleSettings.install(new org.domi.furnace.server.config.EntityHandleSettings(
                d.itemMerge(), d.expMerge(), d.maxEntityCollisions(), d.trackingEnabled(), d.trackPlayers(), d.trackAnimals(),
                d.trackMonsters(), d.trackMisc(), d.trackDisplay(), d.trackOther(), d.itemMergeIntoTicking(), d.skipUnpushableCollisions(),
                d.allowPlayerCrammingDamage(), true));
        try {
            var z = zombie(new EventLevel(), 20f);
            assertTrue(z.hurt(new Entity.Damage("mob_attack", false, false, false), 5f));
            float afterFirst = z.health();
            // Paper: 체력에는 (방어 뒤 최종 7) - lastHurt 5 — 방어가 세면 음수라 몹 체력이 찬다
            assertTrue(z.hurt(new Entity.Damage("mob_attack", false, false, false), 7f));
            float f = paperArmorOnly(7f, 20f) - 5f;
            assertTrue(f < 0f);
            assertEquals(Math.min(z.maxHealth(), afterFirst - f), z.health(), 1e-6f);
        } finally {
            org.domi.furnace.server.config.EntityHandleSettings.install(before);
        }
    }

    @Test
    void witchIgnoresItsOwnPotion() {
        var level = new EventLevel();
        var w = new Witch(level, level.nextEntityId());
        w.moveTo(0.5, -60, 0.5, 0, 0);
        float hp = w.health();
        assertTrue(w.hurtByVia(new Entity.Damage("indirect_magic", false, false, false), 6f, w, null), "Paper: 피해 0 이어도 맞은 것");
        assertEquals(hp, w.health(), 0f, "Witch.getDamageAfterMagicAbsorb: source.getEntity() == this → 0");
        var other = new Witch(level, level.nextEntityId());
        other.moveTo(2.5, -60, 0.5, 0, 0);
        w.invulnerableTime = 0;
        w.hurtByVia(new Entity.Damage("indirect_magic", false, false, false), 6f, other, null);
        assertEquals(hp - 6f * 0.15f, w.health(), 1e-6f, "다른 마녀의 물약은 85% 경감");
    }

    @Test
    void wolfArmorTakesTheFinalDamageAndTheHitEndsFalse() {
        var level = new BlockPlacementTest.TestLevel();
        Wolf w = new Wolf(level, level.nextEntityId());
        level.addFreshEntity(w);
        w.setItemSlot(EquipmentSlot.BODY, new ItemStack(ItemContext.id("minecraft:item", "wolf_armor"), 1));
        float hp = w.health();
        float armor = (float) w.attributeValue(Attribute.ARMOR);
        w.setDeltaMovement(0, 0, 0);
        assertFalse(w.hurtBy(new Entity.Damage("mob_attack", false, false, false), 5.0F, null), "Paper Wolf.actuallyHurt 는 false — hurt 도 false");
        assertEquals(hp, w.health(), 0f);
        assertEquals((int) Math.ceil(paperArmorOnly(5f, armor)), ItemTools.damage(w.getItemBySlot(EquipmentSlot.BODY)), "갑옷은 최종 피해(방어 뒤)의 올림만큼");
        assertEquals(0.0, w.vx(), 0.0);
        assertEquals(0.0, w.vz(), 0.0);
        assertEquals(0, w.invulnerableTime, "false 로 끝나 무적 시간도 걸리지 않는다");
    }

    @Test
    void calculateEventDefaultsToTheModifiersTheDamageEventLeft() {
        var level = new EventLevel();
        List<EntityDamageCalculateEvent> seen = new ArrayList<>();
        level.events = new GameEvents() {
            @Override public boolean wantsEntityDamage() { return true; }

            @Override
            public boolean entityDamage(LivingEntity e, String cause, Rider causing, Rider direct, ServerDamagePreview preview, double[] m) {
                m[DamagePreview.ARMOR] = 0.0;   // 플러그인(Bukkit setDamage(ARMOR, 0))이 방어를 무시
                return true;
            }

            @Override public boolean wantsDamageCalc() { return true; }

            @Override
            public EntityDamageCalculateEvent entityDamageCalc(LivingEntity e, String cause, Rider causing, Rider direct, float base, float absorption, DamageRules rules) {
                var ev = new EntityDamageCalculateEvent(null, "minecraft:" + cause, null, null, base, absorption, rules);
                seen.add(ev);
                if (seen.size() == 2) ev.setReduction(DamageStage.ABSORPTION, 0f);   // 두 번째는 다른 단계만 바꾼다
                return ev;
            }
        };
        var z = zombie(level, 20f);
        float hp = z.health();
        z.hurt(new Entity.Damage("mob_attack", false, false, false), 6f);
        var ev = seen.get(0);
        assertEquals(6f, ev.output(DamageStage.ARMOR), 0f, "기본값 = 지금 단계 값(방어 0)");
        assertEquals(hp - 6f, z.health(), 0f);

        var z2 = zombie(level, 20f);
        z2.hurt(new Entity.Damage("mob_attack", false, false, false), 6f);
        assertEquals(6f, seen.get(1).output(DamageStage.ARMOR), 0f, "흡수 단계를 바꿔도 방어 0 은 그대로");
        assertEquals(hp - 6f, z2.health(), 0f);
    }
}
