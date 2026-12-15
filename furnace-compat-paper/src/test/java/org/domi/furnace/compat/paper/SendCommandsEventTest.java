package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.destroystokyo.paper.event.brigadier.AsyncPlayerSendCommandsEvent;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.domi.furnace.api.packet.GenericPacket;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Paper AsyncPlayerSendCommandsEvent: 두 번(비동기 → 동기), 플러그인이 고친 루트가 클라이언트 트리가 되고, PlayerCommandSendEvent 는 고치기 전 이름을 본다. 기준: Commands.sendAsync/runSync. */
class SendCommandsEventTest {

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

    @SuppressWarnings("unchecked")
    private static List<PacketStruct> entries(GenericPacket tree) { return (List<PacketStruct>) (List<?>) tree.get("entries"); }

    private static List<String> rootNames(GenericPacket tree) {
        List<String> out = new ArrayList<>();
        int root = (Integer) tree.get("root_index");
        for (int c : (int[]) entries(tree).get(root).get("children")) {
            @SuppressWarnings("unchecked")
            var n = (java.util.Optional<String>) entries(tree).get(c).get("name");
            out.add(n.orElse("?"));
        }
        return out;
    }

    @Test
    void firesTwiceAndTheEditedRootBecomesTheClientTree() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar()).start()) {
            List<String> seen = java.util.Collections.synchronizedList(new ArrayList<>());
            RecorderPlugin.ACTIONS.put("AsyncPlayerSendCommandsEvent", e -> {
                var ev = (AsyncPlayerSendCommandsEvent<?>) e;
                seen.add(ev.hasFiredAsync() + ":" + ev.isAsynchronous());
                @SuppressWarnings({"unchecked", "rawtypes"})
                com.mojang.brigadier.tree.RootCommandNode<io.papermc.paper.command.brigadier.CommandSourceStack> root = (com.mojang.brigadier.tree.RootCommandNode) ev.getCommandNode();
                if (!ev.hasFiredAsync()) {
                    assertTrue(root.getChild("list") != null, "바닐라 명령이 거울에 보인다");
                    root.getChildren().removeIf(n -> n.getName().equals("list"));
                } else {
                    root.addChild(LiteralArgumentBuilder.<io.papermc.paper.command.brigadier.CommandSourceStack>literal("newcmd")
                            .then(RequiredArgumentBuilder.<io.papermc.paper.command.brigadier.CommandSourceStack, Integer>argument("n", IntegerArgumentType.integer(1, 5))
                                    .executes(c -> 1)).build());
                }
            });
            RecorderPlugin.ACTIONS.put("PlayerCommandSendEvent", e -> {
                var c = (org.bukkit.event.player.PlayerCommandSendEvent) e;
                assertTrue(c.getCommands().contains("list"), "PlayerCommandSendEvent 는 고치기 전 최상위 이름을 본다(Paper bukkit 모음)");
                assertFalse(c.getCommands().contains("newcmd"));
            });
            TestPlayer tp = server.join("Dana");
            server.tick(2);
            var trees = tp.received(PacketTypes.Clientbound.COMMANDS);
            assertFalse(trees.isEmpty());
            var last = trees.get(trees.size() - 1);
            List<String> names = rootNames(last);
            assertFalse(names.contains("list"), "첫 단계에서 뺀 명령은 트리에서 빠진다: " + names);
            assertTrue(names.contains("newcmd"), "둘째 단계에서 더한 명령이 트리에 실린다: " + names);
            assertEquals("false:true", seen.get(0));
            assertEquals("true:false", seen.get(1));
        }
    }
}
