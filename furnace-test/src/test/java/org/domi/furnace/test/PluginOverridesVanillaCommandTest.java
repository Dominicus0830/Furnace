package org.domi.furnace.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.domi.furnace.api.entity.GameMode;
import org.domi.furnace.api.internal.OverridesVanillaCommands;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.junit.jupiter.api.Test;

/** Paper: Bukkit 플러그인 명령은 같은 이름의 바닐라 명령보다 먼저고, 바닐라는 minecraft:이름 으로 남는다. 내리면 바닐라가 돌아온다. */
class PluginOverridesVanillaCommandTest {

    public static final class Bukkitish extends FurnacePlugin implements OverridesVanillaCommands {
        static final java.util.List<String> RAN = new java.util.concurrent.CopyOnWriteArrayList<>();

        @Override
        public void onEnable() {
            server().commands().register(this, "gamemode", (sender, args) -> RAN.add(String.join(" ", args)));
        }
    }

    @Test
    void pluginCommandComesBeforeVanillaAndUnregisterRestoresIt() {
        Bukkitish.RAN.clear();
        try (var server = FurnaceTestServer.builder().plugin(Bukkitish.class).start()) {
            TestPlayer dana = server.join("Dana");
            assertTrue(server.execute("op Dana").success());
            dana.sync();
            dana.command("gamemode creative");
            dana.sync();
            assertEquals(java.util.List.of("creative"), Bukkitish.RAN);
            assertEquals(GameMode.SURVIVAL, dana.player().gameMode());

            dana.command("minecraft:gamemode adventure");
            dana.sync();
            assertEquals(GameMode.ADVENTURE, dana.player().gameMode());

            server.plugin(Bukkitish.class).server().commands().unregister(server.plugin(Bukkitish.class), "gamemode");
            dana.command("gamemode creative");
            dana.sync();
            assertEquals(GameMode.CREATIVE, dana.player().gameMode());
        }
    }
}
