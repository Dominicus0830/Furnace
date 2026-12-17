package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.CommandSender;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** Paper Server#createCommandSender(결과 글을 받는 발신자)·getServerResourcePack·reloadData·updateResources. */
class ServerFeedbackSenderApiTest {

    @Test
    void feedbackSenderForwardsMessagesAndActsAsOperator() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            var s = org.bukkit.craftbukkit.CraftServer.INSTANCE;
            assertThrows(IllegalArgumentException.class, () -> s.createCommandSender(null));
            List<Component> got = new ArrayList<>();
            CommandSender sender = s.createCommandSender(got::add);
            assertEquals("FeedbackForwardingSender", sender.getName());
            assertTrue(sender.isOp());
            assertTrue(sender.hasPermission("minecraft.command.say"));
            assertThrows(UnsupportedOperationException.class, () -> sender.setOp(false));
            sender.sendMessage("§aplain");
            sender.sendMessage(Component.text("comp"));
            assertEquals(2, got.size());
            assertEquals("plain", PlainTextComponentSerializer.plainText().serialize(got.get(0)));
            assertEquals("comp", PlainTextComponentSerializer.plainText().serialize(got.get(1)));
            // 명령 결과도 이 발신자로 돌아온다
            got.clear();
            s.dispatchCommand(sender, "seed");
            server.tick(3);
            assertFalse(got.isEmpty(), "명령 결과 글이 feedback 으로 온다");
        }
    }

    @Test
    void serverResourcePackIsNullWithoutSettingAndDataReloadsAreCallable() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            var s = org.bukkit.craftbukkit.CraftServer.INSTANCE;
            assertNull(s.getServerResourcePack());
            assertDoesNotThrow(s::updateResources);
            assertDoesNotThrow(s::reloadData);
            server.tick(3);
        }
    }
}
