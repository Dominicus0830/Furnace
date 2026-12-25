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
        List<org.domi.furnace.api.packet.clientbound.ClientboundTabListPacket> tabs = tp.received(PacketTypes.Clientbound.TAB_LIST);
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

    /** Paper BossBarImplementationImpl: 처음 보일 때 ADD, 바꾸면 보는 사람에게 갱신, 마지막 사람이 숨기면 REMOVE·듣는 이 뗌. */
    @Test
    void adventureBossBarFollowsPaper() {
        net.kyori.adventure.bossbar.BossBar bar = net.kyori.adventure.bossbar.BossBar.bossBar(Component.text("boss"), 0.5f,
                net.kyori.adventure.bossbar.BossBar.Color.RED, net.kyori.adventure.bossbar.BossBar.Overlay.NOTCHED_10);
        tp.clearReceived();
        player.showBossBar(bar);
        assertEquals("ADD", op(tp.awaitPacket(PacketTypes.Clientbound.BOSS_EVENT, g -> "ADD".equals(op(g)))));
        assertTrue(toList(player.activeBossBars()).contains(bar));
        assertEquals(List.of(player), toList(bar.viewers()));

        bar.progress(0.25f);
        var upd = tp.awaitPacket(PacketTypes.Clientbound.BOSS_EVENT, g -> "UPDATE_PROGRESS".equals(op(g)));
        assertEquals(0.25f, ((org.domi.furnace.api.packet.PacketStruct) upd.get("operation")).get("progress"));
        bar.name(Component.text("renamed"));
        tp.awaitPacket(PacketTypes.Clientbound.BOSS_EVENT, g -> "UPDATE_NAME".equals(op(g)));

        player.hideBossBar(bar);
        tp.awaitPacket(PacketTypes.Clientbound.BOSS_EVENT, g -> "REMOVE".equals(op(g)));
        assertTrue(toList(player.activeBossBars()).isEmpty());
        assertTrue(toList(bar.viewers()).isEmpty());
        tp.clearReceived();
        bar.progress(0.75f);   // 아무도 안 보면 듣는 이가 떨어져 있다 — 패킷 없음
        player.sendMessage(Component.text("bar-end"));
        tp.awaitPacket(PacketTypes.Clientbound.SYSTEM_CHAT, x -> x.message().plainText().equals("bar-end"));
        assertTrue(tp.received(PacketTypes.Clientbound.BOSS_EVENT).isEmpty());
    }

    private static String op(org.domi.furnace.api.packet.FieldBacked g) {
        return String.valueOf(((org.domi.furnace.api.packet.PacketStruct) g.get("operation")).get("type"));
    }

    /** Paper openBook(Book): 주 손 칸(36+선택)에 서명된 책 → open_book → 원래 칸, 인벤토리는 그대로. 제목 32자 넘으면 Paper 메시지로 IAE. */
    @Test
    void openAdventureBook() {
        int slot = 36 + player.getInventory().getHeldItemSlot();
        tp.clearReceived();
        player.openBook(net.kyori.adventure.inventory.Book.book(Component.text("Title"), Component.text("Me"),
                Component.text("page one", NamedTextColor.RED), Component.text("page two")));
        server.tick();   // 패킷은 플레이어 소유 스레드에서 나간다
        var shown = tp.awaitPacket(PacketTypes.Clientbound.CONTAINER_SET_SLOT, g -> Integer.valueOf(slot).equals(g.get("slot"))
                && "minecraft:written_book".equals(((org.domi.furnace.api.item.ItemStack) g.get("item_stack")).type()));
        assertEquals(0, shown.get("container_id"));
        String content = ((org.domi.furnace.api.item.ItemStack) shown.get("item_stack")).components().get("minecraft:written_book_content");
        assertNotNull(content);
        assertTrue(content.contains("Title") && content.contains("Me") && content.contains("page one") && content.contains("page two"), content);
        tp.awaitPacket(PacketTypes.Clientbound.OPEN_BOOK, g -> true);
        tp.awaitPacket(PacketTypes.Clientbound.CONTAINER_SET_SLOT, g -> Integer.valueOf(slot).equals(g.get("slot"))
                && !"minecraft:written_book".equals(((org.domi.furnace.api.item.ItemStack) g.get("item_stack")).type()));
        assertNotEquals(org.bukkit.Material.WRITTEN_BOOK, player.getInventory().getItemInMainHand().getType());

        var e = assertThrows(IllegalArgumentException.class, () -> player.openBook(net.kyori.adventure.inventory.Book.book(
                Component.text("x".repeat(33)), Component.text("a"))));
        assertEquals("Field 'title' has a maximum length of 32 but was passed '" + "x".repeat(33) + "', which was 33 characters long.", e.getMessage());
    }

    /** Paper openBook(ItemStack): 서명된 책만 받고, 칸 → open_book → 원래 칸. */
    @Test
    void openItemStackBook() {
        var e = assertThrows(IllegalArgumentException.class, () -> player.openBook(new org.bukkit.inventory.ItemStack(org.bukkit.Material.STONE)));
        assertEquals("ItemStack Material (STONE) must be Material.WRITTEN_BOOK", e.getMessage());
        assertEquals("ItemStack cannot be null", assertThrows(IllegalArgumentException.class, () -> player.openBook((org.bukkit.inventory.ItemStack) null)).getMessage());
        int slot = 36 + player.getInventory().getHeldItemSlot();
        tp.clearReceived();
        player.openBook(new org.bukkit.inventory.ItemStack(org.bukkit.Material.WRITTEN_BOOK));
        server.tick();
        tp.awaitPacket(PacketTypes.Clientbound.CONTAINER_SET_SLOT, g -> Integer.valueOf(slot).equals(g.get("slot"))
                && "minecraft:written_book".equals(((org.domi.furnace.api.item.ItemStack) g.get("item_stack")).type()));
        tp.awaitPacket(PacketTypes.Clientbound.OPEN_BOOK, g -> true);
    }

    /** Paper setResourcePack(id, url, hash, String, force): 모두 빼고(pop 빈 칸) push. 응답은 getResourcePackStatus·hasResourcePack 에 남는다. */
    @Test
    void bukkitResourcePackFollowsPaper() {
        byte[] hash = new byte[20];
        hash[0] = (byte) 0xab;
        String url = "https://example.invalid/pack.zip";
        java.util.UUID id = java.util.UUID.nameUUIDFromBytes(url.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        tp.clearReceived();
        player.setResourcePack(url, hash, "\u00a7aplease", true);
        var pop = tp.awaitPacket(PacketTypes.Clientbound.RESOURCE_PACK_POP, g -> true);
        assertEquals(java.util.Optional.empty(), pop.get("id"));
        var push = tp.awaitPacket(PacketTypes.Clientbound.RESOURCE_PACK_PUSH, g -> id.equals(g.get("id")));
        assertEquals(url, push.get("url"));
        assertEquals("ab" + "00".repeat(19), push.get("hash"));
        assertEquals(true, push.get("required"));
        assertEquals("please", ((java.util.Optional<?>) push.get("prompt")).map(t -> ((org.domi.furnace.api.text.Text) t).plainText()).orElse(null));

        assertEquals("Resource pack hash should be 20 bytes long but was 19",
                assertThrows(IllegalArgumentException.class, () -> player.setResourcePack(url, new byte[19])).getMessage());
        assertEquals("Resource pack URL cannot be null",
                assertThrows(IllegalArgumentException.class, () -> player.setResourcePack((String) null)).getMessage());

        respond(id, 3);   // ACCEPTED
        assertEquals(org.bukkit.event.player.PlayerResourcePackStatusEvent.Status.ACCEPTED, player.getResourcePackStatus());
        assertFalse(player.hasResourcePack());
        respond(id, 0);   // SUCCESSFULLY_LOADED
        assertTrue(player.hasResourcePack());

        tp.clearReceived();
        java.util.UUID other = java.util.UUID.randomUUID();
        player.removeResourcePacks(id, other);
        tp.awaitPacket(PacketTypes.Clientbound.RESOURCE_PACK_POP, g -> java.util.Optional.of(id).equals(g.get("id")));
        tp.awaitPacket(PacketTypes.Clientbound.RESOURCE_PACK_POP, g -> java.util.Optional.of(other).equals(g.get("id")));
    }

    /** Adventure 요청: 안내 문구는 마지막 팩에만, 콜백은 응답마다(끝 상태 뒤엔 떨어짐) 전역 스레드에서. */
    @Test
    void adventureResourcePackRequestAndCallback() {
        java.util.UUID a = java.util.UUID.randomUUID(), b = java.util.UUID.randomUUID();
        List<String> seen = new java.util.concurrent.CopyOnWriteArrayList<>();
        tp.clearReceived();
        player.sendResourcePacks(net.kyori.adventure.resource.ResourcePackRequest.resourcePackRequest()
                .packs(net.kyori.adventure.resource.ResourcePackInfo.resourcePackInfo(a, java.net.URI.create("https://example.invalid/a.zip"), ""),
                        net.kyori.adventure.resource.ResourcePackInfo.resourcePackInfo(b, java.net.URI.create("https://example.invalid/b.zip"), ""))
                .prompt(Component.text("hi"))
                .replace(false)
                .callback((id, status, audience) -> seen.add(id.equals(a) + ":" + status + ":" + (audience == player)))
                .build());
        var pa = tp.awaitPacket(PacketTypes.Clientbound.RESOURCE_PACK_PUSH, g -> a.equals(g.get("id")));
        var pb = tp.awaitPacket(PacketTypes.Clientbound.RESOURCE_PACK_PUSH, g -> b.equals(g.get("id")));
        assertEquals(java.util.Optional.empty(), pa.get("prompt"));
        assertTrue(((java.util.Optional<?>) pb.get("prompt")).isPresent());
        assertTrue(tp.received(PacketTypes.Clientbound.RESOURCE_PACK_POP).isEmpty(), "replace=false 면 빼지 않는다");

        respond(a, 3);
        respond(a, 0);
        respond(a, 7);   // 끝 상태 뒤엔 콜백이 떨어져 있다
        server.tick(2);
        assertEquals(List.of("true:ACCEPTED:true", "true:SUCCESSFULLY_LOADED:true"), seen);
    }

    /** serverbound resource_pack(play 0x2B): UUID, VarInt 상태. */
    private void respond(java.util.UUID id, int action) {
        tp.sendPacket(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_RESOURCE_PACK, buf -> {
            buf.writeLong(id.getMostSignificantBits());
            buf.writeLong(id.getLeastSignificantBits());
            buf.writeByte(action);
        });
    }

    /** Paper pointers(): 플레이어 이름·UUID·언어·권한 검사, 콘솔 표시 이름. */
    @Test
    void pointersFollowPaper() {
        assertEquals(java.util.Optional.of("Aud"), player.get(net.kyori.adventure.identity.Identity.NAME));
        assertEquals(java.util.Optional.of(player.getUniqueId()), player.get(net.kyori.adventure.identity.Identity.UUID));
        assertEquals(java.util.Optional.of(player.locale()), player.get(net.kyori.adventure.identity.Identity.LOCALE));
        var checker = player.get(net.kyori.adventure.permission.PermissionChecker.POINTER).orElseThrow();
        assertEquals(net.kyori.adventure.util.TriState.NOT_SET, checker.value("furnace.test.unset.node"));
        assertEquals(player.identity(), net.kyori.adventure.identity.Identity.identity(player.getUniqueId()));
        assertTrue(Bukkit.getConsoleSender().get(net.kyori.adventure.identity.Identity.DISPLAY_NAME).isPresent());
    }

    private static <T> List<T> toList(Iterable<T> it) {
        List<T> out = new java.util.ArrayList<>();
        it.forEach(out::add);
        return out;
    }
}
