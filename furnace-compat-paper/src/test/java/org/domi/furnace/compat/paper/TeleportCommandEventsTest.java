package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityTeleportEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** /tp 의 이벤트(Paper TeleportCommand.performTeleport): 플레이어는 원인 COMMAND, 그 밖의 엔티티는 EntityTeleportEvent. 바꾼 도착과 취소가 먹는다. */
class TeleportCommandEventsTest {

    @TempDir
    Path tmp;

    @Test
    void commandTeleportsAskPlugins() throws Exception {
        Path jar = Jars.bukkit(tmp.resolve("recorder.jar"), """
                name: Recorder
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.RecorderPlugin
                api-version: '1.21'
                """, Map.of("config.yml", "a: 1\n"), RecorderPlugin.class);
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start()) {
            TestPlayer dana = server.join("Dana");
            server.awaitPlayersTicking();
            List<String> log = new CopyOnWriteArrayList<>();
            @SuppressWarnings("unchecked")
            Consumer<PlayerTeleportEvent>[] onPlayer = new Consumer[] {e -> { }};
            @SuppressWarnings("unchecked")
            Consumer<EntityTeleportEvent>[] onEntity = new Consumer[] {e -> { }};
            Bukkit.getPluginManager().registerEvents(new Listener() {
                @EventHandler
                public void player(PlayerTeleportEvent e) {
                    log.add(e.getCause() + " " + at(e.getTo()));
                    onPlayer[0].accept(e);
                }

                @EventHandler
                public void entity(EntityTeleportEvent e) {
                    log.add(e.getEntityType() + " " + at(e.getTo()));
                    onEntity[0].accept(e);
                }
            }, Bukkit.getPluginManager().getPlugin("Recorder"));

            server.execute("tp Dana 5.5 -60 5.5");
            server.tick(3);
            dana.sync();
            server.tick(2);
            assertEquals(List.of("COMMAND 5.5,-60.0,5.5"), log);
            assertEquals(5.5, dana.player().location().x());
            log.clear();
            onPlayer[0] = e -> e.setTo(new Location(e.getTo().getWorld(), 7.5, -60, 7.5));
            server.execute("tp Dana 9.5 -60 9.5");
            server.tick(3);
            dana.sync();
            server.tick(2);
            assertEquals(7.5, dana.player().location().x());
            onPlayer[0] = e -> e.setCancelled(true);
            server.execute("tp Dana 9.5 -60 9.5");
            server.tick(3);
            dana.sync();
            server.tick(2);
            assertEquals(7.5, dana.player().location().x());
            log.clear();

            server.execute("summon minecraft:cow 3.5 -60 3.5 {NoAI:1b,Tags:[\"t\"]}");
            server.tick(2);
            server.execute("tp @e[tag=t] 4.5 -60 4.5");
            server.tick(2);
            assertEquals(List.of("COW 4.5,-60.0,4.5"), log);
            onEntity[0] = e -> e.setTo(new Location(e.getTo().getWorld(), 6.5, -60, 6.5));
            server.execute("tp @e[tag=t] 4.5 -60 4.5");
            server.tick(2);
            assertEquals(6.5, cowX());
            onEntity[0] = e -> e.setCancelled(true);
            server.execute("tp @e[tag=t] 4.5 -60 4.5");
            server.tick(2);
            assertEquals(6.5, cowX());
        }
    }

    private static double cowX() {
        return Bukkit.getWorlds().get(0).getEntitiesByClass(org.bukkit.entity.Cow.class).iterator().next().getLocation().getX();
    }

    private static String at(Location l) { return l.getX() + "," + l.getY() + "," + l.getZ(); }
}
