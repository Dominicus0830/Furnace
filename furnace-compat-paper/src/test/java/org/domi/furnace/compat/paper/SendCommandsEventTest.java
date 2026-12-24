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

    private static List<String> rootNames(org.domi.furnace.api.packet.clientbound.ClientboundCommandsPacket tree) {
        List<String> out = new ArrayList<>();
        for (int c : tree.entries().get(tree.rootIndex()).children()) out.add(tree.entries().get(c).name().orElse("?"));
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
            // 첫 단계는 비동기라 고친 트리가 2틱 뒤에 올 수도 있다 — 두 단계가 끝나 새 명령이 실린 트리를 기다린다
            for (int i = 0; i < 100; i++) {
                var got = tp.received(PacketTypes.Clientbound.COMMANDS);
                if (!got.isEmpty() && rootNames(got.get(got.size() - 1)).contains("newcmd")) break;
                server.tick(1);
            }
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
