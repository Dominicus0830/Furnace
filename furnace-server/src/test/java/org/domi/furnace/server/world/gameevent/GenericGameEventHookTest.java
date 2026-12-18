// Paper GenericGameEvent 후크(GameEventDispatcher.post): 구독자가 알림 반경을 바꾸거나 취소할 수 있다(0 그대로, 1 반경 줄임, 2 취소).
package org.domi.furnace.server.world.gameevent;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.Vec3;
import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.Test;

class GenericGameEventHookTest {

    @Test
    void handlerCanShrinkTheRadiusOrCancelTheEvent() {
        int[] mode = {0};
        List<String> asked = new ArrayList<>();
        var level = new BlockPlacementTest.TestLevel() {
            @Override public GameEvents gameEvents() {
                return new GameEvents() {
                    @Override public boolean listensGenericGameEvent() { return true; }
                    @Override public int genericGameEvent(String dimension, String event, Pos pos, Object source, int radius) {
                        asked.add(event + "@" + pos + ":" + radius);
                        return mode[0] == 2 ? -1 : mode[0] == 1 ? 1 : radius;
                    }
                };
            }
        };
        List<String> heard = new ArrayList<>();
        var pos = new Pos(0, -60, 0);
        // 이벤트 지점(8.5)에서 6칸 떨어진 칸의 리스너(구역은 같은 청크 구역이라 반경을 줄여도 훑지만, 칸 사이 거리 검사는 이벤트 반경 16 그대로)
        var l = new GameEventListener() {
            public PositionSource getListenerSource() { return new PositionSource.BlockSource(pos); }
            public int getListenerRadius() { return 16; }
            public boolean handleGameEvent(org.domi.furnace.server.block.ChunkLevel lv, GameEvent ev, GameEventContext ctx, Vec3 at) {
                heard.add(ev.name);
                return false;
            }
        };
        GameEventDispatcher.registerBlockListener(level.listenerChunk(0, 0), -60, l);
        var at = new Vec3(2.5, -60, 2.5);

        level.gameEvent(GameEvent.STEP, at, new GameEventContext(null, 0));
        assertEquals(List.of("minecraft:step@Pos[x=2, y=-60, z=2]:" + GameEvent.STEP.notificationRadius), asked, "블록 좌표와 기본 반경으로 한 번 묻는다");
        assertEquals(List.of("minecraft:step"), heard, "그대로면 리스너가 듣는다");

        mode[0] = 2;
        heard.clear();
        level.gameEvent(GameEvent.STEP, at, new GameEventContext(null, 0));
        assertTrue(heard.isEmpty(), "취소하면 아무도 못 듣는다");

        mode[0] = 1;
        asked.clear();
        level.gameEvent(GameEvent.STEP, at, new GameEventContext(null, 0));
        assertEquals(1, asked.size());
        assertEquals(List.of("minecraft:step"), heard, "반경을 줄여도 같은 구역의 리스너는 구역 안이면 듣는다");
    }
}
