// 바닐라 ContainerOpenersCounter: 상자를 여닫는 게임 이벤트의 출처는 연 플레이어다(스컬크 감지기·워든).
package org.domi.furnace.server.block;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.block.entity.OpenersBlockEntity;
import org.junit.jupiter.api.Test;

class OpenersGameEventTest {
    @Test
    void openAndCloseCarryTheOpener() {
        Object who = new Object();
        List<String> events = new ArrayList<>();
        var level = new BlockPlacementTest.TestLevel() {
            @Override
            public void gameEventFrom(String event, Pos pos, Object entity, int state) {
                if (event.startsWith("minecraft:container_")) events.add(event + "=" + (entity == who));
                super.gameEventFrom(event, pos, entity, state);
            }
        };
        Pos pos = new Pos(1, -55, 1);
        level.setBlock(pos, B.defaultState("barrel"), 3);
        var barrel = (OpenersBlockEntity) level.getBlockEntity(pos);
        barrel.startOpen(level, who);
        barrel.stopOpen(level, who);
        assertEquals(List.of("minecraft:container_open=true", "minecraft:container_close=true"), events);
    }
}
