package org.domi.furnace.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.CopyOnWriteArrayList;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.builtin.ReloadCommands;
import org.domi.furnace.server.config.ConfigDump;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ServerReloadTest {

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;

    @BeforeEach
    void setUp() {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
    }

    @AfterEach
    void tearDown() {
        ConfigDump.clearForTest();
        sched.close();
    }

    private void writeServerProperties(Properties p) throws Exception {
        try (Writer w = Files.newBufferedWriter(tmp.resolve("server.properties"))) {
            p.store(w, null);
        }
    }

    @Test
    void configAppliesLiveKeysAndListsRestartKeys() throws Exception {
        assertTrue(core.settings().get().pvp);
        Properties p = core.settings().get().cloneProperties();
        p.setProperty("pvp", "false");
        p.setProperty("motd", "hello");
        p.setProperty("server-port", "25599");
        writeServerProperties(p);
        var r = ServerReload.config(core, tmp.resolve("furnace.properties"));
        assertFalse(core.settings().get().pvp, "pvp 는 쓰는 곳이 매번 읽으므로 바로 바뀐다");
        assertEquals("hello", core.motdRaw());
        assertEquals(List.of("server.properties:motd", "server.properties:pvp"), r.applied());
        assertEquals(List.of("server.properties:server-port"), r.needRestart(), "포트는 다시 시작해야 적용된다");
    }

    @Test
    void furnacePropertiesChangesAreReportedForRestart() throws Exception {
        Path fp = tmp.resolve("furnace.properties");
        Files.writeString(fp, "tick-nanos=50000000\n");
        ConfigDump.capture(fp);
        Files.writeString(fp, "tick-nanos=40000000\n");
        var r = ServerReload.config(core, fp);
        assertEquals(List.of("furnace.properties:tick-nanos"), r.needRestart());
        assertEquals(List.of(), r.applied());
    }

    @Test
    void reloadCommandIsFullReloadWithSubcommandsAndVanillaAliasStays() {
        var d = core.commands().getDispatcher();
        ReloadCommands.register(d, core, tmp.resolve("furnace.properties"));
        var reload = d.getRoot().getChild("reload");
        for (String sub : List.of("confirm", "config", "datapacks", "plugins", "plugin")) assertNotNull(reload.getChild(sub), sub);
        assertNotNull(d.getRoot().getChild("rl"), "Bukkit 별칭");
        var vanilla = d.getRoot().getChild("minecraft:reload");
        assertNotNull(vanilla);
        assertNull(vanilla.getRedirect() == null ? vanilla.getChild("confirm") : vanilla.getRedirect().getChild("confirm"),
                "minecraft:reload 는 바닐라(데이터 팩만) 그대로");
        List<String> console = new CopyOnWriteArrayList<>();
        core.addConsoleListener(t -> console.add(t.getString()));
        core.commands().performPrefixedCommand(CommandSource.console(core), "reload");
        long end = System.nanoTime() + 10_000_000_000L;
        while (console.stream().noneMatch(s -> s.contains("/reload confirm")) && System.nanoTime() < end) Thread.onSpinWait();
        assertTrue(console.stream().anyMatch(s -> s.contains("/reload confirm")), "확인 없이는 경고만: " + console);
    }
}
