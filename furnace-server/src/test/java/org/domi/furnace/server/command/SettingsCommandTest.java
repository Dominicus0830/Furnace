// /furnace settings 와 플러그인용 World.settings(): 파일에 적고 월드 값이 바로 바뀌며, 틀리면 이유를 알리고 그대로 둔다.
package org.domi.furnace.server.command;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.ServerReload;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.command.builtin.FurnaceAdminCommands;
import org.domi.furnace.server.config.game.GameKeys;
import org.domi.furnace.server.config.game.GameSettings;
import org.domi.furnace.server.config.game.GameTest;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SettingsCommandTest {

    @TempDir Path tmp;
    private Path file;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private final List<String> console = new CopyOnWriteArrayList<>();

    @BeforeEach
    void setUp() {
        file = tmp.resolve("furnace.yml");
        GameTest.install(file);
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        FurnaceAdminCommands.register(core.commands().getDispatcher());
        core.addConsoleListener(t -> console.add(t.getString()));
    }

    @AfterEach
    void tearDown() {
        GameSettings.install(null);
        sched.close();
    }

    private String run(String command) {
        console.clear();
        core.commands().performPrefixedCommand(CommandSource.console(core), command);
        core.commands().performPrefixedCommand(CommandSource.console(core), "furnace settings get end-mark");   // 차례대로 돌므로 이 답이 오면 앞의 명령은 끝났다
        long end = System.nanoTime() + 10_000_000_000L;
        while (console.stream().noneMatch(l -> l.contains("end-mark")) && System.nanoTime() < end) Thread.onSpinWait();
        return String.join("\n", console);
    }

    private int despawn(String item) { return core.world().game().i(GameKeys.ITEM_DESPAWN, ItemContext.id("minecraft:item", item)); }

    @Test
    void valuesCanBeSeenAndChangedWhileTheServerRuns() throws Exception {
        assertEquals("world", core.worldName(core.world()));
        assertTrue(run("furnace settings").contains("items"));
        assertTrue(run("furnace settings get items").contains("items.despawn-ticks = 6000"));
        run("furnace settings set items.despawn-ticks 5m in world for \"*_planks\"");
        assertEquals(6000, despawn("oak_planks"));
        run("furnace settings set items.despawn-ticks 20 in world for \"*_planks\"");
        assertEquals(20, despawn("oak_planks"), console.toString());
        assertEquals(6000, despawn("stone"));
        assertTrue(run("furnace settings get items.despawn-ticks in world for oak_planks").contains("= 20 ("), console.toString());
        assertTrue(run("furnace settings set items.despawn-ticks nope").contains("nope"));
        assertTrue(run("furnace settings set items.enabled false in elsewhere").contains("elsewhere"));
        run("furnace settings set items.enabled false");
        assertEquals(6000, despawn("oak_planks"));
        run("furnace settings reset items.enabled");
        run("furnace settings reset items.despawn-ticks in world for \"*_planks\"");
        assertEquals(6000, despawn("oak_planks"));
        Files.writeString(file, "items:\n  despawn-ticks: 77\n  nope: 1\n");
        var r = ServerReload.config(core, tmp.resolve("furnace.properties"));
        assertTrue(r.applied().contains("furnace.yml:items.despawn-ticks"), r.toString());
        assertEquals(1, r.problems().size());
        assertEquals(77, despawn("stone"));
    }

    @Test
    void pluginsReadAndChangeOneWorld() {
        var s = core.plugins().world("minecraft:overworld").settings();
        assertTrue(s.keys().contains("items.despawn-ticks"));
        assertEquals(6000, s.getInt("items.despawn-ticks"));
        assertEquals(true, s.get("items.enabled"));
        assertThrows(IllegalArgumentException.class, () -> s.get("items.nope"));
        assertThrows(IllegalArgumentException.class, () -> s.get("items.despawn-ticks", "nope"));
        var owner = new org.domi.furnace.api.plugin.FurnacePlugin() {};
        org.domi.furnace.server.TestPluginContexts.init(owner, core.plugins(), "Owner", tmp);
        s.set(owner, "items.despawn-ticks", "minecraft:stone", 40);
        assertEquals(40, s.get("items.despawn-ticks", "stone"));
        assertEquals(40, despawn("stone"));
        assertTrue(s.describe("items.despawn-ticks", "stone").origin().orElseThrow().contains("Owner"));
        assertTrue(s.describe("items.despawn-ticks", null).origin().isEmpty());
        s.reset(owner, "items.despawn-ticks", "stone");
        assertEquals(6000, despawn("stone"));
    }
}
