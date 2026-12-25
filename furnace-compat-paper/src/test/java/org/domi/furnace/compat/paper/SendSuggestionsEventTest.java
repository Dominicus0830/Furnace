package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.destroystokyo.paper.event.brigadier.AsyncPlayerSendSuggestionsEvent;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.domi.furnace.api.packet.clientbound.ClientboundCommandSuggestionsPacket;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Paper AsyncPlayerSendSuggestionsEvent: 서버 후보 길(동기)과 AsyncTabCompleteEvent 후보 길(비동기), 후보 바꾸기·취소. 기준: ServerGamePacketListenerImpl 845·877줄. */
class SendSuggestionsEventTest {

    @TempDir
    Path tmp;

    @BeforeEach
    void reset() { RecorderPlugin.reset(); }

    private Path jar() throws Exception {
        return Jars.bukkit(tmp.resolve("recorder.jar"), """
                name: Recorder
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.RecorderPlugin
                api-version: '1.21'
                """, Map.of("config.yml", "a: 1\n"), RecorderPlugin.class);
    }

    private static void suggest(TestPlayer tp, int id, String text) {
        tp.sendPacket(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_COMMAND_SUGGESTION, b -> {
            Types.writeVarInt(b, id);
            Types.writeString(b, text);
        });
    }

    private static List<String> texts(ClientboundCommandSuggestionsPacket p) {
        return p.suggestions().stream().map(ClientboundCommandSuggestionsPacket.Suggestion::text).toList();
    }

    @Test
    void serverPathFiresSynchronouslyAndCanReplaceSuggestions() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar()).start()) {
            TestPlayer tp = server.join("Dana");
            server.tick(2);
            RecorderPlugin.ACTIONS.put("AsyncPlayerSendSuggestionsEvent", e -> {
                var ev = (AsyncPlayerSendSuggestionsEvent) e;
                assertEquals("/lis", ev.getBuffer());
                assertFalse(ev.isCancelled());
                assertTrue(ev.getSuggestions().getList().stream().anyMatch(s -> s.getText().equals("list")));
                ev.setSuggestions(new Suggestions(StringRange.between(1, 4), List.of(new Suggestion(StringRange.between(1, 4), "replaced"))));
            });
            suggest(tp, 1, "/lis");
            ClientboundCommandSuggestionsPacket r = tp.awaitPacket(PacketTypes.Clientbound.COMMAND_SUGGESTIONS, p -> p.id() == 1);
            assertEquals(List.of("replaced"), texts(r));
        }
    }

    @Test
    void emptyResultIsFiredCancelledAndCancelStopsTheReply() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar()).start()) {
            TestPlayer tp = server.join("Dana");
            server.tick(2);
            java.util.concurrent.atomic.AtomicBoolean wasCancelled = new java.util.concurrent.atomic.AtomicBoolean();
            RecorderPlugin.ACTIONS.put("AsyncPlayerSendSuggestionsEvent", e -> wasCancelled.set(((AsyncPlayerSendSuggestionsEvent) e).isCancelled()));
            suggest(tp, 2, "/zzzzqq");
            long end = System.nanoTime() + 10_000_000_000L;
            while (RecorderPlugin.SEEN.stream().noneMatch(x -> x instanceof AsyncPlayerSendSuggestionsEvent) && System.nanoTime() < end) Thread.sleep(5);
            Thread.sleep(200);
            assertTrue(wasCancelled.get(), "후보가 비면 취소된 채로 불린다");
            assertTrue(tp.received(PacketTypes.Clientbound.COMMAND_SUGGESTIONS).stream().noneMatch(p -> p.id() == 2));
        }
    }
}
