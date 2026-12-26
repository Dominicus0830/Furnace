package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import net.kyori.adventure.text.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.event.player.PlayerRespawnEvent.RespawnReason;
import org.domi.furnace.api.event.player.PlayerDeathEvent;
import org.domi.furnace.api.event.player.PlayerQuitEvent;
import org.domi.furnace.api.event.player.PlayerRespawnEvent;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;

/** 플러그인이 부른 되살리기·내보내기 — shim 쪽. {@link PlayerLifecycleShellTest} 가 전체 껍데기 로더에 올려 부른다. */
public final class PlayerLifecycleProbe {
    private PlayerLifecycleProbe() {}

    private static final String OTHER = "minecraft:probe_other";
    private static final List<String> LOG = new CopyOnWriteArrayList<>();
    private static volatile org.domi.furnace.api.world.Location redirect;
    private static volatile Runnable onDeath;

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    private static void kill(FurnaceTestServer server, TestPlayer p) {
        var v = ((org.domi.furnace.server.plugin.PlayerHandle) p.player()).handle().vitals();
        server.tickUntil(v::hasClientLoaded, "client loaded");   // 1.21.4: 화면을 다 그리기 전에는 피해를 받지 않는다
        p.player().scheduler().execute(v::kill);
        server.tickUntil(v::isDeadOrDying, "player died");
        LOG.clear();
    }

    private static String state(CraftPlayer p) { return p.getWorld().getKey() + " dead=" + p.isDead() + " health=" + (p.getHealth() > 0); }

    public static List<String> run() throws Exception {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).multiWorld(true).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            server.onGlobal(() -> new org.bukkit.WorldCreator("probe_other").type(org.bukkit.WorldType.FLAT).createWorld());
            var plugin = server.plugin(CompatTestPlugin.class);
            var events = server.api().events();
            events.subscribe(plugin, PlayerRespawnEvent.class, e -> {
                LOG.add("respawn " + e.reason() + " in " + e.player().location().world());
                if (redirect != null) e.respawnLocation(redirect);
            });
            events.subscribe(plugin, PlayerQuitEvent.class, e -> LOG.add("quit " + e.player().name()));
            events.subscribe(plugin, PlayerDeathEvent.class, e -> { if (onDeath != null) onDeath.run(); });

            TestPlayer a = server.join("LifeA"), b = server.join("LifeB"), c = server.join("LifeC"), d = server.join("LifeD");
            server.awaitPlayersTicking();
            var list = MinecraftServer.getServer().getPlayerList();
            CraftPlayer p = (CraftPlayer) Bukkit.getPlayer(a.uuid());
            ServerPlayer sp = p.getHandle();
            String alive = "minecraft:overworld dead=false health=true", there = OTHER + " dead=false health=true";

            // 전역 스레드: 돌아왔을 때 이미 살아 있고, 같은 객체다
            kill(server, a);
            var back = server.onGlobal(() -> {
                boolean same = list.respawn(sp, false, Entity.RemovalReason.KILLED, RespawnReason.PLUGIN) == sp;
                return same + " " + state(p);
            });
            check(out, "respawn on the global thread", "true " + alive, back);
            check(out, "respawn event", List.of("respawn PLUGIN in minecraft:overworld"), List.copyOf(LOG));

            // spigot().respawn(): 살아 있으면 아무 일도 없고, 죽었으면 그 자리에서. 이벤트가 정한 다른 월드로 간다
            LOG.clear();
            server.awaitPlayersTicking();
            server.onGlobal(() -> { p.spigot().respawn(); return null; });
            check(out, "spigot respawn while alive", List.of(), List.copyOf(LOG));
            kill(server, a);
            redirect = new org.domi.furnace.api.world.Location(OTHER, 8.5, 100, 8.5, 90f, 0f);
            check(out, "respawn into the world the event chose", there, server.onGlobal(() -> { p.spigot().respawn(); return state(p); }));
            check(out, "event fires in the old world", List.of("respawn PLUGIN in minecraft:overworld"), List.copyOf(LOG));
            redirect = null;
            server.awaitPlayersTicking();

            // 정한 자리: 이벤트 없음. 살아 있어도 된다
            LOG.clear();
            check(out, "respawn at a given location", alive + " 20.5", server.onGlobal(() -> {
                list.respawn(sp, true, Entity.RemovalReason.CHANGED_DIMENSION, RespawnReason.PLUGIN, new Location(Bukkit.getWorlds().get(0), 20.5, 100, 20.5));
                return state(p) + " " + p.getLocation().getX();
            }));
            check(out, "no event with a location", List.of(), List.copyOf(LOG));
            server.awaitPlayersTicking();

