package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.EnumMap;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.RegisteredListener;
import org.junit.jupiter.api.Test;

/** 플러그인이 리플렉션으로 여는 HandlerList 필드 이름은 Bukkit 과 같아야 한다(PlayerDoll). */
class HandlerListFieldsTest {
    @Test
    void fieldNamesMatchBukkit() throws Exception {
        assertEquals(EnumMap.class, HandlerList.class.getDeclaredField("handlerslots").getType());
        assertEquals(RegisteredListener[].class, HandlerList.class.getDeclaredField("handlers").getType());
    }
}
