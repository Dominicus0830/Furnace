package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/** 1.21.5 컴포넌트: 주민 종류·셜커 색을 넣고 읽는다. */
class MobComponentTest {

    @Test
    void villagerVariantAndShulkerColor() {
        var level = new ZombieCombatTest.ArenaLevel();
        var v = new Villager(level, level.nextEntityId());
        v.setComponent("minecraft:villager/variant", "minecraft:swamp");
        assertEquals("minecraft:swamp", v.component("minecraft:villager/variant"));
        var z = new ZombieVillager(level, level.nextEntityId());
        z.setComponent("minecraft:villager/variant", "minecraft:snow");
        assertEquals("minecraft:snow", z.component("minecraft:villager/variant"));
        var s = new Shulker(level, level.nextEntityId());
        assertNull(s.component("minecraft:shulker/color"));
        s.setComponent("minecraft:shulker/color", "red");
        assertEquals(14, s.colorId());
        assertEquals("red", s.component("minecraft:shulker/color"));
    }
}
