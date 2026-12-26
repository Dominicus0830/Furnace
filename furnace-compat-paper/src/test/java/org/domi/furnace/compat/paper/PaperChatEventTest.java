package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatDecorateEvent;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.chat.ChatType;
import net.kyori.adventure.chat.SignedMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Paper 채팅 단계(io.papermc.paper.adventure.ChatProcessor·ImprovedChatDecorator): 꾸밈 → 옛 AsyncPlayerChatEvent → 새 AsyncChatEvent 순서,
 * 새 이벤트의 렌더러·받는 사람·취소, 서명 메시지 보기, CraftPlayer 위장 채팅·메시지 지우기.
 */
class PaperChatEventTest {

    @TempDir
    Path tmp;

    @BeforeEach
    void reset() { RecorderPlugin.reset(); }

    private FurnaceTestServer start() throws Exception {
        Path jar = Jars.bukkit(tmp.resolve("recorder.jar"), """
                name: Recorder
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.RecorderPlugin
                api-version: '1.20'
                """, Map.of("config.yml", "a: 1\n"), RecorderPlugin.class);
        return FurnaceTestServer.builder().failFast(false).pluginJar(jar).start();
    }

    private static void listen(Listener l) { Bukkit.getPluginManager().registerEvents(l, Bukkit.getPluginManager().getPlugin("Recorder")); }

    private static String plain(Component c) { return PlainTextComponentSerializer.plainText().serialize(c); }

    private static boolean saw(TestPlayer p, String text) { return p.messageLines().stream().anyMatch(s -> s.contains(text)); }

    private static List<String> signedChatRecipients(FurnaceTestServer server) {
        List<String> got = new CopyOnWriteArrayList<>();
        server.internals().plugins().packetsImpl().listenInternal(PacketTypes.Clientbound.PLAYER_CHAT, org.domi.furnace.api.event.EventPriority.MONITOR,
                e -> got.add(e.player().name()));
        return got;
    }

    /** 옛 이벤트 처리기(가장 늦은 MONITOR 포함)가 모두 끝난 뒤 새 이벤트 — 옛 서식이 바뀌었으면 새 이벤트의 렌더러는 기본이 아니다. */
    @Test
    void legacyRunsFirstAndModernSeesItsResult() throws Exception {
        try (FurnaceTestServer server = start()) {
            TestPlayer dana = server.join("Dana");
            server.tick(2);
            List<String> log = new CopyOnWriteArrayList<>();
            listen(new Listener() {
                @EventHandler(priority = EventPriority.LOWEST)
                public void modern(AsyncChatEvent e) {
                    log.add("modern:" + plain(e.message()) + ":" + (e.renderer() instanceof ChatRenderer.Default) + ":" + e.isAsynchronous());
                }

                @EventHandler(priority = EventPriority.MONITOR)
                public void legacy(AsyncPlayerChatEvent e) {
                    log.add("legacy");
                }

                @EventHandler(priority = EventPriority.HIGHEST)
                public void legacyFormat(AsyncPlayerChatEvent e) {
                    e.setFormat("[L] %1$s: %2$s");
                    e.setMessage(e.getMessage() + "!");
                }
            });
            dana.chat("hi");
            server.tick(2);
            dana.sync();
            assertEquals(List.of("legacy", "modern:hi!:false:true"), log);
            assertTrue(saw(dana, "[L] Dana: hi!"), dana.messageLines().toString());
        }
    }

    /**
     * 낡은 동기 PlayerChatEvent: 옛 비동기 이벤트 결과(서식·내용)를 받아 주 스레드에서 불리고, 바꾼 서식·내용·받는 사람이 새 이벤트와 보내는 줄로 이어진다.
     */
    @Test
    @SuppressWarnings("deprecation")
    void legacySyncChatEventSitsBetweenLegacyAsyncAndModern() throws Exception {
        try (FurnaceTestServer server = start()) {
            TestPlayer dana = server.join("Dana"), lee = server.join("Lee");
            server.tick(2);
            List<String> log = new CopyOnWriteArrayList<>();
            listen(new Listener() {
                @EventHandler
                public void legacy(AsyncPlayerChatEvent e) {
                    e.setFormat("[A] %1$s: %2$s");
                    log.add("async");
                }

                @EventHandler
                public void sync(org.bukkit.event.player.PlayerChatEvent e) {
                    log.add("sync:" + e.getFormat() + ":" + e.getMessage() + ":" + Bukkit.isPrimaryThread() + ":" + e.getRecipients().size());
                    e.setFormat("[S] %1$s: %2$s");
                    e.setMessage(e.getMessage() + "?");
                    e.getRecipients().removeIf(p -> p.getName().equals("Lee"));
                }

                @EventHandler
                public void modern(AsyncChatEvent e) {
                    log.add("modern:" + plain(e.message()) + ":" + e.viewers().size());
                }
            });
            dana.chat("hey");
            server.tick(2);
            dana.sync();
            lee.sync();
            assertEquals(List.of("async", "sync:[A] %1$s: %2$s:hey:true:2", "modern:hey?:2"), log);
            assertTrue(saw(dana, "[S] Dana: hey?"), dana.messageLines().toString());
            assertFalse(saw(lee, "hey"), lee.messageLines().toString());
        }
    }

