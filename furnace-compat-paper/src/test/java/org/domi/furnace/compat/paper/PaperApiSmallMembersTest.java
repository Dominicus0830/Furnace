package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Method;
import java.net.InetAddress;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.EntityType;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerLoginEvent;
import org.bukkit.plugin.EventExecutor;
import org.domi.furnace.server.entity.FishingHook;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** 작은 Paper 멤버들: 로그인 이벤트의 Component 문구·프로필, EventExecutor.create, HandlerList 목록, Keyed.key(), HumanEntity#getFishHook. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PaperApiSmallMembersTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    public static final class Handler implements org.bukkit.event.Listener {
        public static int staticHits;
        public int hits;

        public static void onStatic(AsyncPlayerPreLoginEvent e) { staticHits++; }

        public void onInstance(AsyncPlayerPreLoginEvent e) { hits++; }
    }

    @Test
    void loginEventsUseComponentMessages() throws Exception {
        var tp = server.join("Login");
        server.tick(3);
        var player = Compat.player(tp.player());
        var ip = InetAddress.getLoopbackAddress();
        var login = new PlayerLoginEvent(player, "localhost", ip);
        login.disallow(PlayerLoginEvent.Result.KICK_FULL, Component.text("full"));
        assertEquals(PlayerLoginEvent.Result.KICK_FULL, login.getResult());
        assertEquals(Component.text("full"), login.kickMessage());
        assertEquals("full", login.getKickMessage());
        login.allow();
        assertEquals(Component.empty(), login.kickMessage());

        var pre = new AsyncPlayerPreLoginEvent("Name", ip, ip, UUID.randomUUID(), false, Bukkit.createProfile(UUID.randomUUID(), "Name"), "localhost", null);
        assertEquals("Name", pre.getPlayerProfile().getName());
        pre.disallow(AsyncPlayerPreLoginEvent.Result.KICK_BANNED, Component.text("bye"));
        assertEquals(Component.text("bye"), pre.kickMessage());
        assertEquals("bye", pre.getKickMessage());
    }

    @Test
    void eventExecutorCreate() throws Exception {
        Method st = Handler.class.getMethod("onStatic", AsyncPlayerPreLoginEvent.class);
        Method in = Handler.class.getMethod("onInstance", AsyncPlayerPreLoginEvent.class);
        var ip = InetAddress.getLoopbackAddress();
        var ev = new AsyncPlayerPreLoginEvent("N", ip, ip, UUID.randomUUID(), false, Bukkit.createProfile(UUID.randomUUID(), "N"), "h", null);
        var h = new Handler();
        EventExecutor.create(st, AsyncPlayerPreLoginEvent.class).execute(null, ev);
        assertEquals(1, Handler.staticHits);
        var exec = EventExecutor.create(in, AsyncPlayerPreLoginEvent.class);
        exec.execute(h, ev);
        assertEquals(1, h.hits);
        assertTrue(exec.toString().startsWith("ASMEventExecutor['"));
    }

    @Test
    void executorChecksArguments() throws Exception {
        Method st = Handler.class.getMethod("onStatic", AsyncPlayerPreLoginEvent.class);
        assertThrows(IllegalArgumentException.class, () -> EventExecutor.create(st, PlayerLoginEvent.class));
    }

    @Test
    void handlerListsAndKeys() {
        assertFalse(HandlerList.getHandlerLists().isEmpty());
        assertEquals("minecraft:zombie", EntityType.ZOMBIE.key().asString());
        assertEquals("minecraft:speed", org.bukkit.potion.PotionEffectType.SPEED.key().asString());
        assertEquals("minecraft:farmer", org.bukkit.entity.Villager.Profession.FARMER.key().asString());
    }

    @Test
    void humanEntityFishHook() {
        var tp = server.join("Rod");
        server.tick(40);
        var bp = Compat.player(tp.player());
        var loc = tp.player().location();
        var at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
        assertNull(server.onRegion(at, bp::getFishHook));
        var sp = server.internals().players().stream().filter(p -> p.uuid().equals(bp.getUniqueId())).findFirst().orElseThrow();
        var hid = server.onRegion(at, () -> {
            var h = new FishingHook(sp, sp.currentLevel, sp.currentLevel.nextEntityId(), 0, 0);
            sp.currentLevel.addFreshEntity(h);
            return h.uuid();
        });
        assertEquals(hid, server.onRegion(at, () -> bp.getFishHook().getUniqueId()));
    }
}
