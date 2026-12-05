package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.util.List;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import net.kyori.adventure.title.TitlePart;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Team;
import org.domi.furnace.api.packet.GenericPacket;
import org.domi.furnace.api.packet.Packet;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.packet.clientbound.ClientboundClearTitlesPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetSubtitleTextPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetTitleTextPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetTitlesAnimationPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSoundPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSystemChatPacket;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/**
 * Paper 처럼 Bukkit 보내는 쪽이 Adventure Audience 다: 컴포넌트 메시지·MiniMessage·액션바·제목·탭 목록·소리, 팀·서버·월드에 보내기.
 * 기대값은 Paper 1.21.1 CraftPlayer·CraftTeam·CraftServer 본문(패킷 순서·시간 틱 환산·마지막 머리말 기억·접속한 팀원만)에서 옮겼다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitAdventureAudienceTest {

    FurnaceTestServer server;
    TestPlayer tp;
    Player player;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("Aud");
        server.tick(3);
        player = Compat.player(tp.player());
    }

    @AfterAll
    void stop() { server.close(); }

    private static final String RED_HI = "{\"text\":\"hi\",\"color\":\"red\"}";

    @Test
    void playerAndConsoleAreAudiences() {
        assertInstanceOf(Audience.class, player);
        assertInstanceOf(Audience.class, Bukkit.getConsoleSender());
        assertEquals(Component.text("Aud"), player.name());
    }

    @Test
    void componentMessageKeepsFormatting() {
        tp.clearReceived();
        player.sendMessage(Component.text("hi", NamedTextColor.RED));
        ClientboundSystemChatPacket p = tp.awaitPacket(PacketTypes.Clientbound.SYSTEM_CHAT, x -> x.message().plainText().equals("hi"));
        assertFalse(p.actionBar());
        assertEquals(RED_HI, p.message().toJson());

        tp.clearReceived();
        player.sendRichMessage("<red>hi");
        assertEquals(RED_HI, tp.awaitPacket(PacketTypes.Clientbound.SYSTEM_CHAT, x -> x.message().plainText().equals("hi")).message().toJson());

        tp.clearReceived();
        player.sendPlainMessage("<red>plain");
        assertEquals("<red>plain", tp.awaitPacket(PacketTypes.Clientbound.SYSTEM_CHAT, x -> x.message().plainText().contains("plain")).message().plainText());
    }

    @Test
    void actionBar() {
        tp.clearReceived();
        player.sendActionBar(Component.text("bar"));
        assertEquals("bar", tp.awaitPacket(PacketTypes.Clientbound.SET_ACTION_BAR_TEXT, x -> true).text().plainText());
    }

    @Test
    void titleSendsTimesSubtitleTitleInOrder() {
        tp.clearReceived();
        player.showTitle(Title.title(Component.text("top"), Component.text("bottom"),
                Title.Times.times(Duration.ofSeconds(1), Duration.ofMillis(2_049), Duration.ofSeconds(3))));
        tp.awaitPacket(PacketTypes.Clientbound.SET_TITLE_TEXT, x -> true);
        List<Packet> seq = tp.received().stream()
                .filter(p -> p instanceof ClientboundSetTitlesAnimationPacket || p instanceof ClientboundSetTitleTextPacket
                        || p instanceof ClientboundSetSubtitleTextPacket)
                .toList();
        assertEquals(3, seq.size(), seq.toString());
        assertEquals(new ClientboundSetTitlesAnimationPacket(20, 40, 60), seq.get(0), "밀리초 / 50 내림");
        assertEquals("bottom", ((ClientboundSetSubtitleTextPacket) seq.get(1)).text().plainText());
        assertEquals("top", ((ClientboundSetTitleTextPacket) seq.get(2)).text().plainText());

        tp.clearReceived();
        player.sendTitlePart(TitlePart.SUBTITLE, Component.text("only"));
        assertEquals("only", tp.awaitPacket(PacketTypes.Clientbound.SET_SUBTITLE_TEXT, x -> true).text().plainText());
        assertThrows(NullPointerException.class, () -> player.sendTitlePart(TitlePart.TITLE, null));

        tp.clearReceived();
        player.clearTitle();
        assertEquals(new ClientboundClearTitlesPacket(false), tp.awaitPacket(PacketTypes.Clientbound.CLEAR_TITLES, x -> true));
    }

    @Test
    void playerListRemembersOtherHalf() {
        var cp = (org.bukkit.craftbukkit.entity.CraftPlayer) player;
        tp.clearReceived();
        player.sendPlayerListHeader(Component.text("head"));
        player.sendPlayerListFooter(Component.text("foot"));
        assertEquals(Component.text("head"), cp.playerListHeader());
        assertEquals(Component.text("foot"), cp.playerListFooter());
        tp.flushReceived();
        List<GenericPacket> tabs = tp.received(PacketTypes.Clientbound.TAB_LIST);
        assertEquals(2, tabs.size(), "바꿀 때마다 둘 다 다시 보낸다");
    }

    @Test
    void adventureSoundUsesSeedAndSource() {
        tp.clearReceived();
        player.playSound(net.kyori.adventure.sound.Sound.sound().type(net.kyori.adventure.key.Key.key("minecraft:entity.experience_orb.pickup"))
                .source(net.kyori.adventure.sound.Sound.Source.PLAYER).volume(0.5F).pitch(1.5F).seed(42L).build(), 1, 2, 3);
        ClientboundSoundPacket s = tp.awaitPacket(PacketTypes.Clientbound.SOUND, x -> x.seed() == 42L);
        assertEquals(0.5F, s.volume());
        assertEquals(1.5F, s.pitch());
        assertEquals(2.0, s.y());

        net.kyori.adventure.sound.Sound.Emitter other = new net.kyori.adventure.sound.Sound.Emitter() {};
        var e = assertThrows(IllegalArgumentException.class, () -> player.playSound(
                net.kyori.adventure.sound.Sound.sound(net.kyori.adventure.key.Key.key("minecraft:entity.experience_orb.pickup"),
                        net.kyori.adventure.sound.Sound.Source.PLAYER, 1, 1), other));
        assertTrue(e.getMessage().startsWith("Sound emitter must be an Entity or self(), but was: "));
    }

    @Test
    void teamForwardsToOnlineMembersOnly() {
        Team t = server.onGlobal(() -> {
            Team team = Bukkit.getScoreboardManager().getMainScoreboard().registerNewTeam("aud_team");
            team.addEntry("Aud");
            team.addEntry("NotHere");
            return team;
        });
        try {
            List<? extends Audience> members = toList(t.audiences());
            assertEquals(List.of(player), members);
            tp.clearReceived();
            t.sendMessage(Component.text("team"));
            tp.awaitPacket(PacketTypes.Clientbound.SYSTEM_CHAT, x -> x.message().plainText().equals("team"));
        } finally {
            server.onGlobal(() -> { t.unregister(); return null; });
        }
    }

    @Test
    void serverAndWorldForward() {
        List<? extends Audience> all = toList(Bukkit.getServer().audiences());
        assertTrue(all.contains(Bukkit.getConsoleSender()));
        assertTrue(all.contains(player));
        assertTrue(toList(player.getWorld().audiences()).contains(player));

        tp.clearReceived();
        Bukkit.getServer().sendMessage(Component.text("everyone"));
        tp.awaitPacket(PacketTypes.Clientbound.SYSTEM_CHAT, x -> x.message().plainText().equals("everyone"));
    }

    @Test
    void permissionBroadcastGoesToSubscribers() {
        boolean wasOp = player.isOp();
        player.setOp(true);
        try {
            Bukkit.getPluginManager().subscribeToPermission("furnace.test.audience", player);
            tp.clearReceived();
            assertEquals(1, Bukkit.broadcast(Component.text("perm"), "furnace.test.audience"));
            tp.awaitPacket(PacketTypes.Clientbound.SYSTEM_CHAT, x -> x.message().plainText().equals("perm"));
            assertEquals(0, Bukkit.broadcast(Component.text("nobody"), "furnace.test.nobody"), "구독자가 없으면 아무도 받지 않는다");
        } finally {
            Bukkit.getPluginManager().unsubscribeFromPermission("furnace.test.audience", player);
            player.setOp(wasOp);
        }
    }

    private static <T> List<T> toList(Iterable<T> it) {
        List<T> out = new java.util.ArrayList<>();
        it.forEach(out::add);
        return out;
    }
}