    /** 새 이벤트의 받는 사람마다 렌더러 — 뺀 사람은 받지 않고, 렌더러는 받는 사람을 안다. */
    @Test
    void viewerAwareRendererAndViewers() throws Exception {
        try (FurnaceTestServer server = start()) {
            TestPlayer dana = server.join("Dana"), lee = server.join("Lee"), kim = server.join("Kim");
            server.tick(2);
            listen(new Listener() {
                @EventHandler
                public void on(AsyncChatEvent e) {
                    assertTrue(e.viewers().contains(Bukkit.getConsoleSender()), "콘솔도 받는 사람");
                    assertEquals(4, e.viewers().size());
                    e.viewers().removeIf(a -> a instanceof Player p && p.getName().equals("Lee"));
                    e.renderer((source, name, message, viewer) -> Component.text("to " + (viewer instanceof Player p ? p.getName() : "console") + ": ")
                            .append(name).append(Component.text(" > ")).append(message));
                }
            });
            dana.chat("yo");
            server.tick(2);
            dana.sync();
            lee.sync();
            kim.sync();
            assertTrue(saw(dana, "to Dana: Dana > yo"), dana.messageLines().toString());
            assertTrue(saw(kim, "to Kim: Dana > yo"), kim.messageLines().toString());
            assertFalse(saw(lee, "yo"), lee.messageLines().toString());
        }
    }

    /** 옛 이벤트가 취소한 채팅을 새 이벤트가 풀 수 있다(Paper 는 취소 상태를 넘겨준다). 서명 메시지 보기는 원문·서명 없음·보낸 사람. */
    @Test
    void modernCanUncancelAndSeesSignedView() throws Exception {
        try (FurnaceTestServer server = start()) {
            TestPlayer dana = server.join("Dana"), lee = server.join("Lee");
            server.tick(2);
            var got = signedChatRecipients(server);
            SignedMessage[] seen = new SignedMessage[1];
            listen(new Listener() {
                @EventHandler
                public void legacy(AsyncPlayerChatEvent e) { e.setCancelled(true); }

                @EventHandler(ignoreCancelled = false)
                public void modern(AsyncChatEvent e) {
                    assertTrue(e.isCancelled());
                    seen[0] = e.signedMessage();
                    e.setCancelled(false);
                }
            });
            dana.chat("back");
            server.tick(2);
            dana.sync();
            lee.sync();
            assertTrue(got.containsAll(List.of("Dana", "Lee")), got.toString());
            assertNotNull(seen[0]);
            assertEquals("back", seen[0].message());
            assertEquals(dana.uuid(), seen[0].identity().uuid());
            assertFalse(seen[0].isSystem());
        }
    }

    /** AsyncChatDecorateEvent 의 결과가 서명 안 된 내용이 되고 새 이벤트의 originalMessage 다. 취소하면 꾸미지 않는다. */
    @Test
    void decorateEventFeedsTheChat() throws Exception {
        try (FurnaceTestServer server = start()) {
            TestPlayer dana = server.join("Dana");
            server.tick(2);
            List<String> log = new CopyOnWriteArrayList<>();
            listen(new Listener() {
                @EventHandler
                public void decorate(AsyncChatDecorateEvent e) {
                    log.add("decorate:" + e.player().getName() + ":" + plain(e.originalMessage()));
                    if (plain(e.originalMessage()).equals("skip")) e.setCancelled(true);
                    e.result(Component.text("<<").append(e.originalMessage()).append(Component.text(">>")));
                }

                @EventHandler
                public void modern(AsyncChatEvent e) {
                    log.add("modern:" + plain(e.originalMessage()) + ":" + plain(e.message()) + ":"
                            + (e.signedMessage().unsignedContent() == null ? "-" : plain(e.signedMessage().unsignedContent())));
                }
            });
            dana.chat("pretty");
            server.tick(2);
            dana.chat("skip");
            server.tick(2);
            dana.sync();
            assertEquals(List.of("decorate:Dana:pretty", "modern:<<pretty>>:<<pretty>>:<<pretty>>", "decorate:Dana:skip", "modern:skip:skip:-"), log);
        }
    }

