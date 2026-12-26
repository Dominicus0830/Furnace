package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.Map;
import org.domi.furnace.compat.paper.fixtures.JarCompiler;
import org.domi.furnace.compat.paper.fixtures.MenuProbe;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 진짜 플러그인 jar 가 HumanEntity#openWorkbench·openAnvil 등(블록 작업 창)과 getItemOnCursor·setItemOnCursor 를 쓴다(Paper 와 같은 결과). */
class HumanEntityWindowsPluginTest {

    private static final String YML = """
            name: WinUser
            version: '1'
            main: wu.WinUser
            api-version: '1.21'
            commands:
              win: {}
              cur: {}
              mt: {}
            """;

    private static final String PLUGIN = """
            package wu;
            import org.bukkit.*;
            import org.bukkit.command.*;
            import org.bukkit.entity.Player;
            import org.bukkit.event.*;
            import org.bukkit.event.inventory.*;
            import org.bukkit.inventory.*;
            import org.bukkit.plugin.java.JavaPlugin;
            import org.domi.furnace.compat.paper.fixtures.MenuProbe;
            public final class WinUser extends JavaPlugin implements Listener {
                static void log(String s) { MenuProbe.LOG.add(s); }
                @Override public void onEnable() { getServer().getPluginManager().registerEvents(this, this); }
                @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
                    Player p = (Player) sender;
                    try {
                        if (command.getName().equals("cur")) {
                            log("cur.start=" + p.getItemOnCursor().getType() + "," + p.getItemOnCursor().getAmount());
                            p.setItemOnCursor(new ItemStack(Material.DIAMOND, 3));
                            ItemStack c = p.getItemOnCursor();
                            log("cur.set=" + c.getType() + "," + c.getAmount());
                            c.setAmount(5);   // Paper 의 거울: 고치면 커서가 바뀐다
                            log("cur.mirror=" + p.getItemOnCursor().getAmount());
                            p.setItemOnCursor(null);
                            log("cur.cleared=" + p.getItemOnCursor().getType());
                            return true;
                        }
                        if (command.getName().equals("mt")) {
                            InventoryView a = MenuType.ANVIL.create(p, net.kyori.adventure.text.Component.text("Tt"));
                            log("mt.pre=" + a.getType() + "," + a.getTitle());
                            try { a.getTopInventory(); log("mt.preread=no"); } catch (UnsupportedOperationException e) { log("mt.preread=throws"); }
                            a.open();
                            log("mt.after=" + a.getTopInventory().getType() + "," + (a instanceof org.bukkit.inventory.view.AnvilView) + "," + a.getTitle());
                            InventoryView g = MenuType.GENERIC_9X3.create(p, net.kyori.adventure.text.Component.text("Cc"));
                            p.openInventory(g);
                            log("mt.chest=" + p.getOpenInventory().getTopInventory().getSize());
                            InventoryView l = MenuType.LOOM.create(p, net.kyori.adventure.text.Component.text("Ll"));
                            p.openInventory(l);
                            log("mt.loom=" + p.getOpenInventory().getType());
                            for (MenuType.Typed<?, ?> mt : java.util.List.of(MenuType.FURNACE, MenuType.BLAST_FURNACE, MenuType.SMOKER, MenuType.BREWING_STAND, MenuType.BEACON, MenuType.LECTERN, MenuType.CRAFTER_3X3)) {
                                InventoryView w = mt.create(p, net.kyori.adventure.text.Component.text("W-" + mt.getKey().getKey()));
                                w.open();
                                log("mt.blockless=" + mt.getKey().getKey() + ":" + p.getOpenInventory().getType() + ":" + p.getOpenInventory().getTitle());
                            }
                            return true;
                        }
                        Location far = p.getLocation().add(500, 0, 0);
                        log("win.noblock=" + (p.openWorkbench(null, false) == null) + "," + (p.openAnvil(null, false) == null)
                                + "," + (p.openEnchanting(null, false) == null) + "," + (p.openLoom(null, false) == null));
                        InventoryView[] vs = {p.openWorkbench(far, true), p.openAnvil(far, true), p.openLoom(far, true), p.openGrindstone(far, true),
                                p.openStonecutter(far, true), p.openCartographyTable(far, true), p.openSmithingTable(far, true), p.openEnchanting(far, true)};
                        StringBuilder sb = new StringBuilder("win.types=");
                        for (InventoryView v : vs) sb.append(v.getType()).append(',');
                        log(sb.toString());
                        log("win.open=" + p.getOpenInventory().getType() + "," + p.getOpenInventory().getTitle());
                    } catch (Throwable t) { MenuProbe.failure = t; }
                    return true;
                }
                @EventHandler public void open(InventoryOpenEvent e) { log("open=" + e.getView().getType()); }
            }
            """;

