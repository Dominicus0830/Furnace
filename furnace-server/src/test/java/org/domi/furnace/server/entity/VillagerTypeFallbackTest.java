// 모르는 주민 종류는 평원이다(VillagerData 코덱의 orElse).
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class VillagerTypeFallbackTest {

    @Test
    void unknownTypeFallsBackToPlains() {
        assertEquals("plains", Villager.TYPES.get(Villager.typeIndex("nonsense")));
        assertEquals("taiga", Villager.TYPES.get(Villager.typeIndex("taiga")));
    }
}
