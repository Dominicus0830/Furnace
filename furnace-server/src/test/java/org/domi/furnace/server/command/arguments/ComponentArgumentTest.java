package org.domi.furnace.server.command.arguments;

import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.junit.jupiter.api.Test;

class ComponentArgumentTest {

    @Test
    void invalidSelectorInsideTextIsAParseError() {
        var arg = ComponentArgument.textComponent();
        assertDoesNotThrow(() -> arg.parse(new StringReader("{\"selector\":\"@a\"}")));
        assertDoesNotThrow(() -> arg.parse(new StringReader("{\"score\":{\"name\":\"*\",\"objective\":\"o\"}}")));
        assertThrows(CommandSyntaxException.class, () -> arg.parse(new StringReader("{\"selector\":\"@x\"}")));
        assertThrows(CommandSyntaxException.class, () -> arg.parse(new StringReader("{\"text\":\"\",\"extra\":[{\"selector\":\"@x\"}]}")));
    }
}
