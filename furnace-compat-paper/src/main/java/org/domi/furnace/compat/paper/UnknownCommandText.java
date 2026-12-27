package org.domi.furnace.compat.paper;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.domi.furnace.api.event.server.UnknownCommandEvent;
import org.domi.furnace.api.text.Content;
import org.domi.furnace.api.text.Text;

/**
 * Paper 1.20.1 은 모르는 명령(권한이 없어 안 보이는 것 포함)에 바닐라 문법 오류 대신 {@code spigot.yml} 의 {@code messages.unknown-command} 를 흰 글로 보낸다.
 * 아는 명령의 인자 오류는 바닐라 문구 그대로다. 플러그인의 UnknownCommandEvent 처리기보다 먼저 바꾼다.
 */
final class UnknownCommandText {

    private UnknownCommandText() {}

    static void apply(UnknownCommandEvent event) {
        Text message = event.message();
        if (message == null || !unknownRoot(message)) return;
        String line = org.spigotmc.SpigotConfig.unknownCommandMessage;
        event.message(line == null || line.isEmpty() ? null : AdventureBridge.text(LegacyComponentSerializer.legacySection().deserialize(line)));
    }

    private static boolean unknownRoot(Text message) {
        if (message.content() instanceof Content.Translatable t && t.key().equals("command.unknown.command")) return true;
        return !message.children().isEmpty() && unknownRoot(message.children().get(0));
    }
}