    @TempDir Path tmp;

    @BeforeEach
    void reset() { MenuProbe.reset(); }

    @Test
    void blockWindowsAndCursorItem() throws Exception {
        Path jar = JarCompiler.jar(tmp.resolve("wu.jar"), YML, Map.of("wu.WinUser", PLUGIN));
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start()) {
            var log = MenuProbe.LOG;
            TestPlayer tp = server.join("Steve");
            server.tick(2);
            tp.command("cur");
            tp.sync();
            server.tick(3);
            tp.sync();
            assertNull(MenuProbe.failure, () -> "명령이 던졌다: " + MenuProbe.failure);
            assertTrue(log.contains("cur.start=AIR,0"), log.toString());
            assertTrue(log.contains("cur.set=DIAMOND,3"), log.toString());
            assertTrue(log.contains("cur.mirror=5"), log.toString());
            assertTrue(log.contains("cur.cleared=AIR"), log.toString());

            log.clear();
            tp.command("win");
            tp.sync();
            server.tick(5);
            tp.sync();
            assertNull(MenuProbe.failure, () -> "명령이 던졌다: " + MenuProbe.failure);
            assertTrue(log.contains("win.noblock=true,true,true,true"), "force 가 아니면 그 칸이 그 블록이어야 열린다: " + log);
            assertTrue(log.contains("win.types=WORKBENCH,ANVIL,LOOM,GRINDSTONE,STONECUTTER,CARTOGRAPHY,SMITHING,ENCHANTING,"), log.toString());
            assertTrue(log.contains("open=WORKBENCH") && log.contains("open=ENCHANTING"), "InventoryOpenEvent 가 각 창마다: " + log);
            assertTrue(log.contains("win.open=ENCHANTING,container.enchant"), log.toString());

            log.clear();
            tp.command("mt");
            tp.sync();
            server.tick(8);
            tp.sync();
            assertNull(MenuProbe.failure, () -> "명령이 던졌다: " + MenuProbe.failure);
            assertTrue(log.contains("mt.pre=ANVIL,Tt"), log.toString());
            assertTrue(log.contains("mt.preread=throws"), "열리기 전에 칸을 만지면 UnsupportedFeature: " + log);
            assertTrue(log.contains("mt.after=ANVIL,true,Tt"), "열린 뒤엔 열린 진짜 창으로 넘기고 create 의 제목으로 열린다: " + log);
            assertTrue(log.contains("open=CHEST"), "열기는 나중 틱에 이뤄진다: " + log);
            assertTrue(log.contains("mt.loom=LOOM"), log.toString());
            for (String k : new String[] {"furnace:FURNACE", "blast_furnace:BLAST_FURNACE", "smoker:SMOKER", "brewing_stand:BREWING", "beacon:BEACON", "lectern:LECTERN", "crafter_3x3:CRAFTER"}) {
                String[] kv = k.split(":");
                assertTrue(log.contains("mt.blockless=" + kv[0] + ":" + kv[1] + ":W-" + kv[0]), "블록 없는 창이 준 제목으로 열린다: " + k + " " + log);
            }
        }
    }
}
