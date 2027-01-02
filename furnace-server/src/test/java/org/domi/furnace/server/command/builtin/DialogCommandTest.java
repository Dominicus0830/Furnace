package org.domi.furnace.server.command.builtin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.domi.furnace.server.command.arguments.ResourceOrIdArgument;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.net.protocol.play.ShowDialog;
import org.domi.furnace.server.dialog.Dialogs;
import org.junit.jupiter.api.Test;

class DialogCommandTest {

    @Test
    void argumentReadsIdOrDefinition() throws Exception {
        var arg = ResourceOrIdArgument.dialog();
        assertEquals("minecraft:server_links", arg.parse(new StringReader("server_links")).id());
        var inline = arg.parse(new StringReader("{type:'notice',title:'x'}"));
        assertEquals("minecraft:notice", inline.dialog().getString("type"));
        assertEquals("argument.resource_or_id.no_such_element", key(() -> arg.parse(new StringReader("nope"))));
        assertEquals("argument.resource_or_id.failed_to_parse", key(() -> arg.parse(new StringReader("{type:'notice'}"))));
    }

    @Test
    void packetForm() {
        ShowDialog byId = Dialogs.byId("server_links");
        assertTrue(byId.registryId() >= 0);
        ByteBuf buf = Unpooled.buffer();
        byId.write(buf);
        assertEquals(byId.registryId() + 1, buf.readByte());
        assertEquals(0, buf.readableBytes());
        buf.release();
    }

    private interface Parse { void run() throws CommandSyntaxException; }

    private static String key(Parse p) {
        try {
            p.run();
        } catch (CommandSyntaxException e) {
            return e.getRawMessage().translationKey();
        }
        return "";
    }
}
