package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.player.PlayerHideEntityEvent;
import org.bukkit.event.player.PlayerShowEntityEvent;
import org.bukkit.plugin.Plugin;
import org.domi.furnace.api.packet.Packet;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.packet.clientbound.ClientboundClearTitlesPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetSubtitleTextPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetTitleTextPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetTitlesAnimationPacket;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

/**
 * Bukkit Player 의 보이기·숨기기(hidePlayer·showPlayer·hideEntity·showEntity·canSee), 낡은 BungeeCord·Paper Title 제목,
 * 문자열·BungeeCord 탭 목록 머리말·꼬리말, 눈 높이. 기대값은 Paper 1.21.1 CraftPlayer·CraftLivingEntity 바이트코드에서 옮겼다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PlayerVisibilityTitleTabTest {

    @TempDir
    static Path tmp;

    FurnaceTestServer server;
    TestPlayer tpA;
    TestPlayer tpB;
    Player a;
    Player b;
    Plugin plugin;

    @BeforeAll
    void start() throws Exception {
        RecorderPlugin.reset();
        Path jar = Jars.bukkit(tmp.resolve("recorder.jar"), """
                name: Recorder
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.RecorderPlugin
                api-version: '1.21'
                """, Map.of("config.yml", "a: 1\n"), RecorderPlugin.class);
        server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tpA = server.join("Ann");
        tpB = server.join("Bob");
        server.tick(3);
        a = Compat.player(tpA.player());
        b = Compat.player(tpB.player());
        plugin = Bukkit.getPluginManager().getPlugin("Recorder");
        assertNotNull(plugin);
    }

    @AfterAll
    void stop() { server.close(); }

    private static <T extends Event> List<T> seen(Class<T> type) {
        return RecorderPlugin.SEEN.stream().filter(type::isInstance).map(type::cast).toList();
    }

    @Test
    void hideAndShowFollowPaperRules() {
        RecorderPlugin.SEEN.clear();
        assertTrue(a.canSee(b));
        assertTrue(a.canSee((org.bukkit.entity.Entity) a), "자기 자신은 늘 보인다");

        a.hidePlayer(plugin, b);
        assertFalse(a.canSee(b));
        assertTrue(b.canSee(a), "숨김은 한쪽만");
        List<PlayerHideEntityEvent> hides = seen(PlayerHideEntityEvent.class);
        assertEquals(1, hides.size(), RecorderPlugin.SEEN.toString());
        assertEquals(a, hides.get(0).getPlayer());
        assertEquals(b, hides.get(0).getEntity());

        a.hidePlayer(plugin, b);   // 이미 숨김 — 사건 없음
        assertEquals(1, seen(PlayerHideEntityEvent.class).size());

        a.hidePlayer(b);   // 플러그인 없는 숨김이 따로 걸린다
        a.showPlayer(plugin, b);
        assertFalse(a.canSee(b), "플러그인 없는 숨김이 남아 있다");
        assertTrue(seen(PlayerShowEntityEvent.class).isEmpty());
        a.showPlayer(b);
        assertTrue(a.canSee(b));
        assertEquals(1, seen(PlayerShowEntityEvent.class).size());

        a.hidePlayer(plugin, a);   // 자기 자신은 아무 일도 없다
        assertTrue(a.canSee((org.bukkit.entity.Entity) a));

        var nul = assertThrows(IllegalArgumentException.class, () -> a.hideEntity(null, b));
        assertEquals("Plugin cannot be null", nul.getMessage());
        var none = assertThrows(IllegalArgumentException.class, () -> a.hideEntity(plugin, null));
        assertEquals("Entity hidden cannot be null", none.getMessage());
        var noneShow = assertThrows(IllegalArgumentException.class, () -> a.showEntity(plugin, null));
        assertEquals("Entity show cannot be null", noneShow.getMessage());
    }

    private List<Packet> titlePackets() {
        tpA.flushReceived();
        return tpA.received().stream()
                .filter(p -> p instanceof ClientboundSetTitlesAnimationPacket || p instanceof ClientboundSetTitleTextPacket
                        || p instanceof ClientboundSetSubtitleTextPacket || p instanceof ClientboundClearTitlesPacket)
                .toList();
    }

    @Test
    void paperTitleSendsTimesSubtitleTitle() {
        tpA.clearReceived();
        a.sendTitle(new com.destroystokyo.paper.Title("§a위", "아래"));
        tpA.awaitPacket(PacketTypes.Clientbound.SET_TITLE_TEXT, p -> true);
        List<Packet> seq = titlePackets();
        assertEquals(3, seq.size(), seq.toString());
        assertEquals(new ClientboundSetTitlesAnimationPacket(20, 200, 20), seq.get(0), "Paper Title 기본 시간");
        assertEquals("아래", ((ClientboundSetSubtitleTextPacket) seq.get(1)).text().plainText());
        assertEquals("위", ((ClientboundSetTitleTextPacket) seq.get(2)).text().plainText());

        tpA.clearReceived();
        a.sendTitle(com.destroystokyo.paper.Title.builder().title("만").fadeIn(1).stay(2).fadeOut(3).build());
        tpA.awaitPacket(PacketTypes.Clientbound.SET_TITLE_TEXT, p -> true);
        seq = titlePackets();
        assertEquals(3, seq.size(), "부제가 없으면 빈 부제를 보낸다: " + seq);
        assertEquals("", ((ClientboundSetSubtitleTextPacket) seq.get(1)).text().plainText());

        tpA.clearReceived();
        a.updateTitle(new com.destroystokyo.paper.Title("만"));
        tpA.awaitPacket(PacketTypes.Clientbound.SET_TITLE_TEXT, p -> true);
        assertEquals(2, titlePackets().size(), "updateTitle 은 부제가 없으면 보내지 않는다");

        tpA.clearReceived();
        a.showTitle(new BaseComponent[] {new TextComponent("t")}, new BaseComponent[] {new TextComponent("s")}, 4, 5, 6);
        tpA.awaitPacket(PacketTypes.Clientbound.SET_TITLE_TEXT, p -> true);
        seq = titlePackets();
        assertEquals(List.of(new ClientboundSetTitlesAnimationPacket(4, 5, 6)), seq.subList(0, 1));
        assertEquals("s", ((ClientboundSetSubtitleTextPacket) seq.get(1)).text().plainText());
        assertEquals("t", ((ClientboundSetTitleTextPacket) seq.get(2)).text().plainText());

        tpA.clearReceived();
        a.hideTitle();
        assertEquals(new ClientboundClearTitlesPacket(false), tpA.awaitPacket(PacketTypes.Clientbound.CLEAR_TITLES, p -> true));

        assertThrows(NullPointerException.class, () -> a.sendTitle((com.destroystokyo.paper.Title) null));
        var neg = assertThrows(IllegalArgumentException.class, () -> new com.destroystokyo.paper.Title("x", null, -1, 0, 0));
        assertEquals("Negative fadeIn: -1", neg.getMessage());
        var unset = assertThrows(IllegalStateException.class, () -> com.destroystokyo.paper.Title.builder().build());
        assertEquals("Title not specified", unset.getMessage());
    }

    @Test
    void legacyTabListHeaderFooter() {
        tpA.clearReceived();
        a.setPlayerListHeaderFooter("§c머리", null);
        assertEquals("§c머리", a.getPlayerListHeader());
        assertNull(a.getPlayerListFooter());
        a.setPlayerListFooter("꼬리");
        assertEquals("§c머리", a.getPlayerListHeader(), "다른 쪽은 그대로");
        assertEquals("꼬리", a.getPlayerListFooter());
        a.setPlayerListHeaderFooter(new TextComponent("bh"), new TextComponent("bf"));
        assertEquals("bh", PlainTextComponentSerializer.plainText().serialize(a.playerListHeader()));
        assertEquals("bf", PlainTextComponentSerializer.plainText().serialize(a.playerListFooter()));
        a.setPlayerListHeader(null);
        assertNull(a.playerListHeader());
        tpA.flushReceived();
        assertEquals(4, tpA.received(PacketTypes.Clientbound.TAB_LIST).size(), "바꿀 때마다 둘 다 다시 보낸다");
        a.sendPlayerListHeaderAndFooter(Component.empty(), Component.empty());
    }

    @Test
    void eyeLocationAddsCurrentEyeHeight() {
        double eye = server.onGlobal(() -> a.getEyeHeight());
        assertEquals(1.62, eye, 1e-6, "서 있는 플레이어 눈 높이");
        assertEquals(eye, a.getEyeHeight(true), 1e-6, "Paper 도 ignorePose 를 보지 않는다");
        var feet = a.getLocation();
        var eyes = a.getEyeLocation();
        assertEquals(feet.getY() + eye, eyes.getY(), 1e-6);
        assertEquals(feet.getYaw(), eyes.getYaw());
    }
}