    /** 플레이어·콘솔이 아닌 받는 사람(플러그인 Audience)은 서명 메시지 보기로 받는다 — 그것을 플레이어에게 넘기면 서명 채팅이 간다. */
    @Test
    void foreignAudienceGetsTheSignedView() throws Exception {
        try (FurnaceTestServer server = start()) {
            TestPlayer dana = server.join("Dana"), lee = server.join("Lee");
            server.tick(2);
            var got = signedChatRecipients(server);
            List<String> relay = new CopyOnWriteArrayList<>();
            Audience spy = new Audience() {
                @Override
                public void sendMessage(SignedMessage message, ChatType.Bound boundChatType) {
                    relay.add(message.message() + ":" + boundChatType.type().key().asString() + ":" + plain(boundChatType.name()));
                    Bukkit.getPlayerExact("Lee").sendMessage(message, boundChatType);
                }
            };
            listen(new Listener() {
                @EventHandler
                public void on(AsyncChatEvent e) {
                    e.viewers().removeIf(a -> a instanceof Player p && p.getName().equals("Lee"));
                    e.viewers().add(spy);
                }
            });
            dana.chat("psst");
            server.tick(2);
            dana.sync();
            lee.sync();
            assertEquals(List.of("psst:minecraft:chat:Dana"), relay);
            assertEquals(1, got.stream().filter("Lee"::equals).count(), "Lee 는 다리로 한 번 받는다: " + got);
        }
    }

    /**
     * Paper 내장 팩의 paper:raw 가 레지스트리에 있으면(실서버) 렌더러를 바꾼 채팅은 Paper 처럼 받는 사람마다 그 줄을 서명 안 된 내용으로 실은 서명 채팅이다
     * — 시스템 메시지가 아니다. 시험 서버는 데이터 팩을 읽지 않으므로 그 항목을 직접 단다.
     */
    @Test
    void renderedChatIsSignedChatWithPaperRaw() throws Exception {
        var nbt = new org.domi.furnace.server.net.io.nbt.NbtCompound();
        var chat = new org.domi.furnace.server.net.io.nbt.NbtCompound();
        chat.putString("translation_key", "%s");
        nbt.put("chat", chat);
        nbt.put("narration", chat);
        try (FurnaceTestServer server = start()) {
            var base = org.domi.furnace.server.net.registry.RegistrySet.current();   // 서버 시작이 거는 것 위에
            org.domi.furnace.server.net.registry.RegistrySet.install(base.withExtras(List.of(
                    new org.domi.furnace.server.net.registry.RegistrySet.Extra("minecraft:chat_type", "paper:raw", nbt))));
            TestPlayer dana = server.join("Dana"), lee = server.join("Lee");
            server.tick(2);
            var got = signedChatRecipients(server);
            dana.clearMessages();
            lee.clearMessages();
            listen(new Listener() {
                @EventHandler
                public void on(AsyncChatEvent e) {
                    e.renderer((source, name, message, viewer) -> Component.text("[x] ").append(name).append(Component.text(": ")).append(message));
                }
            });
            dana.chat("signed");
            server.tick(2);
            dana.sync();
            lee.sync();
            assertTrue(got.containsAll(List.of("Dana", "Lee")), "서명 채팅으로 간다: " + got + " " + dana.messageLines());
            assertFalse(saw(dana, "signed") || saw(lee, "signed"), "시스템 메시지로는 가지 않는다");
        } finally {
            org.domi.furnace.server.net.registry.RegistrySet.install(null);
        }
    }

