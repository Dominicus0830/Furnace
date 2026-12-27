package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.domi.furnace.api.event.server.UnknownCommandEvent;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Text;
import org.junit.jupiter.api.Test;

/** Paper 1.20.1 의 모르는 명령 문구. 아는 명령의 인자 오류는 그대로 둔다. */
class UnknownCommandTextTest {

    private static Text failure(String key) {
        return Text.empty().color(NamedTextColor.RED).append(Text.translatable(key));
    }

    @Test
    void unknownRootCommandUsesTheSpigotLine() {
        UnknownCommandEvent event = new UnknownCommandEvent(null, "nope", failure("command.unknown.command"));
        UnknownCommandText.apply(event);
        assertEquals("Unknown command. Type \"/help\" for help.", event.message().plainText());
    }

    @Test
    void argumentErrorsStayVanilla() {
        Text message = failure("command.unknown.argument");
        UnknownCommandEvent event = new UnknownCommandEvent(null, "tp x", message);
        UnknownCommandText.apply(event);
        assertSame(message, event.message());
    }
}
