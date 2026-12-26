// 서버 몹의 createAttributes 코드가 바닐라에서 뽑은 기본 속성 표(DefaultAttributes)와 같은가 — 가진 속성과 기본값 모두.
// 빠진 속성은 플러그인 몸통의 getAttributeValue 가 던지고, 있으면 안 되는 속성은 Bukkit getAttribute 가 null 이어야 할 때 값을 준다.
package org.domi.furnace.server.attribute;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import java.util.TreeMap;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.entity.Entities;
import org.domi.furnace.server.entity.EntityType;
import org.domi.furnace.server.entity.LivingEntity;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class DefaultAttributesParityTest {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    @Test
    void everyServerMobHasExactlyTheVanillaAttributes() {
        var level = new BlockPlacementTest.TestLevel();
        Map<String, String> wrong = new TreeMap<>();
        int checked = 0;
        for (int id = 0; EntityType.registryName(id) != null; id++) {
            String name = EntityType.registryName(id);
            Map<String, Double> want = DefaultAttributes.of(name);
            if (want == null || EntityType.byName(name) == null || !(Entities.create(level, name) instanceof LivingEntity e)) continue;
            checked++;
            Map<String, Double> got = new TreeMap<>();
            for (AttributeInstance i : e.attributes().all()) got.put(i.attribute().name(), i.baseValue());
            Map<String, Double> expected = new TreeMap<>(want);
            if (name.equals("minecraft:wolf")) expected.put("minecraft:generic.attack_damage", 4.0);   // Wolf 생성자의 setTame(false) 가 기본값 2 를 4 로 바꾼다
            if (!expected.equals(got)) {
                var missing = new TreeMap<>(expected);
                missing.entrySet().removeAll(got.entrySet());
                var extra = new TreeMap<>(got);
                extra.entrySet().removeAll(expected.entrySet());
                wrong.put(name, "vanilla " + missing + ", server " + extra);
            }
        }
        assertTrue(checked > 70, "확인한 종류 " + checked);
        assertEquals(Map.of(), wrong);
    }
}
