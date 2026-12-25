package org.domi.furnace.compat.shimgen.o3;

import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 플러그인이 만든 플레이어를 접속시키기(Paper {@code PlayerList#placeNewPlayer}, docs/compat/plugin-made-player-2026-12-23.md 3단계) — 전체 껍데기 쪽.
 * {@link PluginNpcShellTest} 가 전체 껍데기 로더에 올려 부른다. NPC 플러그인과 같은 순서로 만들고 접속시키고 내보낸다.
 */
public final class ShimPluginNpcProbe {
    private ShimPluginNpcProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!java.util.Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    public static final class Seen implements Listener {
        public final List<String> events = new java.util.concurrent.CopyOnWriteArrayList<>();
        public volatile org.bukkit.entity.Player joined;

        @EventHandler
        public void join(PlayerJoinEvent e) {
            joined = e.getPlayer();
            events.add("join " + e.getPlayer().getName());
        }

        @EventHandler
        public void login(org.bukkit.event.player.PlayerLoginEvent e) { events.add("login " + e.getPlayer().getName()); }

        @EventHandler
        public void quit(PlayerQuitEvent e) { events.add("quit " + e.getPlayer().getName()); }
    }

    /** NPC 플러그인의 흔한 모양: tick 을 재정의해 super 뒤에 doTick 을 부른다. */
    public static final class Walking extends ServerPlayer {
        public final java.util.concurrent.atomic.AtomicInteger ticks = new java.util.concurrent.atomic.AtomicInteger();
        public final java.util.concurrent.atomic.AtomicInteger aiSteps = new java.util.concurrent.atomic.AtomicInteger();
        public volatile boolean physics;
        public final java.util.concurrent.atomic.AtomicInteger hurts = new java.util.concurrent.atomic.AtomicInteger();
        /** hurt 재정의의 흔한 쓰임: 막거나(true), super 로 넘긴다. */
        public volatile boolean shielded = true;

        public final java.util.concurrent.atomic.AtomicInteger knockbacks = new java.util.concurrent.atomic.AtomicInteger();

        // 손 shim 에는 없고 전체 껍데기(Paper 몸통)에 있는 메서드라 @Override 를 못 단다
        public void knockback(double strength, double dx, double dz, net.minecraft.world.entity.Entity attacker,
                              io.papermc.paper.event.entity.EntityKnockbackEvent.Cause cause) {
            knockbacks.incrementAndGet();   // 넉백을 막는 NPC: super 를 부르지 않는다
        }

        public final java.util.concurrent.atomic.AtomicInteger deaths = new java.util.concurrent.atomic.AtomicInteger();

        @Override
        public void die(net.minecraft.world.damagesource.DamageSource source) {
            deaths.incrementAndGet();
            super.die(source);
        }

        public volatile boolean invulnerable;

        // 손 shim 에는 없는 메서드라 @Override·super 를 못 쓴다(전체 껍데기에는 있다)
        public boolean isInvulnerableTo(net.minecraft.server.level.ServerLevel level, net.minecraft.world.damagesource.DamageSource source) {
            return invulnerable;
        }

        @Override
        public boolean hurtServer(net.minecraft.server.level.ServerLevel level, net.minecraft.world.damagesource.DamageSource source, float amount) {
            hurts.incrementAndGet();
            return !shielded && super.hurtServer(level, source, amount);
        }

        Walking(MinecraftServer server, net.minecraft.server.level.ServerLevel level, GameProfile profile) {
            super(server, level, profile, ClientInformation.createDefault());
        }

        @Override
        public void tick() {
            ticks.incrementAndGet();
            super.tick();
            if (physics) doTick();
        }

        @Override
        public void aiStep() {
            aiSteps.incrementAndGet();
            super.aiStep();
        }
    }

    private static org.domi.furnace.api.world.BlockPos at(ServerPlayer p) {
        var l = p.getBukkitEntity().getLocation();
        return new org.domi.furnace.api.world.BlockPos(l.getBlockX(), l.getBlockY(), l.getBlockZ());
    }

    /** 보내는 패킷을 적는 플러그인 접속. */
    public static final class Recording extends Connection {
        public final List<String> sent = new java.util.concurrent.CopyOnWriteArrayList<>();

        Recording() { super(PacketFlow.SERVERBOUND); }

        @Override
        public void send(net.minecraft.network.protocol.Packet<?> packet) { sent.add(packet.getClass().getSimpleName()); }
    }

    private static final java.util.Map<String, String> PLACED = new java.util.concurrent.ConcurrentHashMap<>();

    /** fakeplayer 처럼 접속 뒤에 갈아 끼우는 처리기. */
    public static final class Listening extends ServerGamePacketListenerImpl {
        public final List<String> sent = new java.util.concurrent.CopyOnWriteArrayList<>();

        Listening(MinecraftServer server, Connection connection, ServerPlayer player, CommonListenerCookie cookie) { super(server, connection, player, cookie); }

        @Override
        public void send(net.minecraft.network.protocol.Packet<?> packet) { sent.add(packet.getClass().getSimpleName()); }
    }

    /** NPC 플러그인이 하는 일: 프로필 → ServerPlayer → Connection → 처리자 → placeNewPlayer. */
    private static ServerPlayer place(String name, Location at) {
        MinecraftServer server = MinecraftServer.getServer();
        var level = ((CraftWorld) at.getWorld()).getHandle();
        var profile = new GameProfile(UUID.nameUUIDFromBytes(("npc:" + name).getBytes()), name);
        var npc = new ServerPlayer(server, level, profile, ClientInformation.createDefault());
        npc.getBukkitEntity().getInventory().setItem(3, new ItemStack(Material.STICK, 5));
        npc.absMoveTo(at.getX(), at.getY(), at.getZ(), 90.0F, 0.0F);
        var connection = new Connection(PacketFlow.SERVERBOUND);
        var cookie = CommonListenerCookie.createInitial(profile, false);
        var own = new ServerGamePacketListenerImpl(server, connection, npc, cookie);
        if (npc.connection != own) throw new AssertionError("the constructor attaches itself to the player");
        own.send(new net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket(0));   // 이어지지 않은 연결 — 조용히 버린다
        server.getPlayerList().placeNewPlayer(connection, npc, cookie);
        var placed = npc.getBukkitEntity().getLocation();
        PLACED.put(name, placed.getX() + " " + placed.getZ());
        if (!"AsyncNpc".equals(name)) npc.getBukkitEntity().teleport(new Location(at.getWorld(), at.getX(), at.getY(), at.getZ(), 90.0F, 0.0F));   // NPC 플러그인은 접속 뒤에 옮긴다(다른 스레드 것은 옮기지 않는다)
        return npc;
    }

    public static List<String> run() throws Exception {
        List<String> out = new ArrayList<>();
        var jar = org.domi.furnace.compat.paper.fixtures.Jars.bukkit(java.nio.file.Files.createTempDirectory("npc").resolve("order.jar"), "plugin.yml",
                "name: Order\nversion: '1'\nmain: org.domi.furnace.compat.paper.fixtures.OrderPlugin\napi-version: '1.21'\n",
                org.domi.furnace.compat.paper.fixtures.OrderPlugin.class);
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            Seen seen = new Seen();
            var plugin = Bukkit.getPluginManager().getPlugin("Order");
            Bukkit.getPluginManager().registerEvents(seen, plugin);
            var spawn = Bukkit.getWorlds().get(0).getSpawnLocation();
            var at = new Location(spawn.getWorld(), spawn.getX() + 4.5, spawn.getY() + 1, spawn.getZ() + 2.5);
            server.loadChunk(at.getBlockX() >> 4, at.getBlockZ() >> 4);
            server.onGlobal(() -> Bukkit.getWorlds().get(0).setGameRule(org.bukkit.GameRule.SPAWN_RADIUS, 0));

            // 전역 스레드에서 부르면 돌아올 때 접속자 목록·접속 이벤트까지 끝나 있다(Paper)
            List<Object> inside = server.onGlobal(() -> {
                ServerPlayer npc = place("GlobalNpc", at);
                var bukkit = npc.getBukkitEntity();
                return List.of(npc, bukkit.isOnline(), Bukkit.getPlayer(bukkit.getUniqueId()) == bukkit,
                        seen.events.contains("join GlobalNpc"), seen.joined == bukkit);
            });
            ServerPlayer npc = (ServerPlayer) inside.get(0);
            check(out, "online on return", true, inside.get(1));
            check(out, "Bukkit.getPlayer gives the plugin's object", true, inside.get(2));
            check(out, "join event fired before return", true, inside.get(3));
            check(out, "join event carries the plugin's object", true, inside.get(4));
            server.tick(3);
            var moved = npc.getBukkitEntity();
            for (int i = 0; i < 100 && moved.getLocation().getX() != at.getX(); i++) server.tick(1);   // 옮기기는 뒤 틱에 끝날 수 있다
            check(out, "no PlayerLoginEvent for a placed player (Paper)", false, seen.events.contains("login GlobalNpc"));
            var bukkit = npc.getBukkitEntity();
            check(out, "getHandle is the plugin's ServerPlayer", true, ((org.bukkit.craftbukkit.entity.CraftPlayer) Bukkit.getPlayer(bukkit.getUniqueId())).getHandle() == npc);
            check(out, "a new player goes to the world spawn (Paper)", (spawn.getBlockX() + 0.5) + " " + (spawn.getBlockZ() + 0.5), PLACED.get("GlobalNpc"));
            check(out, "stands where the plugin moved it", at.getX() + " " + at.getZ(), bukkit.getLocation().getX() + " " + bukkit.getLocation().getZ());
            check(out, "keeps the item set before placement", 5, bukkit.getInventory().getItem(3) == null ? 0 : bukkit.getInventory().getItem(3).getAmount());
            check(out, "NMS inventory is the live one", 5, npc.getInventory().getItem(3).getCount());
            check(out, "listed in the world", true, bukkit.getWorld().getPlayers().contains(bukkit));

            Listening listening = server.onGlobal(() -> {
                var made = new Listening(MinecraftServer.getServer(), new Connection(PacketFlow.SERVERBOUND), npc,
                        CommonListenerCookie.createInitial(npc.getGameProfile(), false));
                if (npc.connection != made) throw new AssertionError("the constructor attaches itself to the placed player");
                return made;
            });
            server.onGlobal(() -> {
                bukkit.sendMessage("hello");
                return null;
            });
            for (int i = 0; i < 100 && !listening.sent.contains("ClientboundSystemChatPacket"); i++) server.tick(1);   // 통로의 이벤트 루프를 거쳐 온다
            check(out, "server packets reach the replaced listener", true, listening.sent.contains("ClientboundSystemChatPacket"));

            server.onGlobal(() -> {
                MinecraftServer.getServer().getPlayerList().remove(npc);
                return null;
            });
            server.tick(3);
            check(out, "quit event", true, seen.events.contains("quit GlobalNpc"));
            check(out, "gone", null, Bukkit.getPlayer(bukkit.getUniqueId()));

            // 다른 스레드에서 부르면 전역 스레드가 끝낼 때까지 기다린다
            ServerPlayer other = place("AsyncNpc", at);
            check(out, "async: online on return", true, other.getBukkitEntity().isOnline());
            check(out, "async: join fired", true, seen.events.contains("join AsyncNpc"));
            server.tick(3);
            other.getBukkitEntity().kickPlayer("bye");
            for (int i = 0; i < 100 && !seen.events.contains("quit AsyncNpc"); i++) server.tick(1);
            check(out, "async: quit after kick", true, seen.events.contains("quit AsyncNpc"));
            // 4단계: 서버가 region 틱마다 tick() 을 한 번 부르고 doTick·aiStep 은 부르지 않는다
            var high = new Location(at.getWorld(), at.getX() + 3, at.getY() + 20, at.getZ());
            Walking walker = server.onGlobal(() -> {
                var profile = new GameProfile(UUID.nameUUIDFromBytes("npc:Walker".getBytes()), "Walker");
                var npc2 = new Walking(MinecraftServer.getServer(), ((CraftWorld) high.getWorld()).getHandle(), profile);
                npc2.absMoveTo(high.getX(), high.getY(), high.getZ(), 0.0F, 0.0F);
                MinecraftServer.getServer().getPlayerList().placeNewPlayer(new Connection(PacketFlow.SERVERBOUND), npc2,
                        CommonListenerCookie.createInitial(profile, false));
                npc2.getBukkitEntity().teleport(high);   // 접속은 월드 스폰에서(Paper) — 플러그인이 옮긴다
                return npc2;
            });
            for (int i = 0; i < 100 && walker.getBukkitEntity().getLocation().getX() != high.getX(); i++) server.tick(1);
            server.tick(5);
            int before = walker.ticks.get();
            server.tick(10);
            check(out, "tick() once per server tick", 10, walker.ticks.get() - before);
            check(out, "no aiStep from the server", 0, walker.aiSteps.get());
            check(out, "stays in the air without doTick", high.getY(), Math.floor(walker.getBukkitEntity().getLocation().getY() * 100) / 100 >= high.getY() - 0.2
                    ? high.getY() : walker.getBukkitEntity().getLocation().getY());
            double y = walker.getBukkitEntity().getLocation().getY();
            walker.physics = true;
            server.tick(10);
            check(out, "aiStep once per doTick", 10, walker.aiSteps.get());
            check(out, "falls when the plugin calls doTick (was at " + y + ", now " + walker.getBukkitEntity().getLocation().getY() + ")",
                    true, walker.getBukkitEntity().getLocation().getY() < y - 0.5);
            // 5단계: 서버가 주는 피해가 hurt 재정의로 먼저 가고, super.hurt 는 서버 피해를 한 번 돈다
            double health = walker.getBukkitEntity().getHealth();
            server.onGlobal(() -> {
                walker.getBukkitEntity().setGameMode(org.bukkit.GameMode.SURVIVAL);
                return null;
            });
            server.tick(70);   // 처음 들어온 뒤의 무적 시간
            walker.hurts.set(0);
            server.onRegion(at(walker), () -> { walker.getBukkitEntity().damage(3.0); return null; });
            check(out, "hurt override is asked", 1, walker.hurts.get());
            check(out, "no damage when the override does not call super", health, walker.getBukkitEntity().getHealth());
            walker.shielded = false;
            server.onRegion(at(walker), () -> { walker.getBukkitEntity().damage(3.0); return null; });
            check(out, "hurt override asked again, once", 2, walker.hurts.get());
            check(out, "super.hurt damages once", health - 3.0, walker.getBukkitEntity().getHealth());
            walker.knockbacks.set(0);
            server.onRegion(at(walker), () -> { walker.getBukkitEntity().knockback(0.4, 1.0, 0.0); return null; });
            check(out, "knockback override is asked", 1, walker.knockbacks.get());
            walker.invulnerable = true;
            server.tick(30);
            double before5 = walker.getBukkitEntity().getHealth();
            server.onRegion(at(walker), () -> { walker.getBukkitEntity().damage(4.0); return null; });
            check(out, "invulnerable override blocks damage", before5, walker.getBukkitEntity().getHealth());
            walker.invulnerable = false;
            server.onRegion(at(walker), () -> { walker.getBukkitEntity().damage(100.0); return null; });
            server.tick(3);
            check(out, "die override is asked once", 1, walker.deaths.get());
            check(out, "super.die kills", 0.0, walker.getBukkitEntity().getHealth());
            // 6단계: send 를 재정의한 접속은 서버가 보내는 패킷을 받는다
            Recording recording = new Recording();
            ServerPlayer listened = server.onGlobal(() -> {
                var profile = new GameProfile(UUID.nameUUIDFromBytes("npc:Heard".getBytes()), "Heard");
                var npc3 = new ServerPlayer(MinecraftServer.getServer(), ((CraftWorld) high.getWorld()).getHandle(), profile, ClientInformation.createDefault());
                npc3.absMoveTo(at.getX(), at.getY(), at.getZ(), 0.0F, 0.0F);
                MinecraftServer.getServer().getPlayerList().placeNewPlayer(recording, npc3, CommonListenerCookie.createInitial(profile, false));
                return npc3;
            });
            server.tick(3);
            recording.sent.clear();
            server.onGlobal(() -> {
                listened.getBukkitEntity().sendMessage("hi");
                listened.getBukkitEntity().setPlayerListHeader("head");
                listened.getBukkitEntity().sendActionBar("bar");
                return null;
            });
            for (int i = 0; i < 100 && !recording.sent.contains("ClientboundSystemChatPacket"); i++) server.tick(1);   // region 과 연결 이벤트 루프를 거쳐 온다
            check(out, "the plugin connection receives the chat packet " + recording.sent.stream().distinct().toList(), true,
                    recording.sent.contains("ClientboundSystemChatPacket"));
            return out;
        } finally {
            server.close();
        }
    }
}
