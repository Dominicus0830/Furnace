package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import com.destroystokyo.paper.ClientOption;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import org.bukkit.entity.Player;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.domi.furnace.api.packet.GenericPacket;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketTypes.Clientbound;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Paper Player 의 chat·체력 비율·탭 목록 숨김·클라이언트 설정·HAProxy 주소. */
class BukkitPlayerStateApiTest {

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

    /** 플레이어의 공통 엔티티 표시(CoreProtect 가 플레이어가 죽을 때 isCustomNameVisible 을 부른다) — 예전엔 UnsupportedFeature 였다. */
    @Test
    void commonEntityFlagsWorkOnPlayers() {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            TestPlayer dana = server.join("Dana");
            server.tick(2);
            Player p = Compat.player(dana.player());
            assertFalse(p.isCustomNameVisible());
            assertFalse(p.isSilent());
            assertTrue(p.hasGravity());
            p.setCustomNameVisible(true);
            p.setSilent(true);
            p.setGravity(false);
            server.tick(2);
            assertTrue(p.isCustomNameVisible());
            assertTrue(p.isSilent());
            assertFalse(p.hasGravity());
            p.setBodyYaw(30.0F);
            assertEquals(30.0F, p.getBodyYaw());
        }
    }

    @Test
    void chatRunsTheChatPathAndCommandsLikeTheTypedLine() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(recorderJar()).start()) {
            TestPlayer dana = server.join("Dana"), lee = server.join("Lee");
            server.tick(2);
            Player p = Compat.player(dana.player());
            List<String> chats = new CopyOnWriteArrayList<>(), commands = new CopyOnWriteArrayList<>();
            RecorderPlugin.ACTIONS.put("AsyncPlayerChatEvent", e -> chats.add(((AsyncPlayerChatEvent) e).getPlayer().getName() + ":" + ((AsyncPlayerChatEvent) e).getMessage()));
            RecorderPlugin.ACTIONS.put("PlayerCommandPreprocessEvent", e -> commands.add(((PlayerCommandPreprocessEvent) e).getMessage()));

            p.chat("hello");
            p.chat("");                 // 빈 글은 아무것도 안 한다
            p.chat("/list");
            server.tick(3);
            dana.sync();
            lee.sync();
            assertEquals(List.of("Dana:hello"), chats);
            assertEquals(List.of("/list"), commands);
            assertTrue(lee.received(Clientbound.PLAYER_CHAT).size() + lee.received(Clientbound.DISGUISED_CHAT).size() >= 1, "다른 사람도 채팅을 받는다");
            assertThrows(IllegalArgumentException.class, () -> p.chat(null));
        }
    }

    private static double maxHealthBase(org.domi.furnace.api.packet.clientbound.ClientboundUpdateAttributesPacket packet) {
        for (var a : packet.attributes()) if ("minecraft:generic.max_health".equals(a.attribute())) return a.base();
        return Double.NaN;
    }

    @Test
    void healthScaleRewritesTheHeartsPacketsOfThatPlayerOnly() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            TestPlayer tp = server.join("Rhea");
            server.tick(2);
            // 부하 때(같은 JVM 의 다른 시험과 함께) 플레이어가 아직 region 에 붙기 전이면 틱 몇 번이 그냥 지나간다.
            // 접속 때 속성 패킷은 플레이어가 region 에서 처음 틱될 때 나가므로, 그 상태(틱 수가 아니라)가 될 때까지 틱을 돈다.
            var joined = server.internals().playerByName("Rhea");
            var home = new org.domi.furnace.server.world.ChunkPos((int) Math.floor(tp.player().location().x()) >> 4, (int) Math.floor(tp.player().location().z()) >> 4);
            server.tickUntil(() -> server.internals().world().chunkReady(home, joined), "청크 준비");
            server.tickUntil(() -> joined.ownerRegion != null && tp.received().stream().anyMatch(x -> x.type() == Clientbound.UPDATE_ATTRIBUTES), "접속 속성 패킷");
            tp.awaitPacket(Clientbound.UPDATE_ATTRIBUTES, x -> true);
            Player p = Compat.player(tp.player());
            assertFalse(p.isHealthScaled());
            assertEquals(20D, p.getHealthScale());
            assertThrows(IllegalArgumentException.class, () -> p.setHealthScale(0));

            p.setHealthScale(10);
            server.tick(2);
            tp.sync();
            assertTrue(p.isHealthScaled());
            var attrs = tp.awaitPacket(Clientbound.UPDATE_ATTRIBUTES, x -> maxHealthBase(x) == 10D);
            assertEquals(p.getEntityId(), attrs.get("entity_id"));
            var health = tp.awaitPacket(Clientbound.SET_HEALTH, x -> x.health() == 10F);
            assertNotNull(health);
            assertEquals(20D, p.getHealth());   // 서버 체력은 그대로

            p.setHealthScaled(false);
            server.tick(2);
            tp.sync();
            tp.awaitPacket(Clientbound.UPDATE_ATTRIBUTES, x -> maxHealthBase(x) == 20D);
            tp.awaitPacket(Clientbound.SET_HEALTH, x -> x.health() == 20F);
        }
    }

    @Test
    void unlistAndListSendTheListedFlagAndNeedVisibility() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            TestPlayer a = server.join("Aria"), b = server.join("Bram");
            server.tick(2);
            Player pa = Compat.player(a.player()), pb = Compat.player(b.player());
            assertTrue(pa.isListed(pb));
            assertTrue(pa.unlistPlayer(pb));
            assertFalse(pa.unlistPlayer(pb));
            assertFalse(pa.isListed(pb));
            server.tick(1);
            a.awaitPacket(Clientbound.PLAYER_INFO_UPDATE, x -> x.actions().contains(
                    org.domi.furnace.api.packet.clientbound.ClientboundPlayerInfoUpdatePacket.Action.UPDATE_LISTED)
                    && !x.entries().get(0).listed());
            assertTrue(pa.listPlayer(pb));
            assertFalse(pa.listPlayer(pb));
            assertTrue(pa.isListed(pb));
            assertThrows(NullPointerException.class, () -> pa.listPlayer(null));
        }
    }

    @Test
    void clientOptionsReadWhatTheClientSent() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            TestPlayer tp = server.join("Rhea");
            server.tick(2);
            Player p = Compat.player(tp.player());
            assertInstanceOf(com.destroystokyo.paper.SkinParts.class, p.getClientOption(ClientOption.SKIN_PARTS));
            assertEquals(p.getLocale(), p.getClientOption(ClientOption.LOCALE));
            assertEquals(p.getClientViewDistance(), p.getClientOption(ClientOption.VIEW_DISTANCE));
            assertEquals(p.getMainHand(), p.getClientOption(ClientOption.MAIN_HAND));
            assertEquals(ClientOption.ChatVisibility.FULL, p.getClientOption(ClientOption.CHAT_VISIBILITY));
            assertEquals(p.isAllowingServerListings(), p.getClientOption(ClientOption.ALLOW_SERVER_LISTINGS));
            assertNotNull(p.getClientOption(ClientOption.CHAT_COLORS_ENABLED));
            assertNotNull(p.getClientOption(ClientOption.TEXT_FILTERING_ENABLED));
            assertNull(p.getHAProxyAddress());
            var parts = new com.destroystokyo.paper.PaperSkinParts(0b1000101);
            assertTrue(parts.hasCapeEnabled() && parts.hasLeftSleeveEnabled() && parts.hasHatsEnabled());
            assertFalse(parts.hasJacketEnabled() || parts.hasRightSleeveEnabled() || parts.hasLeftPantsEnabled() || parts.hasRightPantsEnabled());
        }
    }
}