            // 비동기 스레드: 전역 스레드에 맡기고 기다린다
            kill(server, a);
            var async = java.util.concurrent.CompletableFuture.supplyAsync(() -> {
                list.respawn(sp, false, Entity.RemovalReason.KILLED, RespawnReason.PLUGIN);
                return state(p);
            });
            check(out, "respawn from an async thread", alive, server.await(async));
            server.awaitPlayersTicking();

            // 사망 이벤트 안(region 틱): 사망 처리가 끝난 뒤 이어서 되살아난다
            onDeath = () -> list.respawn(sp, false, Entity.RemovalReason.KILLED, RespawnReason.PLUGIN);
            var v = ((org.domi.furnace.server.plugin.PlayerHandle) a.player()).handle().vitals();
            LOG.clear();
            server.tickUntil(v::hasClientLoaded, "client loaded");
            a.player().scheduler().execute(v::kill);
            server.tickUntil(() -> !LOG.isEmpty() && !v.isDeadOrDying(), "respawned from the death event");
            onDeath = null;
            server.awaitPlayersTicking();
            check(out, "respawn in the death event", alive, state(p));

            // reset: 체력·허기·불·효과·경험치가 처음으로, 자리는 그대로
            LOG.clear();
            a.player().scheduler().execute(() -> {
                v.setHealthValue(3f);
                p.setFireTicks(200);
                p.setFoodLevel(2);
                p.setLevel(12);
                p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SPEED, 200, 1));
            });
            server.tickUntil(() -> p.getLevel() == 12 && !p.getActivePotionEffects().isEmpty(), "values changed");
            double x = p.getLocation().getX();
            a.player().scheduler().execute(sp::reset);
            server.tickUntil(() -> p.getLevel() == 0, "reset");
            check(out, "reset", "20.0 20 0 [] " + x, p.getHealth() + " " + p.getFoodLevel() + " " + p.getLevel() + " " + p.getActivePotionEffects() + " "
                    + p.getLocation().getX());
            check(out, "reset clears fire", true, p.getFireTicks() <= 0);
            check(out, "reset fires no respawn event", List.of(), List.copyOf(LOG));

            // 내보내기: 돌아왔을 때 퇴장 이벤트가 끝났고 목록에 없다. 문구는 돌려주기만 한다
            LOG.clear();
            var bp = ((CraftPlayer) Bukkit.getPlayer(b.uuid())).getHandle();
            a.clearMessages();
            check(out, "remove", "true quit=[quit LifeB] online=false", server.onGlobal(() -> {
                Component left = list.remove(bp);
                return String.valueOf(left).contains("multiplayer.player.left") + " quit=" + LOG + " online=" + (list.getPlayer(b.uuid()) != null);
            }));
            server.tickUntil(() -> !b.isConnected(), "removed player's connection closed");
            check(out, "removing twice", null, server.onGlobal(() -> list.remove(bp)));
            var cp = ((CraftPlayer) Bukkit.getPlayer(c.uuid())).getHandle();
            check(out, "remove with a message", Component.text("bye C"), server.await(java.util.concurrent.CompletableFuture.supplyAsync(
                    () -> list.remove(cp, Component.text("bye C")))));
            server.tickUntil(() -> !c.isConnected(), "removed player's connection closed");
            check(out, "remove does not announce", List.of(), a.messageLines());

            // 끊김 처리: 알리기까지, 한 번만
            var dp = ((CraftPlayer) Bukkit.getPlayer(d.uuid())).getHandle();
            var why = new net.minecraft.network.DisconnectionDetails(net.minecraft.network.chat.Component.literal("probe"), java.util.Optional.empty(), java.util.Optional.empty());
            server.onGlobal(() -> {
                dp.connection.onDisconnect(why, Component.text("bye D"));
                dp.connection.onDisconnect(why);
                return null;
            });
            a.awaitMessage("bye D"::equals);
            server.tickUntil(() -> !d.isConnected(), "disconnected player's connection closed");
            check(out, "quit events", List.of("quit LifeB", "quit LifeC", "quit LifeD"), List.copyOf(LOG));
            check(out, "still online", 1, list.getPlayerCount());
            a.close();
        } finally {
            server.close();
        }
        return out;
    }
}