    /** CraftPlayer: 위장 채팅(채팅 타입 장식), 모르는 채팅 타입은 Paper 처럼 던짐, 메시지 지우기는 256바이트 서명만. */
    @Test
    void disguisedChatAndDeleteMessage() throws Exception {
        try (FurnaceTestServer server = start()) {
            TestPlayer dana = server.join("Dana");
            server.tick(2);
            Player p = Bukkit.getPlayerExact("Dana");
            p.sendMessage(Component.text("beep"), ChatType.SAY_COMMAND.bind(Component.text("Bot")));
            var packet = dana.awaitPacket(PacketTypes.Clientbound.DISGUISED_CHAT, x -> true);
            assertTrue(packet.toString().contains("beep"), packet.toString());
            var err = assertThrows(IllegalStateException.class,
                    () -> p.sendMessage(Component.text("x"), ChatType.chatType(net.kyori.adventure.key.Key.key("test", "nope")).bind(Component.text("n"))));
            assertTrue(err.getMessage().contains("test:nope"), err.getMessage());
            assertThrows(IllegalStateException.class, () -> p.deleteMessage(SignedMessage.signature(new byte[3])));
            p.deleteMessage(SignedMessage.signature(new byte[256]));
            assertNotNull(dana.awaitPacket(PacketTypes.Clientbound.DELETE_CHAT, x -> true));
            // 시스템 서명 메시지는 서명 안 된 내용(없으면 원문)을 위장 채팅으로
            dana.clearReceived();
            p.sendMessage(SignedMessage.system("plain", Component.text("shown")), ChatType.CHAT.bind(Component.text("Sys")));
            var sys = dana.awaitPacket(PacketTypes.Clientbound.DISGUISED_CHAT, x -> true);
            assertTrue(sys.toString().contains("shown"), sys.toString());
            assertInstanceOf(ChatRenderer.Default.class, ChatRenderer.defaultRenderer());
        }
    }

    /** 명령의 메시지 인자 꾸밈(Paper MessageArgument): 처리기 목록이 채팅 꾸밈과 따로이고, 바꾼 글이 나가며, 취소하면 원래 글, 콘솔이면 플레이어가 없다. */
    @Test
    void commandMessagesAreDecoratedThroughTheirOwnEvent() throws Exception {
        try (FurnaceTestServer server = start()) {
            TestPlayer dana = server.join("Dana");
            server.tick(2);
            List<String> log = new CopyOnWriteArrayList<>();
            listen(new Listener() {
                @EventHandler
                public void command(io.papermc.paper.event.player.AsyncChatCommandDecorateEvent e) {
                    log.add((e.player() == null ? "-" : e.player().getName()) + ":" + plain(e.originalMessage()) + ":" + e.isAsynchronous());
                    e.result(Component.text("<" + plain(e.result()) + ">"));
                    if (plain(e.originalMessage()).equals("keep")) e.setCancelled(true);
                }

                @EventHandler
                public void chat(AsyncChatDecorateEvent e) { log.add("chat"); }
            });
            dana.command("me waves");
            await(server, () -> unsignedChat(dana, "<waves>"));
            assertTrue(unsignedChat(dana, "<waves>"), dana.received(PacketTypes.Clientbound.PLAYER_CHAT).toString());
            server.execute("say hello");
            await(server, () -> disguised(dana, "<hello>"));
            assertTrue(disguised(dana, "<hello>"), dana.received(PacketTypes.Clientbound.DISGUISED_CHAT).toString());
            server.execute("say keep");
            await(server, () -> disguised(dana, "keep"));
            assertTrue(disguised(dana, "keep") && !disguised(dana, "<keep>"), dana.received(PacketTypes.Clientbound.DISGUISED_CHAT).toString());
            assertEquals(List.of("Dana:waves:true", "-:hello:true", "-:keep:true"), log);
        }
    }

    /** 콘솔 명령의 메시지는 위장 채팅 패킷으로 온다. */
    private static boolean disguised(TestPlayer p, String text) {
        return p.received(PacketTypes.Clientbound.DISGUISED_CHAT).stream().anyMatch(x -> x.toString().contains(text));
    }

    /** 1.20.1 은 플레이어가 친 명령의 메시지를 서명이 없어도 플레이어 채팅으로 보내고, 꾸민 글은 서명되지 않은 내용 칸에 싣는다. */
    private static boolean unsignedChat(TestPlayer p, String text) {
        return p.received(PacketTypes.Clientbound.PLAYER_CHAT).stream().anyMatch(x -> x.unsignedContent().toString().contains(text));
    }

    private static void await(FurnaceTestServer server, java.util.function.BooleanSupplier done) throws Exception {
        for (int i = 0; i < 100 && !done.getAsBoolean(); i++) {
            server.tick();
            Thread.sleep(10);
        }
    }
}
