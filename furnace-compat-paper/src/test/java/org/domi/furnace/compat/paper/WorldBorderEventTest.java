package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.compat.paper.fixtures.BorderProbe;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.compat.paper.fixtures.JarCompiler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Paper WorldBorderCenterChange/BoundsChange/BoundsChangeFinish 이벤트: 시점·값·취소·값 바꾸기가 Paper 바이트코드와 같은가. */
class WorldBorderEventTest {

    private static final String YML = """
            name: BorderEvt
            version: '1'
            main: bt.BorderEvt
            api-version: '1.21'
            """;

    private static final String PLUGIN = """
            package bt;
            import io.papermc.paper.event.world.border.*;
            import org.bukkit.Location;
            import org.bukkit.event.*;
            import org.bukkit.plugin.java.JavaPlugin;
            import org.domi.furnace.compat.paper.fixtures.BorderProbe;
            public final class BorderEvt extends JavaPlugin implements Listener {
                @Override public void onEnable() { getServer().getPluginManager().registerEvents(this, this); }
                @EventHandler public void center(WorldBorderCenterChangeEvent e) {
                    try {
                        BorderProbe.LOG.add("center old=" + e.getOldCenter().getX() + "," + e.getOldCenter().getY() + "," + e.getOldCenter().getZ()
                                + " new=" + e.getNewCenter().getX() + "," + e.getNewCenter().getZ() + " world=" + e.getWorld().getName()
                                + " border=" + (e.getWorldBorder() == e.getWorld().getWorldBorder()));
                        if ("cancel".equals(BorderProbe.mode)) e.setCancelled(true);
                        if ("change".equals(BorderProbe.mode)) e.setNewCenter(new Location(e.getWorld(), 7.0, 0, 9.0));
                    } catch (Throwable t) { BorderProbe.failure = t; }
                }
                @EventHandler public void bounds(WorldBorderBoundsChangeEvent e) {
                    try {
                        BorderProbe.LOG.add("bounds type=" + e.getType() + " old=" + e.getOldSize() + " new=" + e.getNewSize() + " dur=" + e.getDuration());
                        if ("cancel".equals(BorderProbe.mode)) e.setCancelled(true);
                        if ("change".equals(BorderProbe.mode)) { e.setNewSize(300.0); e.setDuration(50L); }
                    } catch (Throwable t) { BorderProbe.failure = t; }
                }
                @EventHandler public void finish(WorldBorderBoundsChangeFinishEvent e) {
                    BorderProbe.LOG.add("finish old=" + e.getOldSize() + " new=" + e.getNewSize() + " dur=" + e.getDuration());
                }
            }
            """;

    @TempDir
    Path tmp;

    @BeforeEach
    void reset() { BorderProbe.reset(); }

    private FurnaceTestServer start() throws Exception {
        Path jar = JarCompiler.jar(tmp.resolve("bt.jar"), YML, Map.of("bt.BorderEvt", PLUGIN));
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        server.join("Border");
        server.tick(3);
        return server;
    }

    private static org.bukkit.WorldBorder border() { return Bukkit.getWorlds().get(0).getWorldBorder(); }

    @Test
    void setSizeFiresInstantMoveAndCancelKeepsTheSize() throws Exception {
        try (FurnaceTestServer server = start()) {
            var b = border();
            b.setSize(100.0);
            assertEquals(100.0, b.getSize());
            assertEquals("bounds type=INSTANT_MOVE old=" + org.domi.furnace.server.world.WorldBorder.MAX_SIZE + " new=100.0 dur=0", BorderProbe.LOG.get(0));
            BorderProbe.LOG.clear();
            BorderProbe.mode = "cancel";
            b.setSize(200.0);
            assertEquals(100.0, b.getSize(), "취소하면 크기 그대로");
            assertEquals(1, BorderProbe.LOG.size());
            assertNull(BorderProbe.failure);
            BorderProbe.mode = "";
            b.setSize(100.0);
        }
    }

    @Test
    void lerpFiresStartedMoveAndHandlerCanChangeTargetAndDuration() throws Exception {
        try (FurnaceTestServer server = start()) {
            var b = border();
            b.setSize(100.0);
            BorderProbe.LOG.clear();
            BorderProbe.mode = "change";
            b.setSize(500.0, 40L);   // 40 초 보간
            assertEquals("bounds type=STARTED_MOVE old=100.0 new=500.0 dur=40000", BorderProbe.LOG.get(0));
            var nms = ((org.bukkit.craftbukkit.CraftWorldBorder) b).getHandle();
            assertEquals(300.0, nms.getLerpTarget(), "처리기가 고친 새 크기");
            assertTrue(nms.getLerpRemainingTime() <= 50L, "처리기가 고친 시간 50ms");
            assertNull(BorderProbe.failure);
            BorderProbe.mode = "";
            b.setSize(100.0);
        }
    }

    @Test
    void centerEventHasOldAndNewAndCanBeCancelledOrChanged() throws Exception {
        try (FurnaceTestServer server = start()) {
            var b = border();
            b.setCenter(0.0, 0.0);
            BorderProbe.LOG.clear();
            b.setCenter(10.0, 20.0);
            assertEquals("center old=0.0,0.0,0.0 new=10.0,20.0 world=" + Bukkit.getWorlds().get(0).getName() + " border=true", BorderProbe.LOG.get(0));
            assertEquals(10.0, b.getCenter().getX());
            BorderProbe.mode = "cancel";
            b.setCenter(30.0, 40.0);
            assertEquals(10.0, b.getCenter().getX(), "취소하면 중심 그대로");
            BorderProbe.mode = "change";
            b.setCenter(30.0, 40.0);
            assertEquals(7.0, b.getCenter().getX());
            assertEquals(9.0, b.getCenter().getZ());
            assertNull(BorderProbe.failure);
            BorderProbe.mode = "";
            b.setCenter(0.0, 0.0);
        }
    }

    @Test
    void finishEventFiresWhenTheLerpEnds() throws Exception {
        try (FurnaceTestServer server = start()) {
            var b = border();
            b.setSize(100.0);
            BorderProbe.LOG.clear();
            ((org.bukkit.craftbukkit.CraftWorldBorder) b).getHandle().lerpSizeBetween(100.0, 120.0, 100L);
            Thread.sleep(250);
            server.tick(3);
            assertTrue(BorderProbe.LOG.stream().anyMatch(s -> s.equals("finish old=100.0 new=120.0 dur=100.0")), BorderProbe.LOG.toString());
            assertEquals(120.0, b.getSize());
            b.setSize(100.0);
        }
    }
}
