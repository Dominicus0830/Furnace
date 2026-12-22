// 바닐라 LivingEntity.onAttributeUpdated: 최대 체력·흡수 상한이 내려가면 다음 갱신에서 지금 값을 자른다. 대기 목록은 AttributeMap 이 든다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.junit.jupiter.api.Test;

class AttributeUpdateTest {

    @Test
    void loweredMaximumsClampHealthAndAbsorption() {
        var level = new BlockPlacementTest.TestLevel();
        Cow c = new Cow(level, level.nextEntityId());
        c.attributes().get(Attribute.MAX_ABSORPTION).setBaseValue(8.0);
        c.setAbsorptionAmount(7.0F);
        c.refreshDirtyAttributes();
        assertEquals(7.0F, c.getAbsorptionAmount());
        c.attributes().get(Attribute.MAX_ABSORPTION).setBaseValue(2.0);
        c.attributes().get(Attribute.MAX_HEALTH).setBaseValue(4.0);
        assertEquals(7.0F, c.getAbsorptionAmount());   // 갱신 전에는 그대로
        c.refreshDirtyAttributes();
        assertEquals(2.0F, c.getAbsorptionAmount());
        assertEquals(4.0F, c.health());
        assertEquals(List.of(), c.attributes().pendingUpdate());
    }

    @Test
    void pendingListsFollowChangesAndWrites() {
        var level = new BlockPlacementTest.TestLevel();
        var map = new Cow(level, level.nextEntityId()).attributes();
        map.pendingSync(List.of());
        map.pendingUpdate(List.of());
        map.markDirty(Attribute.MAX_HEALTH);
        assertEquals(List.of(Attribute.MAX_HEALTH), map.pendingSync());
        assertEquals(List.of(Attribute.MAX_HEALTH), map.pendingUpdate());
        map.pendingSync(List.of());
        assertEquals(List.of(), map.takeDirty());
        assertEquals(List.of(Attribute.MAX_HEALTH), map.takeToUpdate());
        assertThrows(IllegalArgumentException.class, () -> map.markDirty(Attribute.FLYING_SPEED));
    }
}
