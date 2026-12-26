// 바닐라 AttributeMap 의 보낼 목록(dirtyAttributes)과, 최대 체력이 내려가도 체력은 다음 setHealth 까지 그대로인 1.20.1 동작.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.junit.jupiter.api.Test;

class AttributeUpdateTest {

    @Test
    void loweredMaximumClampsHealthOnlyAtTheNextWrite() {
        var level = new BlockPlacementTest.TestLevel();
        Cow c = new Cow(level, level.nextEntityId());
        c.setAbsorptionAmount(7.0F);
        c.attributes().get(Attribute.MAX_HEALTH).setBaseValue(4.0);
        assertEquals(10.0F, c.health(), "속성이 바뀐 것만으로는 자르지 않는다");
        c.setHealth(c.health());
        assertEquals(4.0F, c.health());
        assertEquals(7.0F, c.getAbsorptionAmount(), "흡수 체력에는 상한이 없다");
    }

    @Test
    void pendingListFollowsChangesAndWrites() {
        var level = new BlockPlacementTest.TestLevel();
        var map = new Cow(level, level.nextEntityId()).attributes();
        map.pendingSync(List.of());
        map.markDirty(Attribute.MAX_HEALTH);
        assertEquals(List.of(Attribute.MAX_HEALTH), map.pendingSync());
        map.pendingSync(List.of());
        assertEquals(List.of(), map.takeDirty());
        assertThrows(IllegalArgumentException.class, () -> map.markDirty(Attribute.FLYING_SPEED));
    }
}
