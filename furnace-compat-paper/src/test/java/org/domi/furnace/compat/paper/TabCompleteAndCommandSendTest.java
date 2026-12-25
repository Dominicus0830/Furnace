package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.domi.furnace.api.packet.GenericPacket;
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

/**
 * FAWE 가 쓰는 Paper AsyncTabCompleteEvent 와 PlayerCommandSendEvent 가 Paper 처럼 불리는지(서버 → Furnace 이벤트 → Bukkit 처리기).
 * 기준: Paper 1.21.1 ServerGamePacketListenerImpl.handleCustomCommandSuggestions0 / Commands.sendCommands.
 */
class TabCompleteAndCommandSendTest {

    @TempDir
    Path tmp;

    @BeforeEach
    void reset() { RecorderPlugin.reset(); }

    private Path recorderJar() throws Exception {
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

    /** 처리기를 action 으로 바꾸고 요청을 보낸 뒤, 그 요청의 AsyncTabCompleteEvent 처리기가 끝날 때까지 기다린다(전용 스레드 — 장벽이 덮지 못한다). */
    private static void suggestHandled(TestPlayer tp, int id, String text, java.util.function.Consumer<com.destroystokyo.paper.event.server.AsyncTabCompleteEvent> action) {
        java.util.concurrent.atomic.AtomicBoolean done = new java.util.concurrent.atomic.AtomicBoolean();
        RecorderPlugin.ACTIONS.put("AsyncTabCompleteEvent", e -> {
            try {
                action.accept((com.destroystokyo.paper.event.server.AsyncTabCompleteEvent) e);
            } finally {
                done.set(true);
            }
        });
        suggest(tp, id, text);
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (!done.get()) {
            if (System.nanoTime() - deadline > 0) throw new AssertionError("자동완성 요청 " + id + " 의 이벤트가 10초 안에 오지 않았다");
            java.util.concurrent.locks.LockSupport.parkNanos(1_000_000L);
        }
    }

    private static boolean idIs(ClientboundCommandSuggestionsPacket p, int id) { return p.id() == id; }

    private static List<String> texts(ClientboundCommandSuggestionsPacket p) {
        return p.suggestions().stream().map(ClientboundCommandSuggestionsPacket.Suggestion::text).toList();
    }

    private static List<String> rootNames(org.domi.furnace.api.packet.clientbound.ClientboundCommandsPacket tree) {
        List<String> out = new ArrayList<>();
        for (int c : tree.entries().get(tree.rootIndex()).children()) out.add(tree.entries().get(c).name().orElse("?"));
        return out;
    }

    @Test
    void handledEventSuppressesTheServerAndSendsOnlyThePluginsCompletions() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(recorderJar()).start()) {
            TestPlayer tp = server.join("Dana");
            server.tick(2);
            RecorderPlugin.ACTIONS.put("AsyncTabCompleteEvent", e -> {
                var t = (com.destroystokyo.paper.event.server.AsyncTabCompleteEvent) e;
                assertTrue(t.isAsynchronous());
                assertTrue(t.isCommand());
                assertEquals("/foo ", t.getBuffer());
                assertEquals("Dana", t.getSender().getName());
                assertEquals(null, t.getLocation());
                t.setCompletions(List.of("Beta", "alpha", "12", "-3", "+4", "007"));
            });
            suggest(tp, 7, "/foo ");
            ClientboundCommandSuggestionsPacket r = tp.awaitPacket(PacketTypes.Clientbound.COMMAND_SUGGESTIONS, p -> idIs(p, 7));
            // 바꿀 자리는 마지막 공백 뒤, 정렬은 대소문자 무시(Brigadier Suggestions.create), 정수 꼴은 정수 후보(앞의 '+' 는 문자열)
            assertEquals(5, r.start());
            assertEquals(6, texts(r).size());
            assertTrue(texts(r).containsAll(List.of("alpha", "Beta", "+4", "12", "-3", "7")), texts(r).toString());
            assertFalse(texts(r).contains("007"), "정수 꼴 후보는 정수로 낸다(Guava Ints.tryParse)");
            assertFalse(texts(r).contains("list"), "명령 트리 후보는 섞이지 않는다");
        }
    }

    @Test
    void completionTooltipsReachTheClient() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(recorderJar()).start()) {
            TestPlayer tp = server.join("Tip");
            server.tick(2);
            RecorderPlugin.ACTIONS.put("AsyncTabCompleteEvent", e -> {
                var t = (com.destroystokyo.paper.event.server.AsyncTabCompleteEvent) e;
                t.completions(List.of(com.destroystokyo.paper.event.server.AsyncTabCompleteEvent.Completion.completion("alpha",
                        net.kyori.adventure.text.Component.text("first")), com.destroystokyo.paper.event.server.AsyncTabCompleteEvent.Completion.completion("beta")));
                assertEquals(List.of("alpha", "beta"), t.getCompletions(), "문자열 보기는 후보 목록을 비춘다");
                t.getCompletions().add("gamma");
                assertEquals(3, t.completions().size());
                assertEquals(null, t.completions().get(2).tooltip());
            });
            suggest(tp, 9, "/foo ");
            ClientboundCommandSuggestionsPacket r = tp.awaitPacket(PacketTypes.Clientbound.COMMAND_SUGGESTIONS, p -> idIs(p, 9));
            assertEquals(List.of("alpha", "beta", "gamma"), texts(r));
            @SuppressWarnings("unchecked")
            var first = ((List<PacketStruct>) (List<?>) r.get("suggestions")).get(0);
            assertTrue(String.valueOf(first.get("tooltip")).contains("first"), "설명 글이 패킷에 실린다: " + first.get("tooltip"));
        }
    }

    @Test
    void unhandledEventFallsBackToTheServerAndCancelledSendsNothing() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(recorderJar()).start()) {
            TestPlayer tp = server.join("Dana");
            server.tick(2);
            // 처리기가 아무것도 안 하면 서버가 평소처럼 후보를 만든다
            suggest(tp, 1, "/lis");
            ClientboundCommandSuggestionsPacket r = tp.awaitPacket(PacketTypes.Clientbound.COMMAND_SUGGESTIONS, p -> idIs(p, 1));
            assertTrue(texts(r).contains("list"), texts(r).toString());
            // 취소 — 응답이 없다(뒤의 요청이 답을 받은 뒤에도)
            // 이벤트는 자동완성 전용 스레드(4개)에서 돌아 sendPacket 의 장벽이 덮지 못한다 — 처리기를 바꾸기 전에 앞 요청의 처리기가 끝났는지 기다린다.
            // 안 기다리면 앞 요청이 뒤 처리기("done" 채우기)로 처리돼 응답이 하나 더 온다(CI 에서 흔들림, T-160).
            tp.clearReceived();
            suggestHandled(tp, 2, "/lis", t -> t.setCancelled(true));
            // 후보를 채우고 취소하면 취소가 이긴다(Paper: completions 는 빈 목록으로 본다)
            suggestHandled(tp, 3, "/lis", t -> {
                t.setCompletions(List.of("x"));
                t.setCancelled(true);
            });
            // handled 표시만 하고 후보가 없으면 빈 응답도 없다
            suggestHandled(tp, 4, "/lis", t -> t.setHandled(true));
            // 확인용: 마지막으로 후보를 채우는 요청
            suggestHandled(tp, 5, "/lis", t -> t.getCompletions().add("done"));
            tp.awaitPacket(PacketTypes.Clientbound.COMMAND_SUGGESTIONS, p -> idIs(p, 5));
            Thread.sleep(300);
            var got = tp.received(PacketTypes.Clientbound.COMMAND_SUGGESTIONS);
            assertEquals(1, got.size(), "취소·빈 handled 요청에는 응답이 없다: " + got);
        }
    }

    /** 트리는 명령 스레드 → 전역 → 명령 스레드를 거쳐 온다 — 틱 수가 아니라 도착을 기다린다. */
    private static void awaitTree(FurnaceTestServer server, TestPlayer tp) {
        server.tickUntil(() -> !tp.received(PacketTypes.Clientbound.COMMANDS).isEmpty(), "command tree sent to the client");
    }

    @Test
    void commandSendEventTrimsTheTreeAtJoinAndOnUpdate() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(recorderJar()).start()) {
            RecorderPlugin.ACTIONS.put("PlayerCommandSendEvent", e -> {
                var c = (org.bukkit.event.player.PlayerCommandSendEvent) e;
                assertTrue(c.getCommands().contains("list"), c.getCommands().toString());
                c.getCommands().remove("list");
                c.getCommands().add("not-a-command");   // 더한 이름은 무시된다
            });
            TestPlayer tp = server.join("Dana");
            awaitTree(server, tp);
            server.tick(2);
            var trees = tp.received(PacketTypes.Clientbound.COMMANDS);
            assertFalse(trees.isEmpty());
            var last = trees.get(trees.size() - 1);
            List<String> names = rootNames(last);
            assertFalse(names.contains("list"), "처리기가 뺀 명령은 트리에서 빠진다");
            assertFalse(names.contains("not-a-command"));
            assertTrue(names.contains("say") || names.contains("tell") || names.contains("give"), names.toString());
            // 쳐서 실행하는 것은 그대로다
            RecorderPlugin.SEEN.clear();
            tp.clearReceived();
            server.api().commands().updateCommands(tp.player());
            awaitTree(server, tp);
            server.tick(2);
            var later = tp.received(PacketTypes.Clientbound.COMMANDS);
            assertEquals(1, later.size());
            assertFalse(rootNames(later.get(0)).contains("list"));
            assertEquals(1, RecorderPlugin.SEEN.stream().filter(x -> x instanceof org.bukkit.event.player.PlayerCommandSendEvent).count());
        }
    }

    /** Paper: 접속 때 PlayerCommandSendEvent 는 PlayerJoinEvent 뒤에 불린다(트리 빌드 뒤 메인에서) — 검토 R1. 트리 패킷도 이벤트가 거른 한 번만 간다. */
    @Test
    void joinTimeCommandSendEventComesAfterPlayerJoinEvent() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(recorderJar()).start()) {
            RecorderPlugin.ACTIONS.put("PlayerCommandSendEvent", e -> ((org.bukkit.event.player.PlayerCommandSendEvent) e).getCommands().remove("list"));
            TestPlayer tp = server.join("Dana");
            awaitTree(server, tp);
            server.tick(4);
            int join = -1, send = -1;
            for (int i = 0; i < RecorderPlugin.SEEN.size(); i++) {
                var e = RecorderPlugin.SEEN.get(i);
                if (e instanceof org.bukkit.event.player.PlayerJoinEvent && join < 0) join = i;
                if (e instanceof org.bukkit.event.player.PlayerCommandSendEvent && send < 0) send = i;
            }
            assertTrue(join >= 0 && send >= 0, "join=" + join + " send=" + send);
            assertTrue(send > join, "PlayerJoinEvent 뒤여야 한다: join=" + join + " send=" + send);
            var trees = tp.received(PacketTypes.Clientbound.COMMANDS);
            assertEquals(1, trees.size(), "접속 트리는 한 번만(걸러서) 간다");
            assertFalse(rootNames(trees.get(0)).contains("list"));
        }
    }
}
