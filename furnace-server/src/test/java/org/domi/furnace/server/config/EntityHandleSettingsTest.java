// 엔티티 손잡이 설정(T-122): 기본은 Paper 1.20.1 값, 잘못된 값은 키 이름과 함께 멈춤, 기동 경고, 키 표·바닐라 프리셋.
package org.domi.furnace.server.config;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import org.junit.jupiter.api.Test;

class EntityHandleSettingsTest {

    private static EntityHandleSettings parse(String... kv) {
        Properties p = new Properties();
        for (int i = 0; i < kv.length; i += 2) p.setProperty(kv[i], kv[i + 1]);
        return EntityHandleSettings.fromProperties(p, w -> {});
    }

    @Test
    void defaultIsPaper() {
        var s = parse();
        assertEquals(EntityHandleSettings.DEFAULT, s);
        assertEquals(2.5, s.itemMerge());
        assertEquals(3.0, s.expMerge());
        assertEquals(8, s.maxEntityCollisions());
        assertTrue(s.trackingEnabled());
        assertEquals(List.of(48, 48, 48, 32, 128, 64),
                List.of(s.trackPlayers(), s.trackAnimals(), s.trackMonsters(), s.trackMisc(), s.trackDisplay(), s.trackOther()));
        assertTrue(s.itemMergeIntoTicking(), "T122-1: Paper 와 같게 켬");
        assertTrue(s.skipUnpushableCollisions(), "T122-1: Paper 와 같게 켬");
        assertFalse(parse("item-merge.always-into-ticking", "false").itemMergeIntoTicking());
        assertFalse(parse("collisions.skip-unpushable", "false").skipUnpushableCollisions());
        assertFalse(s.allowPlayerCrammingDamage(), "Paper 기본: 플레이어 cramming 피해 없음");
        assertTrue(parse("collisions.allow-player-cramming-damage", "true").allowPlayerCrammingDamage());
        assertTrue(EntityHandleSettings.VANILLA.vanillaDifferences().isEmpty());
    }

    @Test
    void readsKeys() {
        var s = parse("merge-radius.item", "2.5", "merge-radius.exp", "3", "collisions.max-entity-collisions", "-1",
                "entity-tracking-range.enabled", "false", "entity-tracking-range.players", "48");
        assertEquals(2.5, s.itemMerge());
        assertEquals(3.0, s.expMerge());
        assertEquals(EntityHandleSettings.UNLIMITED, s.maxEntityCollisions());
        assertFalse(s.trackingEnabled());
        assertEquals(48, s.trackPlayers());
        assertEquals(EntityHandleSettings.VANILLA_PLAYER_RANGE, s.playerRange(), "꺼져 있으면 플레이어도 바닐라 512");
    }

    @Test
    void warnsOnlyWhenDifferentFromVanilla() {
        List<String> warns = new ArrayList<>();
        EntityHandleSettings.fromProperties(new Properties(), warns::add);
        assertEquals(1, warns.size());
        // 어느 언어든 바닐라와 다른 키=값 목록이 들어 있다
        assertTrue(warns.get(0).contains("collisions.max-entity-collisions=8"), warns.get(0));
        assertTrue(warns.get(0).contains("entity-tracking-range.enabled=true"), warns.get(0));
        warns.clear();
        Properties v = new Properties();
        v.setProperty("merge-radius.item", "0.5");
        v.setProperty("merge-radius.exp", "-1");
        v.setProperty("collisions.max-entity-collisions", "-1");
        v.setProperty("entity-tracking-range.enabled", "false");
        v.setProperty("item-merge.always-into-ticking", "false");
        v.setProperty("collisions.skip-unpushable", "false");
        v.setProperty("collisions.allow-player-cramming-damage", "true");
        EntityHandleSettings.fromProperties(v, warns::add);
        assertTrue(warns.isEmpty(), warns.toString());
    }

    @Test
    void rejectsBadValuesNamingTheKey() {
        var e = assertThrows(IllegalArgumentException.class, () -> parse("collisions.max-entity-collisions", "-2"));
        assertTrue(e.getMessage().contains("collisions.max-entity-collisions") && e.getMessage().contains("-1"), e.getMessage());
        assertThrows(IllegalArgumentException.class, () -> parse("merge-radius.item", "-0.5"));
        assertThrows(IllegalArgumentException.class, () -> parse("merge-radius.item", "far"));
        assertThrows(IllegalArgumentException.class, () -> parse("merge-radius.exp", "NaN"));
        assertThrows(IllegalArgumentException.class, () -> parse("entity-tracking-range.animals", "-1"));
        assertThrows(IllegalArgumentException.class, () -> parse("entity-tracking-range.enabled", "yes"));
    }

    @Test
    void keysAreKnownAndVanillaPresetIsVanilla() {
        for (String k : new String[]{"merge-radius.item", "merge-radius.exp", "collisions.max-entity-collisions", "entity-tracking-range.enabled",
                "entity-tracking-range.players", "entity-tracking-range.other", "item-merge.always-into-ticking", "collisions.skip-unpushable",
                "collisions.allow-player-cramming-damage"}) {
            assertTrue(OptionKeys.isKnown(k), k);
        }
        Properties p = new Properties();
        p.setProperty(ConfigPresets.KEY, "vanilla");
        ConfigPresets.apply(p);
        var s = EntityHandleSettings.fromProperties(p, w -> {});
        assertTrue(s.vanillaDifferences().isEmpty(), s.vanillaDifferences().toString());
    }
}
