package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import net.kyori.adventure.text.Component;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.junit.jupiter.api.Test;

/** 접속·퇴장·킥 메시지의 Component 접근자(Paper 와 같게 § 문자열과 서로 변환). */
class PlayerMessageComponentTest {

    @Test
    void joinQuitKickRoundTrip() {
        var join = new PlayerJoinEvent(null, "§aHi");
        assertEquals("Hi", net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(join.joinMessage()));
        join.joinMessage(Component.text("x"));
        assertEquals("x", join.getJoinMessage());
        join.joinMessage(null);
        assertNull(join.getJoinMessage());

        var quit = new PlayerQuitEvent(null, (String) null);
        assertNull(quit.quitMessage());
        quit.quitMessage(Component.text("bye"));
        assertEquals("bye", quit.getQuitMessage());

        var kick = new PlayerKickEvent(null, "r", "l");
        assertEquals(Component.text("l"), kick.leaveMessage());
        kick.leaveMessage(null);
        assertNull(kick.leaveMessage());   // Paper 1.20.1 은 null 을 그대로 담고 getLeaveMessage 는 던진다
        kick.reason(Component.text("why"));
        assertEquals("why", kick.getReason());
    }
}
