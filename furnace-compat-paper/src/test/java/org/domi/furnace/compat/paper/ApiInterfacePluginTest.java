package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import org.domi.furnace.compat.paper.fixtures.JarCompiler;
import org.domi.furnace.compat.paper.fixtures.WiringProbe;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * 예전엔 클래스였던 Bukkit 형(InventoryView·Villager.Type 등 — 지금은 인터페이스)으로 컴파일된 플러그인이 Paper 처럼 돈다(Commodore 의
 * CLASS_TO_INTERFACE). 안 바꾸면 첫 호출에서 {@code IncompatibleClassChangeError: Found interface ..., but class was expected}
 * (ItemsAdder 4.0.17 이 끌 때 그랬다). 옛 형은 컴파일할 때만 쓰고 jar 에는 넣지 않는다.
 */
class ApiInterfacePluginTest {

    private static final String YML = """
            name: OldViews
            version: '1'
            main: on.OldViews
            api-version: '1.13'
            """;

    /** 컴파일할 때만 쓰는 옛 모양(InventoryView 는 추상 클래스, Villager.Type 은 열거형). */
    private static final Map<String, String> OLD_TYPES = Map.of(
            "org.bukkit.inventory.InventoryView", """
                    package org.bukkit.inventory;
                    import org.bukkit.entity.HumanEntity;
                    import org.bukkit.event.inventory.InventoryType;
                    public abstract class InventoryView {
                        public abstract Inventory getTopInventory();
                        public abstract Inventory getBottomInventory();
                        public abstract HumanEntity getPlayer();
                        public abstract InventoryType getType();
                        public abstract String getTitle();
                        public int countSlots() { return 0; }
                    }
                    """,
            "org.bukkit.entity.Villager", """
                    package org.bukkit.entity;
                    public interface Villager {
                        enum Type implements org.bukkit.Keyed { PLAINS; public org.bukkit.NamespacedKey getKey() { return null; } }
                    }
                    """);

    private static final String PLUGIN = """
            package on;
            import org.bukkit.Bukkit;
            import org.bukkit.entity.HumanEntity;
            import org.bukkit.entity.Villager;
            import org.bukkit.event.inventory.InventoryType;
            import org.bukkit.inventory.Inventory;
            import org.bukkit.inventory.InventoryView;
            import org.bukkit.plugin.java.JavaPlugin;
            import org.domi.furnace.compat.paper.fixtures.WiringProbe;
            public final class OldViews extends JavaPlugin {
                static final class MyView extends InventoryView {
                    final Inventory top = Bukkit.createInventory(null, 9), bottom = Bukkit.createInventory(null, 27);
                    @Override public Inventory getTopInventory() { return top; }
                    @Override public Inventory getBottomInventory() { return bottom; }
                    @Override public HumanEntity getPlayer() { return null; }
                    @Override public InventoryType getType() { return InventoryType.CHEST; }
                    @Override public String getTitle() { return "old"; }
                    int baseSlots() { return super.countSlots(); }
                }
                @Override public void onEnable() {
                    try {
                        MyView mine = new MyView();
                        InventoryView v = mine;
                        WiringProbe.LOG.add("title=" + v.getTitle());
                        WiringProbe.LOG.add("slots=" + v.countSlots() + "," + mine.baseSlots());
                        java.util.function.Function<InventoryView, String> ref = InventoryView::getTitle;
                        WiringProbe.LOG.add("ref=" + ref.apply(v));
                        WiringProbe.LOG.add("villager=" + Villager.Type.PLAINS.getKey());
                    } catch (Throwable t) { WiringProbe.failure = t; }
                }
            }
            """;

    @TempDir
    Path tmp;

    @BeforeEach
    void reset() { WiringProbe.reset(); }

    @Test
    void oldClassCallsOnNowInterfaceTypesRunLikePaper() throws Exception {
        Map<String, String> sources = new HashMap<>(OLD_TYPES);
        sources.put("on.OldViews", PLUGIN);
        Path jar = JarCompiler.jar(tmp.resolve("views.jar"), YML, sources, OLD_TYPES.keySet());
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start()) {
            assertNull(WiringProbe.failure, () -> "onEnable 이 던졌다: " + WiringProbe.failure);
            var log = WiringProbe.LOG;
            assertTrue(log.contains("title=old"), log.toString());
            assertTrue(log.contains("slots=36,36"), log.toString());
            assertTrue(log.contains("ref=old"), log.toString());
            assertTrue(log.contains("villager=minecraft:plains"), log.toString());
        }
    }
}
