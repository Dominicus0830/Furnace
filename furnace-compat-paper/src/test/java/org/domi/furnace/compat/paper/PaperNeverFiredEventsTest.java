package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.event.Event;
import org.junit.jupiter.api.Test;

/** Paper 1.21.1 도 부르지 않는 이벤트 — 클래스와 처리기 목록은 있고, Furnace 이벤트와 잇지 않으며, "아직 안 알림" 경고 목록에도 없다. */
class PaperNeverFiredEventsTest {

    @Test
    void neverFiredEventsExistAndStayUnbridged() throws Exception {
        assertEquals(5, EventBridge.paperNeverFiredEvents().size());
        for (String name : EventBridge.paperNeverFiredEvents()) {
            Class<? extends Event> c = Class.forName(name).asSubclass(Event.class);
            assertTrue(EventBridge.paperNeverFires(c), name);
            // 이으면 Paper 가 한 번도 안 부르는 처리기를 Furnace 만 부르게 된다
            assertFalse(EventBridge.isBridged(c), name);
            // Furnace 가 "아직" 못 하는 것이 아니므로 안 알림 경고를 내지 않는다(낡은 이벤트 경고는 Paper 처럼 따로 난다)
            assertFalse(EventBridge.isKnownButNotFired(c), name);
            // 처리기 등록이 되도록 자기 HandlerList 를 가진다
            assertTrue(c.getMethod("getHandlerList").invoke(null) instanceof org.bukkit.event.HandlerList, name);
        }
    }

    @Test
    void commandRegisteredEventIsNeverFired() {
        assertTrue(EventBridge.paperNeverFires(com.destroystokyo.paper.event.brigadier.CommandRegisteredEvent.class));
        assertFalse(EventBridge.paperNeverFires(org.bukkit.event.player.PlayerCommandSendEvent.class));
    }
}
